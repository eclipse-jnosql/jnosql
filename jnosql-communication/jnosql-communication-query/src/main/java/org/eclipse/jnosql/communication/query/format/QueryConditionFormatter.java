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
package org.eclipse.jnosql.communication.query.format;

import org.eclipse.jnosql.communication.Condition;
import org.eclipse.jnosql.communication.format.ConditionFormatter;
import org.eclipse.jnosql.communication.format.Fragment;
import org.eclipse.jnosql.communication.query.ArrayQueryValue;
import org.eclipse.jnosql.communication.query.ConditionQueryValue;
import org.eclipse.jnosql.communication.query.Function;
import org.eclipse.jnosql.communication.query.NullQueryValue;
import org.eclipse.jnosql.communication.query.QueryCondition;
import org.eclipse.jnosql.communication.query.QueryValue;
import org.eclipse.jnosql.communication.query.ValueType;

import java.util.List;

/**
 * Reads the structure of a {@link QueryCondition} and delegates the text to {@link ConditionFormatter} and the
 * operands to {@link QueryValueFormatter}. Nothing is evaluated.
 */
public final class QueryConditionFormatter {

    private static final String LIKE_FUNCTION = "LIKE";

    private QueryConditionFormatter() {
    }

    public static String format(QueryCondition condition) {
        return fragment(condition).text();
    }

    private static Fragment fragment(QueryCondition condition) {
        var operator = condition.condition();
        return switch (operator) {
            case AND, OR -> logical(condition, operator);
            case NOT -> negation(condition);
            case IGNORE_CASE -> ignoreCase(condition);
            default -> predicate(condition, false);
        };
    }

    private static Fragment logical(QueryCondition condition, Condition operator) {
        var operands = operands(condition);
        if (operands.isEmpty()) {
            return ConditionFormatter.unsupported(operator);
        }
        return ConditionFormatter.logical(operator, operands.stream().map(QueryConditionFormatter::fragment).toList());
    }

    private static Fragment negation(QueryCondition condition) {
        var operands = operands(condition);
        if (operands.size() != 1) {
            return ConditionFormatter.unsupported(Condition.NOT);
        }
        var operand = operands.getFirst();
        return isPredicate(operand) ? predicate(operand, true) : ConditionFormatter.negation(fragment(operand));
    }

    private static Fragment ignoreCase(QueryCondition condition) {
        var operands = operands(condition);
        if (operands.size() != 1) {
            return ConditionFormatter.unsupported(Condition.IGNORE_CASE);
        }
        return ConditionFormatter.ignoreCase(fragment(operands.getFirst()));
    }

    private static Fragment predicate(QueryCondition condition, boolean negated) {
        QueryValue<?> left;
        try {
            left = condition.leftOperand();
        } catch (UnsupportedOperationException exception) {
            return ConditionFormatter.unsupported(condition.condition());
        }
        var right = condition.rightOperand();
        var operator = condition.condition();
        if (isLikeWithEscape(left, operator, right)) {
            var params = ((Function) left.get()).params();
            return ConditionFormatter.likeWithEscape(QueryValueFormatter.format(params[0]),
                    QueryValueFormatter.format(params[1]), QueryValueFormatter.format(params[2]), negated);
        }
        var leftText = QueryValueFormatter.format(left);
        if (operator == Condition.EQUALS && right instanceof NullQueryValue) {
            return ConditionFormatter.isNull(leftText, negated);
        }
        if (operator == Condition.BETWEEN && right instanceof ArrayQueryValue bounds && bounds.get().length == 2) {
            var values = bounds.get();
            return ConditionFormatter.between(leftText, QueryValueFormatter.format(values[0]),
                    QueryValueFormatter.format(values[1]), negated);
        }
        return ConditionFormatter.predicate(leftText, operator, QueryValueFormatter.format(right), negated);
    }

    private static boolean isLikeWithEscape(QueryValue<?> left, Condition operator, QueryValue<?> right) {
        return operator == Condition.EQUALS
                && left.type() == ValueType.FUNCTION
                && left.get() instanceof Function function
                && LIKE_FUNCTION.equalsIgnoreCase(function.name())
                && function.params().length == 3
                && right.type() == ValueType.BOOLEAN
                && Boolean.TRUE.equals(right.get());
    }

    private static boolean isPredicate(QueryCondition condition) {
        return switch (condition.condition()) {
            case AND, OR, NOT, IGNORE_CASE -> false;
            default -> true;
        };
    }

    private static List<QueryCondition> operands(QueryCondition condition) {
        return condition.rightOperand() instanceof ConditionQueryValue value ? value.get() : List.of();
    }
}
