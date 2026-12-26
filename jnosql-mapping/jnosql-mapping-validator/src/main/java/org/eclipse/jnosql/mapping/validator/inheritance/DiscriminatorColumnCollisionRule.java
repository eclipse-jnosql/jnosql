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

import org.eclipse.jnosql.mapping.validator.attribute.EffectivePaths;
import org.eclipse.jnosql.mapping.validator.attribute.PersistentPath;
import org.eclipse.jnosql.mapping.validator.diagnostic.ValidationViolation;
import org.eclipse.jnosql.mapping.validator.engine.ValidationRule;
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
 * path of any known member of the hierarchy. The column is the default when it is not declared, and the
 * paths include the inherited attributes and the attributes of flat embeddables, which share the namespace of
 * their owner, and the names of groups. A path shared by several members is reported once.
 */
final class DiscriminatorColumnCollisionRule implements ValidationRule<InheritanceCatalog> {

    static final String ID = "INH-003";

    @Override
    public List<ValidationViolation> validate(InheritanceCatalog catalog) {
        Map<String, EntityDeclaration> declarations = catalog.declarations().stream()
                .collect(Collectors.toMap(EntityDeclaration::qualifiedName, Function.identity(),
                        (first, second) -> first));
        return DiscriminatorNamespaces.of(catalog).stream()
                .flatMap(namespace -> collisions(namespace, catalog, declarations).stream()).toList();
    }

    private static List<ValidationViolation> collisions(DiscriminatorNamespace namespace,
                                                        InheritanceCatalog catalog,
                                                        Map<String, EntityDeclaration> declarations) {
        Set<String> reported = new HashSet<>();
        List<ValidationViolation> violations = new ArrayList<>();
        namespace.members().stream().filter(member -> declarations.containsKey(member.qualifiedName()))
                .forEach(member -> EffectivePaths.of(declarations.get(member.qualifiedName()),
                                catalog.declarations()).paths().stream()
                        .filter(path -> path.namespace().isEmpty() && path.storageName().equals(namespace.column()))
                        .filter(path -> reported.add(path.logicalPath()))
                        .forEach(path -> violations.add(violation(namespace, member, path))));
        return violations;
    }

    private static ValidationViolation violation(DiscriminatorNamespace namespace, InheritanceNode member,
                                                 PersistentPath path) {
        String kind = path.logicalPath().contains(".") ? "path" : "attribute";
        return new ValidationViolation(ID, member.qualifiedName(), path.property(),
                "The discriminator column '" + namespace.column() + "' configured for the "
                        + namespace.root().simpleName() + " hierarchy conflicts with the persistent " + kind + " "
                        + path.logicalPath() + " of " + member.simpleName() + ".",
                "Rename the discriminator column or the mapped attribute.");
    }
}
