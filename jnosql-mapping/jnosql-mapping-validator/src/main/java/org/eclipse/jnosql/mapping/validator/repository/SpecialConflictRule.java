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

import java.util.ArrayList;
import java.util.List;

/**
 * {@code MOD-006}: special parameters that cannot be combined: more than one {@code Limit}, {@code PageRequest} or
 * {@code Order}, a {@code Limit} together with a {@code PageRequest}, or a {@code Limit} on a method that returns a page.
 * Repeated {@code Sort} parameters are allowed.
 */
final class SpecialConflictRule extends ModifierRule {

    static final String ID = "MOD-006";

    SpecialConflictRule() {
        super(ID);
    }

    @Override
    List<AutomaticQueryRule.Finding> inspect(ModifiedMethod method) {
        List<AutomaticQueryRule.Finding> findings = new ArrayList<>();
        if (method.operation() == ModifiedMethod.Operation.DERIVED_OTHER) {
            return findings;
        }
        for (String single : List.of(LifecycleSignature.LIMIT, LifecycleSignature.PAGE_REQUEST, LifecycleSignature.ORDER)) {
            if (method.specials(single).size() > 1) {
                String name = simple(single);
                findings.add(new AutomaticQueryRule.Finding("declares more than one " + name + " parameter", "Declare a single " + name + " parameter."));
            }
        }
        boolean limit = !method.specials(LifecycleSignature.LIMIT).isEmpty();
        if (limit && !method.specials(LifecycleSignature.PAGE_REQUEST).isEmpty()) {
            findings.add(new AutomaticQueryRule.Finding("declares both a Limit and a PageRequest parameter", "Keep the PageRequest, which carries the limit."));
        } else if (limit && method.paginated()) {
            findings.add(new AutomaticQueryRule.Finding("declares a Limit parameter and returns " + method.returnType().displayName(),
                    "Replace the Limit with a PageRequest."));
        }
        return findings;
    }

    private static String simple(String name) {
        return name.substring(name.lastIndexOf('.') + 1);
    }
}
