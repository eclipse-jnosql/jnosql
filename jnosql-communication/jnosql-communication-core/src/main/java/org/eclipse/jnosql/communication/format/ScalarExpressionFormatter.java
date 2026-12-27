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

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Formats a function call, or a scalar operation as an infix or prefix expression, from already formatted operands.
 * Operators follow the Jakarta Data query language precedence: unary, {@code * /}, {@code + -} and {@code ||}.
 * Parentheses are added only where they are required to preserve the structure of the expression.
 * Internal implementation; not part of the supported API.
 */
public final class ScalarExpressionFormatter {

    private static final int CONCAT = 1;
    private static final int ADDITIVE = 2;
    private static final int MULTIPLICATIVE = 3;
    private static final int UNARY = 4;

    private static final Map<String, Infix> INFIX = Map.of(
            "ADD", new Infix("+", ADDITIVE),
            "SUBTRACT", new Infix("-", ADDITIVE),
            "MULTIPLY", new Infix("*", MULTIPLICATIVE),
            "DIVIDE", new Infix("/", MULTIPLICATIVE),
            "CONCAT", new Infix("||", CONCAT));

    private static final Map<String, String> PREFIX = Map.of("NEGATE", "-", "POSITIVE", "+");

    private ScalarExpressionFormatter() {
    }

    private record Infix(String symbol, int precedence) {
    }

    /**
     * Formats a function or scalar operation.
     *
     * @param name     the function or scalar operation name
     * @param operands the formatted operands
     * @return the readable expression, for example {@code price * quantity} or {@code UPPER(name)}
     */
    public static Fragment format(String name, List<Fragment> operands) {
        Objects.requireNonNull(name, "name is required");
        Objects.requireNonNull(operands, "operands are required");
        var key = name.toUpperCase(Locale.ROOT);
        var infix = INFIX.get(key);
        if (infix != null && operands.size() == 2) {
            return infix(infix, operands.get(0), operands.get(1));
        }
        var prefix = PREFIX.get(key);
        if (prefix != null && operands.size() == 1) {
            return prefix(prefix, operands.get(0));
        }
        return Fragment.atom(name + operands.stream().map(Fragment::text)
                .collect(Collectors.joining(", ", "(", ")")));
    }

    private static Fragment infix(Infix operator, Fragment left, Fragment right) {
        var leftText = left.precedence() < operator.precedence() ? parenthesize(left) : left.text();
        // the right side keeps its parentheses at equal precedence because - and / are not associative
        var rightText = right.precedence() <= operator.precedence() ? parenthesize(right) : right.text();
        return new Fragment(leftText + " " + operator.symbol() + " " + rightText, operator.precedence());
    }

    private static Fragment prefix(String symbol, Fragment operand) {
        var signed = operand.text().startsWith("-") || operand.text().startsWith("+");
        var text = operand.precedence() <= UNARY || signed ? parenthesize(operand) : operand.text();
        return new Fragment(symbol + text, UNARY);
    }

    private static String parenthesize(Fragment fragment) {
        return "(" + fragment.text() + ")";
    }
}
