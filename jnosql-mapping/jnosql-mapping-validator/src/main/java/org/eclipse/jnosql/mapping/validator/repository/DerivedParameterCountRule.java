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

import java.util.List;

/**
 * {@code MTH-004}: a method whose ordinary parameters do not match the operands its conditions require. The operand
 * count comes from the parsed operators, so a range takes two parameters and a null or boolean check none. Special
 * parameters are not counted.
 */
final class DerivedParameterCountRule extends DerivedQueryRule {

    static final String ID = "MTH-004";

    DerivedParameterCountRule() {
        super(ID);
    }

    @Override
    List<AutomaticQueryRule.Finding> inspect(DerivedQuery query) {
        int expected = query.parsed().parameters();
        int actual = query.ordinary().size();
        if (expected == actual) {
            return List.of();
        }
        return List.of(new AutomaticQueryRule.Finding("declares " + actual + " condition parameters, but its name requires " + expected,
                "Declare " + expected + " parameters for the conditions of the method name."));
    }
}
