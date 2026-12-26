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

import org.eclipse.jnosql.communication.ParamValue;
import org.eclipse.jnosql.communication.Value;
import org.eclipse.jnosql.communication.format.FunctionFormatter;
import org.eclipse.jnosql.communication.format.LiteralFormatter;
import org.eclipse.jnosql.communication.format.ParameterFormatter;
import org.eclipse.jnosql.communication.format.ReadableValue;
import org.eclipse.jnosql.communication.function.EvaluableFunction;
import org.eclipse.jnosql.communication.function.Function;

import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

/**
 * Builds the readable form of a {@link CriteriaOperand.Constant}. Parameters are shown by name, and lazy values
 * by the description they give of their own structure, so formatting never evaluates them nor reads a bound
 * parameter. Only plain values, which hold an already materialized object, are read; any other implementation is shown as an opaque value.
 */
final class ConstantFormatter {

    private static final String OPAQUE_VALUE = "<value>";
    private static final String CYCLE = "<cycle>";
    private static final Class<?> PLAIN = Value.of("").getClass();
    private static final Class<?> NULL = Value.ofNull().getClass();

    private ConstantFormatter() {
    }

    static String format(Value value) {
        return format(value, newPath());
    }

    private static String format(Value value, Set<Object> path) {
        if (value instanceof ParamValue parameter) {
            return ParameterFormatter.of(parameter.getName());
        }
        if (value instanceof ReadableValue readable) {
            return readable.readable();
        }
        if (value instanceof EvaluableFunction function) {
            return FunctionFormatter.format(function);
        }
        return plain(value) ? literal(value.get(), path) : OPAQUE_VALUE;
    }

    static boolean isNull(Value value) {
        return plain(value) && value.get() == null;
    }

    static List<String> pair(Value value) {
        if (plain(value) && value.get() instanceof Collection<?> items && items.size() == 2) {
            var path = newPath();
            path.add(items);
            return items.stream().map(item -> item(item, path)).toList();
        }
        return List.of();
    }

    static Object materialized(Value value) {
        return plain(value) ? value.get() : null;
    }

    // an unknown implementation may compute its result on every read, so it is never read
    private static boolean plain(Value value) {
        return value.getClass() == PLAIN || value.getClass() == NULL;
    }

    private static String literal(Object object, Set<Object> path) {
        if (object instanceof Function function) {
            return FunctionFormatter.format(function);
        }
        if (object instanceof Collection<?> items) {
            if (!path.add(items)) {
                return CYCLE;
            }
            try {
                return LiteralFormatter.group(items.stream().map(item -> item(item, path)).toList());
            } finally {
                path.remove(items);
            }
        }
        return LiteralFormatter.format(object);
    }

    private static String item(Object item, Set<Object> path) {
        return item instanceof Value value ? format(value, path) : literal(item, path);
    }

    private static Set<Object> newPath() {
        return Collections.newSetFromMap(new IdentityHashMap<>());
    }
}
