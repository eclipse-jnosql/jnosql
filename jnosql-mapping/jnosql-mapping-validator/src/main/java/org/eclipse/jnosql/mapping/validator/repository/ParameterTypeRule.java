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
 * {@code AUT-003}: a plain condition parameter, which compares for equality, whose type is incompatible with the
 * attribute. Parameters with {@code @Is} or a typed constraint are examined by their own rules.
 */
final class ParameterTypeRule extends AutomaticQueryRule {

    static final String ID = "AUT-003";

    ParameterTypeRule() {
        super(ID);
    }

    @Override
    List<Finding> inspect(AutomaticQuery query) {
        return query.conditions().stream().filter(ConditionBinding::plain).flatMap(binding -> semantic(query, binding).stream()).toList();
    }
}
