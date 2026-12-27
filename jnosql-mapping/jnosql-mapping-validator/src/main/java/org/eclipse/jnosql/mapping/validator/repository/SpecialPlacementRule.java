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

import org.eclipse.jnosql.mapping.validator.model.RepositoryParameter;
import org.eclipse.jnosql.mapping.validator.model.TypeSignature;

import java.util.ArrayList;
import java.util.List;

/**
 * {@code MOD-007}: a special parameter that is not placed after the ordinary ones, a {@code Sort} or {@code Order} of
 * another entity than the one the method targets, and a page result without the {@code PageRequest} that produces it.
 */
final class SpecialPlacementRule extends ModifierRule {

    static final String ID = "MOD-007";

    SpecialPlacementRule() {
        super(ID);
    }

    @Override
    List<AutomaticQueryRule.Finding> inspect(ModifiedMethod method) {
        List<AutomaticQueryRule.Finding> findings = new ArrayList<>();
        if (method.operation() == ModifiedMethod.Operation.DERIVED_OTHER) {
            return findings;
        }
        boolean special = false;
        for (RepositoryParameter parameter : method.method().parameters()) {
            if (LifecycleSignature.isSpecial(parameter.type())) {
                special = true;
            } else if (special) {
                findings.add(new AutomaticQueryRule.Finding("declares the parameter " + parameter.name() + " after a special parameter",
                        "Declare special parameters after the ordinary ones."));
                break;
            }
        }
        for (String sorted : List.of(LifecycleSignature.SORT, LifecycleSignature.ORDER)) {
            for (TypeSignature type : method.specials(sorted)) {
                foreign(method, type).ifPresent(findings::add);
            }
        }
        if (method.paginated() && method.specials(LifecycleSignature.PAGE_REQUEST).isEmpty() && method.specials(LifecycleSignature.LIMIT).isEmpty()) {
            findings.add(new AutomaticQueryRule.Finding("returns " + method.returnType().displayName() + " without a PageRequest parameter",
                    "Add a PageRequest parameter."));
        }
        return findings;
    }

    private static java.util.Optional<AutomaticQueryRule.Finding> foreign(ModifiedMethod method, TypeSignature type) {
        if (type.arguments().isEmpty() || method.entity().isEmpty()) {
            return java.util.Optional.empty();
        }
        TypeSignature argument = type.arguments().get(0);
        if (!argument.type().isResolved() || argument.type().simpleName().equals(method.entity())) {
            return java.util.Optional.empty();
        }
        return java.util.Optional.of(new AutomaticQueryRule.Finding("declares " + type.displayName() + ", but targets " + method.entity(),
                "Use " + type.type().simpleName() + "<" + method.entity() + ">."));
    }
}
