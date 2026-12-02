/*
 *  Copyright (c) 2024 Contributors to the Eclipse Foundation
 *  All rights reserved. This program and the accompanying materials
 *  are made available under the terms of the Eclipse Public License 2.0
 *  and Apache License v2.0 which accompanies this distribution.
 *  The Eclipse Public License is available at https://www.eclipse.org/legal/epl-2.0
 *  and the Apache License v2.0 is available at https://www.apache.org/licenses/LICENSE-2.0.
 *  You may elect to redistribute this code under either of these licenses.
 *  Contributors:
 *  Otavio Santana
 */
package org.eclipse.jnosql.communication.query.data;

import org.eclipse.jnosql.communication.query.QueryValue;
import org.eclipse.jnosql.query.grammar.data.JDQLParser;

import java.util.function.Function;

/**
 * Translates a JDQL scalar expression into a {@link QueryValue}. The operators are translated into the structured
 * function of the corresponding operation, such as {@code price * quantity} into {@code MULTIPLY(price, quantity)},
 * preserving the nesting defined by the grammar: unary operators bind tighter than {@code *} and {@code /},
 * which bind tighter than {@code +} and {@code -}, which bind tighter than {@code ||}, and every binary operator
 * is left-associative. Nothing is evaluated by the parser.
 */
enum ScalarFunction implements Function<JDQLParser.Scalar_expressionContext, QueryValue<?>> {

    INSTANCE;

    @Override
    public QueryValue<?> apply(JDQLParser.Scalar_expressionContext context) {
        if (context.primary_expression() != null) {
            return PrimaryFunction.INSTANCE.apply(context.primary_expression());
        }
        if (context.LPAREN() != null) {
            return apply(context.scalar_expression(0));
        }
        var operands = context.scalar_expression();
        if (operands.size() == 1) {
            var name = context.MINUS() != null ? "NEGATE" : "POSITIVE";
            return function(name, apply(operands.get(0)));
        }
        return function(binary(context), apply(operands.get(0)), apply(operands.get(1)));
    }

    private static String binary(JDQLParser.Scalar_expressionContext context) {
        if (context.MUL() != null) {
            return "MULTIPLY";
        } else if (context.DIV() != null) {
            return "DIVIDE";
        } else if (context.PLUS() != null) {
            return "ADD";
        } else if (context.MINUS() != null) {
            return "SUBTRACT";
        } else if (context.CONCAT() != null) {
            return "CONCAT";
        }
        throw new UnsupportedOperationException("The scalar expression is not supported yet: " + context.getText());
    }

    static QueryValue<?> function(String name, Object... params) {
        return new FunctionQueryValue(new DefaultFunction(name, params));
    }
}
