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

import org.eclipse.jnosql.communication.format.Fragment;
import org.eclipse.jnosql.communication.format.LiteralFormatter;
import org.eclipse.jnosql.communication.format.ParameterFormatter;
import org.eclipse.jnosql.communication.format.ScalarExpressionFormatter;
import org.eclipse.jnosql.communication.query.ArrayQueryValue;
import org.eclipse.jnosql.communication.query.Function;
import org.eclipse.jnosql.communication.query.ParamQueryValue;
import org.eclipse.jnosql.communication.query.QueryValue;

import java.util.Arrays;

/**
 * Builds the readable form of query values and functions from their structure only: lazy functions, temporal
 * expressions and parameters are never resolved.
 */
public final class QueryValueFormatter {

    private QueryValueFormatter() {
    }

    public static String format(Object operand) {
        return fragment(operand).text();
    }

    public static Fragment function(Function function) {
        var operands = Arrays.stream(function.params()).map(QueryValueFormatter::fragment).toList();
        return ScalarExpressionFormatter.format(function.name(), operands);
    }

    private static Fragment fragment(Object operand) {
        if (!(operand instanceof QueryValue<?> value)) {
            return Fragment.atom(LiteralFormatter.format(operand));
        }
        return switch (value.type()) {
            case FUNCTION -> function((Function) value.get());
            case PARAMETER -> Fragment.atom(ParameterFormatter.of(((ParamQueryValue) value).get()));
            case ARRAY -> Fragment.atom(LiteralFormatter.group(
                    Arrays.stream(((ArrayQueryValue) value).get()).map(QueryValueFormatter::format).toList()));
            case NULL, TEMPORAL, PATH, CONDITION -> Fragment.atom(value.toString());
            case STRING, NUMBER, BOOLEAN, ENUM -> Fragment.atom(LiteralFormatter.format(value.get()));
        };
    }
}
