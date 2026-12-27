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
 * {@code AUT-006}: a parameter annotated with {@code @Is} whose constraint JNoSQL does not support, that is also a typed
 * constraint, or whose operator or operand type does not suit the attribute.
 */
final class IsConstraintRule extends AutomaticQueryRule {

    static final String ID = "AUT-006";

    IsConstraintRule() {
        super(ID);
    }

    @Override
    List<Finding> inspect(AutomaticQuery query) {
        return query.conditions().stream().filter(binding -> binding.is().isPresent()).flatMap(binding -> findings(query, binding)).toList();
    }

    private Stream<Finding> findings(AutomaticQuery query, ConditionBinding binding) {
        String constraint = binding.is().orElseThrow();
        if (binding.typed()) {
            return Stream.of(new Finding("annotates the constraint parameter '" + binding.parameter().name() + "' with @Is",
                    "Remove @Is; a constraint typed parameter already defines the condition."));
        }
        if (JakartaConstraints.operation(constraint).isEmpty()) {
            return Stream.of(new Finding("declares @Is(" + constraint.substring(constraint.lastIndexOf('.') + 1) + ") on the parameter '"
                    + binding.parameter().name() + "', which JNoSQL does not support",
                    "Use a supported constraint such as EqualTo, NotEqualTo, GreaterThan, LessThan, AtLeast, AtMost, In, NotIn, Like or NotLike."));
        }
        return semantic(query, binding).stream();
    }
}
