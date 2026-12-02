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
 *  Matheus Oliveira
 */
package org.eclipse.jnosql.communication.query.data;

import org.eclipse.jnosql.communication.QueryException;
import org.eclipse.jnosql.communication.query.BooleanQueryValue;
import org.eclipse.jnosql.communication.query.EnumQueryValue;
import org.eclipse.jnosql.communication.query.NumberQueryValue;
import org.eclipse.jnosql.communication.query.QueryPath;
import org.eclipse.jnosql.communication.query.QueryValue;
import org.eclipse.jnosql.communication.query.StringQueryValue;
import org.eclipse.jnosql.communication.query.TemporalQueryValue;
import org.eclipse.jnosql.query.grammar.data.JDQLParser;

import java.util.Locale;
import java.util.function.Function;
import java.util.logging.Level;
import java.util.logging.Logger;

enum PrimaryFunction implements Function<JDQLParser.Primary_expressionContext, QueryValue<?>> {

    INSTANCE;

    private static final Logger LOGGER = Logger.getLogger(PrimaryFunction.class.getName());

    @Override
    public QueryValue<?> apply(JDQLParser.Primary_expressionContext context) {
        if (context.literal() != null) {
            return literal(context.literal());
        } else if (context.input_parameter() != null) {
            return DefaultQueryValue.of(context.input_parameter().getText());
        } else if (context.special_expression() != null) {
            var special = context.special_expression();
            if (special.LOCAL() != null) {
                if (special.DATETIME() != null) {
                    return TemporalQueryValue.LOCAL_DATETIME;
                }
                return special.DATE() != null ? TemporalQueryValue.LOCAL_DATE : TemporalQueryValue.LOCAL_TIME;
            }
            var specialExpression = special.getText();
            return switch (specialExpression.toUpperCase(Locale.US)) {
                case "TRUE" -> BooleanQueryValue.TRUE;
                case "FALSE" -> BooleanQueryValue.FALSE;
                default ->
                        throw new UnsupportedOperationException("The special expression is not supported yet: " + specialExpression);
            };
        } else if (context.function_expression() != null) {
            var functionExpression = context.function_expression();
            var functionName = FunctionType.from(functionExpression);
            var params = functionExpression.scalar_expression().stream()
                    .map(ScalarFunction.INSTANCE)
                    .toArray();
            return new FunctionQueryValue(new DefaultFunction(functionName, params));
        } else if (context.enum_literal() != null) {
            Enum<?> value = EnumConverter.INSTANCE.apply(context.enum_literal().getText());
            return EnumQueryValue.of(value);
        } else if (context.state_field_path_expression() != null) {
            var stateContext = context.state_field_path_expression();
            var stateContextText = stateContext.getText();
            try {
                Enum<?> value = EnumConverter.INSTANCE.apply(stateContextText);
                return EnumQueryValue.of(value);
            } catch (QueryException exp) {
                LOGGER.log(Level.FINE, "define the enum converter and trying to parse as a path: " + stateContextText, exp);
                return QueryPath.of(stateContextText);
            }
        }
        throw new UnsupportedOperationException("The primary expression is not supported yet: " + context.getText());
    }

    static QueryValue<?> literal(JDQLParser.LiteralContext literal) {
        var sign = literal.MINUS() != null ? "-" : "";
        if (literal.STRING() != null) {
            String text = literal.STRING().getText();
            return StringQueryValue.of(text.substring(1, text.length() - 1));
        } else if (literal.INTEGER() != null) {
            return NumberQueryValue.of(Integer.valueOf(sign + literal.INTEGER().getText()));
        }
        return NumberQueryValue.of(Double.valueOf(sign + literal.DOUBLE().getText()));
    }
}
