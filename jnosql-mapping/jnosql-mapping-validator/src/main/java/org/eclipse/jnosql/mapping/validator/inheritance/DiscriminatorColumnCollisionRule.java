/*
 *  Copyright (c) 2026 Contributors to the Eclipse Foundation
 *   All rights reserved. This program and the accompanying materials
 *   are made available under the terms of the Eclipse Public License 2.0
 *   and Apache License v2.0 which accompanies this distribution.
 *   The Eclipse Public License is available at https://www.eclipse.org/legal/epl-2.0
 *   and the Apache License v2.0 is available at https://www.apache.org/licenses/LICENSE-2.0.
 *
 *   You may elect to redistribute this code under either of these licenses.
 *
 *   Contributors:
 *
 *   Otavio Santana
 */
package org.eclipse.jnosql.mapping.validator.inheritance;

import org.eclipse.jnosql.mapping.validator.diagnostic.ValidationViolation;
import org.eclipse.jnosql.mapping.validator.engine.ValidationRule;
import org.eclipse.jnosql.mapping.validator.model.AttributeDeclaration;
import org.eclipse.jnosql.mapping.validator.model.EntityDeclaration;
import org.eclipse.jnosql.mapping.validator.model.InheritanceCatalog;
import org.eclipse.jnosql.mapping.validator.model.InheritanceNode;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * INH-003: the effective discriminator column of a hierarchy must not be the effective name of a persistent
 * attribute of any known member of the hierarchy. The column is the default when it is not declared, and the
 * attributes include the inherited ones. A property shared by several members is reported once.
 */
final class DiscriminatorColumnCollisionRule implements ValidationRule<InheritanceCatalog> {

    static final String ID = "INH-003";

    @Override
    public List<ValidationViolation> validate(InheritanceCatalog catalog) {
        Map<String, EntityDeclaration> declarations = catalog.declarations().stream()
                .collect(Collectors.toMap(EntityDeclaration::qualifiedName, Function.identity(),
                        (first, second) -> first));
        return DiscriminatorNamespaces.of(catalog).stream()
                .flatMap(namespace -> collisions(namespace, declarations).stream()).toList();
    }

    private static List<ValidationViolation> collisions(DiscriminatorNamespace namespace,
                                                        Map<String, EntityDeclaration> declarations) {
        Set<String> reported = new HashSet<>();
        List<ValidationViolation> violations = new ArrayList<>();
        namespace.members().stream().filter(member -> declarations.containsKey(member.qualifiedName()))
                .forEach(member -> declarations.get(member.qualifiedName()).attributes().stream()
                        .filter(attribute -> attribute.name().equals(namespace.column()))
                        .filter(attribute -> reported.add(attribute.property()))
                        .forEach(attribute -> violations.add(violation(namespace, member, attribute))));
        return violations;
    }

    private static ValidationViolation violation(DiscriminatorNamespace namespace, InheritanceNode member,
                                                 AttributeDeclaration attribute) {
        return new ValidationViolation(ID, member.qualifiedName(), attribute.property(),
                "The discriminator column '" + namespace.column() + "' configured for the "
                        + namespace.root().simpleName() + " hierarchy conflicts with the persistent attribute "
                        + attribute.property() + " of " + member.simpleName() + ".",
                "Rename the discriminator column or the mapped attribute.");
    }
}
