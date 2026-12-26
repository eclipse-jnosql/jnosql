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

import org.eclipse.jnosql.communication.ReferenceToken;

import java.lang.reflect.Array;
import java.time.temporal.TemporalAccessor;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Formats plain Java objects as human-readable query literals without evaluating anything.
 * Only well-known immutable types are rendered by value; any other object is shown by its type.
 * Internal implementation; not part of the supported API.
 */
public final class LiteralFormatter {

    private static final String NULL = "NULL";

    private LiteralFormatter() {
    }

    /**
     * @param value the object to format, may be {@code null}
     * @return the readable literal, for example {@code 'Otavio'}, {@code 100}, {@code TRUE} or {@code NULL}
     */
    public static String format(Object value) {
        return switch (value) {
            case null -> NULL;
            case CharSequence text -> quote(text.toString());
            case Character character -> quote(character.toString());
            case Boolean bool -> bool ? "TRUE" : "FALSE";
            case Number number -> number.toString();
            case Enum<?> constant -> enumeration(constant);
            case ReferenceToken token -> token.value();
            case TemporalAccessor temporal -> quote(temporal.toString());
            case UUID uuid -> quote(uuid.toString());
            case Collection<?> items -> group(items.stream().map(LiteralFormatter::format).toList());
            case Object array when array.getClass().isArray() -> group(IntStream.range(0, Array.getLength(array))
                    .mapToObj(index -> format(Array.get(array, index))).toList());
            default -> "<" + value.getClass().getSimpleName() + ">";
        };
    }

    /**
     * @param items the already formatted items
     * @return the items as a parenthesized, comma separated group, for example {@code (1, 2, 3)}
     */
    public static String group(List<String> items) {
        return items.stream().collect(Collectors.joining(", ", "(", ")"));
    }

    private static String quote(String text) {
        return "'" + text.replace("'", "''") + "'";
    }

    private static String enumeration(Enum<?> constant) {
        var type = constant.getDeclaringClass();
        var name = type.getCanonicalName() != null ? type.getCanonicalName() : type.getName();
        return name + "." + constant.name();
    }
}
