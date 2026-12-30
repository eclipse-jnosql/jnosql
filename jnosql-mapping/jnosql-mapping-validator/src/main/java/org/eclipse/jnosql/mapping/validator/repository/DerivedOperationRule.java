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

import org.eclipse.jnosql.mapping.validator.model.TypeSignature;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * {@code MTH-006}: an action, return type or limit the derived query contract does not support. A find must return its
 * results, a count a number, an existence check a boolean, and a deletion {@code void}, which is the only deletion result
 * the runtime executes. A count, existence check or deletion takes no limit, ordering or pagination parameters, and
 * {@code First} in the name cannot be combined with a limit or page request parameter.
 */
final class DerivedOperationRule extends DerivedQueryRule {

    static final String ID = "MTH-006";

    private static final Set<String> VOIDS = Set.of("void", "java.lang.Void");
    private static final Set<String> BOOLEANS = Set.of("boolean", "java.lang.Boolean");

    DerivedOperationRule() {
        super(ID);
    }

    @Override
    List<AutomaticQueryRule.Finding> inspect(DerivedQuery query) {
        List<AutomaticQueryRule.Finding> findings = new ArrayList<>();
        returned(query).ifPresent(findings::add);
        modifiers(query).ifPresent(findings::add);
        return findings;
    }

    private static Optional<AutomaticQueryRule.Finding> returned(DerivedQuery query) {
        TypeSignature type = query.method().returnType();
        String name = type.type().name();
        boolean unsupported = type.isResolved() && switch (query.parsed().action()) {
            case FIND -> VOIDS.contains(name);
            case COUNT -> VOIDS.contains(name) || BOOLEANS.contains(name);
            case EXISTS -> !BOOLEANS.contains(name) && !"java.lang.Object".equals(name);
            case DELETE -> !VOIDS.contains(name);
        };
        if (!unsupported) {
            return Optional.empty();
        }
        return Optional.of(new AutomaticQueryRule.Finding("returns " + type.displayName() + ", which a " + query.parsed().action().name()
                .toLowerCase(Locale.ROOT) + " query does not support", "Return " + expected(query) + "."));
    }

    private static String expected(DerivedQuery query) {
        return switch (query.parsed().action()) {
            case FIND -> "the entity, a projection or a container of them";
            case COUNT -> "a number such as long";
            case EXISTS -> "boolean";
            case DELETE -> "void";
        };
    }

    private static Optional<AutomaticQueryRule.Finding> modifiers(DerivedQuery query) {
        List<String> offenders = query.specials().stream().filter(type -> conflicts(query, type)).map(TypeSignature::displayName).toList();
        if (offenders.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new AutomaticQueryRule.Finding("declares the parameters " + String.join(", ", offenders)
                + ", which conflict with its action or its static limit", "Remove " + String.join(", ", offenders) + "."));
    }

    private static boolean conflicts(DerivedQuery query, TypeSignature type) {
        if (query.parsed().action() != DerivedAction.FIND) {
            return true;
        }
        String name = type.type().name();
        return query.parsed().limit() > 0 && (LifecycleSignature.LIMIT.equals(name) || LifecycleSignature.PAGE_REQUEST.equals(name));
    }
}
