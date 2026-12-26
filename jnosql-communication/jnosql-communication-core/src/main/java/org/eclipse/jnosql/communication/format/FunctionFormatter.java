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

import org.eclipse.jnosql.communication.ParamValue;
import org.eclipse.jnosql.communication.Value;
import org.eclipse.jnosql.communication.function.EvaluableFunction;
import org.eclipse.jnosql.communication.function.Function;
import org.eclipse.jnosql.communication.function.FunctionArgument;

/**
 * Builds the readable form of a function from its name and arguments only: nothing is evaluated and no bound
 * value is read. Internal implementation; not part of the supported API.
 */
public final class FunctionFormatter {

    private static final String OPAQUE_VALUE = "<value>";

    private FunctionFormatter() {
    }

    public static String format(Function function) {
        return fragment(function).text();
    }

    private static Fragment fragment(Function function) {
        var operands = function.arguments().stream().map(FunctionFormatter::argument).toList();
        return ScalarExpressionFormatter.format(function.name(), operands);
    }

    private static Fragment argument(FunctionArgument argument) {
        if (argument instanceof FunctionArgument.Literal literal) {
            return Fragment.atom(LiteralFormatter.format(literal.value()));
        }
        if (argument instanceof FunctionArgument.NamedParameter parameter) {
            return Fragment.atom(ParameterFormatter.named(parameter.name()));
        }
        if (argument instanceof FunctionArgument.PositionalParameter parameter) {
            return Fragment.atom(ParameterFormatter.positional(parameter.position()));
        }
        if (argument instanceof FunctionArgument.AttributePath path) {
            return Fragment.atom(path.path());
        }
        if (argument instanceof FunctionArgument.EvaluableArgument nested) {
            return fragment(nested.function());
        }
        if (argument instanceof FunctionArgument.NativeArgument nested) {
            return fragment(nested.function());
        }
        if (argument instanceof FunctionArgument.ValueArgument value) {
            return value(value.value());
        }
        throw new IllegalArgumentException("Unsupported function argument: " + argument.getClass().getName());
    }

    // any other value may hold a bound parameter, which must not be exposed
    private static Fragment value(Value value) {
        if (value instanceof ParamValue parameter) {
            return Fragment.atom(ParameterFormatter.of(parameter.getName()));
        }
        if (value instanceof EvaluableFunction function) {
            return fragment(function);
        }
        if (value instanceof ReadableValue readable) {
            return readable.fragment();
        }
        return Fragment.atom(OPAQUE_VALUE);
    }
}
