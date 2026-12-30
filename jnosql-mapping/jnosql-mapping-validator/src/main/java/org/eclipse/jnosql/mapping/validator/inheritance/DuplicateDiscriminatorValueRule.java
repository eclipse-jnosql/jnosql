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
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * INH-002: concrete types of one discriminator namespace must resolve to distinct effective values. Explicit and
 * default values are compared alike, and only the known members of a hierarchy are, so a collision with a subtype
 * that is not visible yet is reported when that subtype becomes known.
 */
final class DuplicateDiscriminatorValueRule implements ValidationRule<InheritanceCatalog> {

    static final String ID = "INH-002";

    @Override
    public List<ValidationViolation> validate(InheritanceCatalog catalog) {
        return DiscriminatorNamespaces.of(catalog).stream().flatMap(namespace -> duplicates(namespace).stream())
                .toList();
    }

    private static List<ValidationViolation> duplicates(DiscriminatorNamespace namespace) {
        Map<String, List<InheritanceNode>> byValue = new TreeMap<>();
        namespace.concreteMembers().forEach(member -> byValue
                .computeIfAbsent(namespace.valueOf(member), value -> new ArrayList<>()).add(member));
        return byValue.entrySet().stream().filter(entry -> entry.getValue().size() > 1)
                .map(entry -> violation(namespace, entry.getKey(), entry.getValue())).toList();
    }

    private static ValidationViolation violation(DiscriminatorNamespace namespace, String value,
                                                 List<InheritanceNode> members) {
        boolean sameSimpleName = members.stream().map(InheritanceNode::simpleName).distinct().count() < members.size();
        List<String> labels = members.stream()
                .map(member -> sameSimpleName ? member.qualifiedName() : member.simpleName()).toList();
        String listed = String.join(", ", labels.subList(0, labels.size() - 1)) + " and " + labels.get(labels.size() - 1);
        return new ValidationViolation(ID, members.get(0).qualifiedName(), null,
                listed + " declare the same effective discriminator value '" + value + "' within the "
                        + namespace.root().simpleName() + " hierarchy.",
                "Assign unique discriminator values.");
    }
}
