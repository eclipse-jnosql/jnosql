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

    /**
     * Formats a function as readable text.
     *
     * @param function the function to format
     * @return the readable representation
     */
    public static String format(Function function) {
        return fragment(function).text();
    }

    private static Fragment fragment(Function function) {
        var operands = function.arguments().stream().map(FunctionFormatter::argument).toList();
        return ScalarExpressionFormatter.format(function.name(), operands);
    }

    private static Fragment argument(FunctionArgument argument) {
        return switch (argument) {
            case FunctionArgument.Literal literal -> Fragment.atom(LiteralFormatter.format(literal.value()));
            case FunctionArgument.NamedParameter parameter -> Fragment.atom(ParameterFormatter.named(parameter.name()));
            case FunctionArgument.PositionalParameter parameter ->
                    Fragment.atom(ParameterFormatter.positional(parameter.position()));
            case FunctionArgument.AttributePath path -> Fragment.atom(path.path());
            case FunctionArgument.EvaluableArgument nested -> fragment(nested.function());
            case FunctionArgument.NativeArgument nested -> fragment(nested.function());
            case FunctionArgument.ValueArgument value -> value(value.value());
        };
    }

    // any other value may hold a bound parameter, which must not be exposed
    private static Fragment value(Value value) {
        return switch (value) {
            case ParamValue parameter -> Fragment.atom(ParameterFormatter.of(parameter.getName()));
            case EvaluableFunction function -> fragment(function);
            case ReadableValue readable -> readable.fragment();
            default -> Fragment.atom(OPAQUE_VALUE);
        };
    }
}
