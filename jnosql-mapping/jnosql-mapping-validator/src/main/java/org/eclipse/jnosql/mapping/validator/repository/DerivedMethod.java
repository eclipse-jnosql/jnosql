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
 * What the existing method name parser understood of a derived query method: the action, the comparisons in the order
 * their parameters are consumed, the static ordering and the static limit. A method name the parser rejects carries the
 * syntax error instead, and nothing else.
 *
 * @param action      the action
 * @param conditions  the comparisons
 * @param ordering    the Java property paths of the static ordering
 * @param limit       the static limit, or zero when there is none
 * @param syntaxError the parser message when the method name is not valid, otherwise an empty string
 */
record DerivedMethod(DerivedAction action, List<DerivedCondition> conditions, List<String> ordering, long limit, String syntaxError) {

    static DerivedMethod invalid(DerivedAction action, String message) {
        return new DerivedMethod(action, List.of(), List.of(), 0, message);
    }

    boolean valid() {
        return syntaxError.isEmpty();
    }

    int parameters() {
        return conditions.stream().mapToInt(DerivedCondition::parameters).sum();
    }
}
