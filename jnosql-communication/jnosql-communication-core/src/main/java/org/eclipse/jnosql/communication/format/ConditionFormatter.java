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
package org.eclipse.jnosql.communication.format;

import org.eclipse.jnosql.communication.Condition;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Composes already formatted operands and conditions into the readable form of a predicate or a logical group.
 * Every logical group and every {@code BETWEEN} predicate is parenthesized when nested, so the grouping never
 * depends on operator precedence. Internal implementation; not part of the supported API.
 */
public final class ConditionFormatter {

    private static final int GROUPED = 0;

    private ConditionFormatter() {
    }

    /**
     * Formats a comparison between two operands.
     *
     * @param left     the formatted left operand
     * @param operator the comparison condition
     * @param right    the formatted right operand
     * @param negated  whether the predicate is negated
     * @return for example {@code price >= 100}, {@code price <> 100}, {@code name NOT LIKE 'A%'}
     */
    public static Fragment predicate(String left, Condition operator, String right, boolean negated) {
        var text = left + " " + (negated ? negatedSymbol(operator) : symbol(operator)) + " " + right;
        return Fragment.atom(negated && !hasNegatedForm(operator) ? "NOT (" + text + ")" : text);
    }

    /**
     * Formats a null check.
     *
     * @param operand the formatted operand
     * @param negated whether the predicate is negated
     * @return {@code operand IS NULL} or {@code operand IS NOT NULL}
     */
    public static Fragment isNull(String operand, boolean negated) {
        return Fragment.atom(operand + (negated ? " IS NOT NULL" : " IS NULL"));
    }

    /**
     * Formats a pattern match with an escape character.
     *
     * @param operand the formatted operand
     * @param pattern the formatted pattern
     * @param escape  the formatted escape character
     * @param negated whether the predicate is negated
     * @return for example {@code name LIKE 'A!_%' ESCAPE '!'}
     */
    public static Fragment likeWithEscape(String operand, String pattern, String escape, boolean negated) {
        return Fragment.atom(operand + (negated ? " NOT LIKE " : " LIKE ") + pattern + " ESCAPE " + escape);
    }

    /**
     * Formats a range check.
     *
     * @param operand the formatted operand
     * @param lower   the formatted lower bound
     * @param upper   the formatted upper bound
     * @param negated whether the predicate is negated
     * @return a grouped fragment, so that its {@code AND} is never confused with a logical one
     */
    public static Fragment between(String operand, String lower, String upper, boolean negated) {
        return new Fragment(operand + (negated ? " NOT BETWEEN " : " BETWEEN ") + lower + " AND " + upper, GROUPED);
    }

    /**
     * Joins formatted conditions with a logical operator.
     *
     * @param operator the {@link Condition#AND} or {@link Condition#OR} operator
     * @param operands the formatted conditions, in their original order
     * @return a grouped fragment joining the operands, each nested group being parenthesized
     */
    public static Fragment logical(Condition operator, List<Fragment> operands) {
        var text = operands.stream().map(ConditionFormatter::nested)
                .collect(Collectors.joining(" " + operator.name() + " "));
        return new Fragment(text, GROUPED);
    }

    /**
     * Negates a formatted condition.
     *
     * @param operand the formatted condition to negate
     * @return {@code NOT} applied to the whole operand
     */
    public static Fragment negation(Fragment operand) {
        return Fragment.atom("NOT " + nested(operand));
    }

    /**
     * Reports a condition that has no readable representation.
     *
     * @param operator the condition that cannot be represented
     * @return an explicit diagnostic, never a different supported operation
     */
    public static Fragment unsupported(Condition operator) {
        return Fragment.atom("<unsupported condition: " + operator + ">");
    }

    /**
     * Marks the comparisons of a condition as case insensitive.
     *
     * @param operand the formatted condition whose comparisons ignore case
     * @return the operand wrapped as {@code IGNORE_CASE(...)}
     */
    public static Fragment ignoreCase(Fragment operand) {
        return Fragment.atom("IGNORE_CASE(" + operand.text() + ")");
    }

    private static String nested(Fragment fragment) {
        return fragment.precedence() == GROUPED ? "(" + fragment.text() + ")" : fragment.text();
    }

    private static boolean hasNegatedForm(Condition operator) {
        return switch (operator) {
            case EQUALS, IN, LIKE -> true;
            default -> false;
        };
    }

    private static String symbol(Condition operator) {
        return switch (operator) {
            case EQUALS -> "=";
            case GREATER_THAN -> ">";
            case GREATER_EQUALS_THAN -> ">=";
            case LESSER_THAN -> "<";
            case LESSER_EQUALS_THAN -> "<=";
            default -> operator.name().replace('_', ' ');
        };
    }

    private static String negatedSymbol(Condition operator) {
        return switch (operator) {
            case EQUALS -> "<>";
            case IN -> "NOT IN";
            case LIKE -> "NOT LIKE";
            default -> symbol(operator);
        };
    }
}
