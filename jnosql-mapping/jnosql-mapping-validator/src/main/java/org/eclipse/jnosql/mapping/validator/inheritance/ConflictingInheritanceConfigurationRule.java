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
import org.eclipse.jnosql.mapping.validator.model.InheritanceCatalog;
import org.eclipse.jnosql.mapping.validator.model.InheritanceNode;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * INH-001: inheritance configuration that the contract prohibits. The inheritance annotation is specified on the
 * entity that roots a hierarchy, a discriminator value only on a concrete entity, and the discriminator column is
 * read from the root, so a different column on a subtype is a conflict the mapping would silently ignore.
 * Annotations with valid defaults, or without any inheritance annotation, are never reported.
 */
final class ConflictingInheritanceConfigurationRule implements ValidationRule<InheritanceCatalog> {

    static final String ID = "INH-001";

    @Override
    public List<ValidationViolation> validate(InheritanceCatalog catalog) {
        Map<String, InheritanceNode> byName = catalog.nodes().stream()
                .collect(Collectors.toMap(InheritanceNode::qualifiedName, Function.identity(), (first, second) -> first));
        List<ValidationViolation> violations = new ArrayList<>();
        catalog.nodes().stream().sorted(Comparator.comparing(InheritanceNode::qualifiedName)).forEach(node -> {
            if (node.inheritance() && !node.entity()) {
                violations.add(new ValidationViolation(ID, node.qualifiedName(), null,
                        "Type " + node.simpleName() + " declares an inheritance hierarchy but is not an entity.",
                        "Declare the hierarchy root as an entity or remove the inheritance annotation."));
            }
            if (node.discriminatorValue() != null && !node.isConcreteEntity()) {
                violations.add(new ValidationViolation(ID, node.qualifiedName(), null,
                        "Type " + node.simpleName() + " declares a discriminator value but is not a concrete entity.",
                        "Declare the discriminator value on a concrete entity."));
            }
            InheritanceNode root = byName.get(node.superclassName());
            if (root != null && root.inheritance() && node.discriminatorColumn() != null
                    && !node.discriminatorColumn().equals(columnOf(root))) {
                violations.add(new ValidationViolation(ID, node.qualifiedName(), null,
                        "Type " + node.simpleName() + " declares the discriminator column '"
                                + node.discriminatorColumn() + "' but the " + root.simpleName()
                                + " hierarchy reads it from its root as '" + columnOf(root) + "'.",
                        "Declare the discriminator column on the hierarchy root only."));
            }
        });
        return violations;
    }

    private static String columnOf(InheritanceNode root) {
        return root.discriminatorColumn() != null ? root.discriminatorColumn()
                : DiscriminatorNamespace.DEFAULT_COLUMN;
    }
}
