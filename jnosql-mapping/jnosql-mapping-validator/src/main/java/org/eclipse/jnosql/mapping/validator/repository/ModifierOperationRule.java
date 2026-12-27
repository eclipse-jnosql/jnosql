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
package org.eclipse.jnosql.mapping.validator.repository;

import org.eclipse.jnosql.mapping.validator.model.AnnotationDeclaration;
import org.eclipse.jnosql.mapping.validator.model.TypeDescriptor;
import org.eclipse.jnosql.mapping.validator.model.TypeSignature;
import org.eclipse.jnosql.mapping.validator.query.AttributeResolution;
import org.eclipse.jnosql.mapping.validator.query.QueryCompatibility;
import org.eclipse.jnosql.mapping.validator.query.TypeCompatibility;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * {@code MOD-002}: an ordering or limit on a derived count, existence or deletion method, which returns no ordered
 * results, and an ordering target that cannot be ordered: a collection, a map, an array or a mapped type, or a case
 * insensitive ordering of an attribute that is not text.
 */
final class ModifierOperationRule extends ModifierRule {

    static final String ID = "MOD-002";

    private static final TypeSignature TEXT = TypeSignature.of(TypeDescriptor.of("java.lang.String"));

    ModifierOperationRule() {
        super(ID);
    }

    @Override
    List<AutomaticQueryRule.Finding> inspect(ModifiedMethod method) {
        return switch (method.operation()) {
            case DERIVED_OTHER -> unsupportedOperation(method);
            case FIND, DERIVED_FIND -> unorderableTargets(method);
            case QUERY -> List.of();
        };
    }

    private static List<AutomaticQueryRule.Finding> unsupportedOperation(ModifiedMethod method) {
        List<String> offenders = new ArrayList<>();
        if (!method.orderings().isEmpty()) {
            offenders.add("@OrderBy");
        }
        if (!method.first().isEmpty()) {
            offenders.add("@First");
        }
        if (offenders.isEmpty()) {
            return List.of();
        }
        String names = String.join(", ", offenders);
        return List.of(new AutomaticQueryRule.Finding("declares " + names + ", but a " + method.derived().action().name().toLowerCase(java.util.Locale.ROOT)
                + " method does not return ordered results", "Remove " + names + "."));
    }

    private static List<AutomaticQueryRule.Finding> unorderableTargets(ModifiedMethod method) {
        List<AutomaticQueryRule.Finding> findings = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (AnnotationDeclaration ordering : method.orderings()) {
            String name = ordering.value("value").orElse("");
            AttributeResolution attribute = method.attributes().resolve(name);
            if (!name.isBlank() && seen.add(name) && attribute.found() && !attribute.converted()) {
                reason(method, ordering, attribute).ifPresent(reason -> findings.add(new AutomaticQueryRule.Finding(
                        "orders by '" + name + "', " + reason, "Order by a scalar attribute" + (reason.contains("case") ? " of type String" : "") + ".")));
            }
        }
        return findings;
    }

    private static java.util.Optional<String> reason(ModifiedMethod method, AnnotationDeclaration ordering, AttributeResolution attribute) {
        TypeDescriptor type = attribute.type();
        if (type == null || !type.isResolved()) {
            return java.util.Optional.empty();
        }
        if (type.isCollectionOrMap() || method.repository().entities().containsKey(type.name())) {
            return java.util.Optional.of("whose type " + type.simpleName() + " cannot be ordered");
        }
        boolean ignoreCase = Boolean.parseBoolean(ordering.value("ignoreCase").orElse("false"));
        if (ignoreCase && TypeCompatibility.scalar(type, TEXT) == QueryCompatibility.INCOMPATIBLE) {
            return java.util.Optional.of("which ignores case, but its type " + type.simpleName() + " is not text");
        }
        return java.util.Optional.empty();
    }
}
