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
import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.OffsetTime;
import java.time.Year;
import java.time.YearMonth;
import java.time.ZonedDateTime;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Formats plain Java objects as human-readable query literals without evaluating anything.
 * Only well-known immutable types, matched by their exact class, are rendered by value, so no application-defined
 * {@code toString()} is ever invoked; any other object is shown by its type. Self-referencing containers are
 * shown as a cycle placeholder.
 * Internal implementation; not part of the supported API.
 */
public final class LiteralFormatter {

    private static final String NULL = "NULL";
    private static final String CYCLE = "<cycle>";

    private static final Set<Class<?>> NUMBERS = Set.of(Byte.class, Short.class, Integer.class, Long.class,
            Float.class, Double.class, BigInteger.class, BigDecimal.class);

    private static final Set<Class<?>> TEMPORALS = Set.of(LocalDate.class, LocalDateTime.class, LocalTime.class,
            OffsetDateTime.class, OffsetTime.class, ZonedDateTime.class, Instant.class, Year.class, YearMonth.class);

    private LiteralFormatter() {
    }

    /**
     * @param value the object to format, may be {@code null}
     * @return the readable literal, for example {@code 'Otavio'}, {@code 100}, {@code TRUE} or {@code NULL}
     */
    public static String format(Object value) {
        return format(value, Collections.newSetFromMap(new IdentityHashMap<>()));
    }

    // path holds the containers being formatted, so a repeated value that is not cyclic is still shown
    private static String format(Object value, Set<Object> path) {
        if (value == null) {
            return NULL;
        }
        if (value instanceof String text) {
            return quote(text);
        }
        if (value instanceof Character character) {
            return quote(character.toString());
        }
        if (value instanceof Boolean bool) {
            return bool ? "TRUE" : "FALSE";
        }
        if (value instanceof Number number && NUMBERS.contains(number.getClass())) {
            return number.toString();
        }
        if (value instanceof Enum<?> constant) {
            return enumeration(constant);
        }
        if (value instanceof ReferenceToken token) {
            return token.value();
        }
        if (value instanceof UUID uuid) {
            return quote(uuid.toString());
        }
        if (TEMPORALS.contains(value.getClass())) {
            return quote(value.toString());
        }
        if (value instanceof Collection<?> items) {
            return container(items, path, () -> group(items.stream().map(item -> format(item, path)).toList()));
        }
        if (value.getClass().isArray()) {
            return container(value, path, () -> group(IntStream.range(0, Array.getLength(value))
                    .mapToObj(index -> format(Array.get(value, index), path)).toList()));
        }
        return "<" + value.getClass().getSimpleName() + ">";
    }

    private static String container(Object container, Set<Object> path, Supplier<String> content) {
        if (!path.add(container)) {
            return CYCLE;
        }
        try {
            return content.get();
        } finally {
            path.remove(container);
        }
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
