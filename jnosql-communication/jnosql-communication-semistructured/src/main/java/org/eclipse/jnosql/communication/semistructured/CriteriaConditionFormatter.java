/*
 *  Copyright (c) 2026 Contributors to the Eclipse Foundation
 *   All rights reserved. This program and the accompanying materials
 *  are made available under the terms of the Eclipse Public License 2.0
 * and Apache License v2.0 which accompanies this distribution.
 * The Eclipse Public License is available at https://www.eclipse.org/legal/epl-2.0
 * and the Apache License v2.0 is available at https://www.apache.org/licenses/LICENSE-2.0.
 * You may elect to redistribute this code under either of these licenses.
 *
 */
package org.eclipse.jnosql.communication.semistructured;

import org.eclipse.jnosql.communication.Condition;
import org.eclipse.jnosql.communication.format.ConditionFormatter;
import org.eclipse.jnosql.communication.format.Fragment;

import java.util.List;
import java.util.Optional;

/**
 * Reads the structure of a {@link CriteriaCondition} and delegates the text to {@link ConditionFormatter} and the
 * operands to their own readable form. Nothing is evaluated and no bound value is read.
 */
final class CriteriaConditionFormatter {

    private CriteriaConditionFormatter() {
    }

    static String format(CriteriaCondition condition) {
        return fragment(condition).text();
    }

    private static Fragment fragment(CriteriaCondition condition) {
        var operator = condition.condition();
        return switch (operator) {
            case AND, OR -> logical(condition, operator);
            case NOT -> negation(condition);
            case IGNORE_CASE -> single(condition).map(CriteriaConditionFormatter::fragment)
                    .map(ConditionFormatter::ignoreCase)
                    .orElseGet(() -> ConditionFormatter.unsupported(operator));
            default -> predicate(condition, false);
        };
    }

    private static Fragment logical(CriteriaCondition condition, Condition operator) {
        var operands = operands(condition);
        if (operands.isEmpty()) {
            return ConditionFormatter.unsupported(operator);
        }
        return ConditionFormatter.logical(operator, operands.stream().map(CriteriaConditionFormatter::fragment).toList());
    }

    private static Fragment negation(CriteriaCondition condition) {
        return single(condition).map(operand -> isPredicate(operand)
                        ? predicate(operand, true)
                        : ConditionFormatter.negation(fragment(operand)))
                .orElseGet(() -> ConditionFormatter.unsupported(Condition.NOT));
    }

    private static Fragment predicate(CriteriaCondition condition, boolean negated) {
        var operator = condition.condition();
        var left = condition.leftOperand();
        var right = condition.rightOperand();
        var leftText = left.toString();
        if (right instanceof CriteriaOperand.Constant constant) {
            if (operator == Condition.EQUALS && ConstantFormatter.isNull(constant.value())) {
                return ConditionFormatter.isNull(leftText, negated);
            }
            var bounds = ConstantFormatter.pair(constant.value());
            if (operator == Condition.BETWEEN && !bounds.isEmpty()) {
                return ConditionFormatter.between(leftText, bounds.get(0), bounds.get(1), negated);
            }
        }
        return ConditionFormatter.predicate(leftText, operator, right.toString(), negated);
    }

    private static boolean isPredicate(CriteriaCondition condition) {
        return switch (condition.condition()) {
            case AND, OR, NOT, IGNORE_CASE -> false;
            default -> true;
        };
    }

    private static List<CriteriaCondition> operands(CriteriaCondition condition) {
        var value = nested(condition);
        if (value instanceof List<?> items && items.stream().allMatch(CriteriaCondition.class::isInstance)) {
            return items.stream().map(CriteriaCondition.class::cast).toList();
        }
        return List.of();
    }

    private static Optional<CriteriaCondition> single(CriteriaCondition condition) {
        return nested(condition) instanceof CriteriaCondition operand
                ? Optional.of(operand) : Optional.empty();
    }

    private static Object nested(CriteriaCondition condition) {
        return ConstantFormatter.materialized(condition.element().value());
    }
}
