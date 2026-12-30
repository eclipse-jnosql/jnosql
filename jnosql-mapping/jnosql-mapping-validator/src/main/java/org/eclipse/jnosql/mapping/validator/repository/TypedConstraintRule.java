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
import java.util.stream.Stream;

/**
 * {@code AUT-007}: a typed Jakarta Data constraint parameter that JNoSQL does not support, or whose generic argument or
 * operator does not suit the attribute. The constraint is judged by its declared type; it is never created or evaluated.
 */
final class TypedConstraintRule extends AutomaticQueryRule {

    static final String ID = "AUT-007";

    TypedConstraintRule() {
        super(ID);
    }

    @Override
    List<Finding> inspect(AutomaticQuery query) {
        return query.conditions().stream().filter(ConditionBinding::typed).flatMap(binding -> findings(query, binding)).toList();
    }

    private Stream<Finding> findings(AutomaticQuery query, ConditionBinding binding) {
        String constraint = binding.type().type().simpleName();
        if (JakartaConstraints.isRejected(binding.type().type().name())) {
            return Stream.of(new Finding("declares the constraint parameter '" + binding.parameter().name() + "' of type " + constraint
                    + ", which JNoSQL does not support",
                    "Use a supported constraint such as EqualTo, NotEqualTo, GreaterThan, LessThan, AtLeast, AtMost, Between, In, NotIn or Like."));
        }
        return semantic(query, binding).stream();
    }
}
