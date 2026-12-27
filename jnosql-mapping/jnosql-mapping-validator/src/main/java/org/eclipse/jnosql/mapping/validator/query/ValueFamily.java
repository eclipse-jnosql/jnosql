/*
 *  Copyright (c) 2026 Contributors to the Eclipse Foundation
 *   All rights reserved. This program and the accompanying materials
 *   are made available under the terms of the Eclipse Public License 2.0
 *   and Apache License v2.0 which accompanies this distribution.
 *   The Eclipse Public License is available at https://www.eclipse.org/legal/epl-2.0
 *   and the Apache License v2.0 is available at https://www.apache.org/licenses/LICENSE-2.0.
 *
 *   You may elect to redistribute this code under either of these licenses.
 *
 *   Contributors:
 *
 *   Otavio Santana
 */
package org.eclipse.jnosql.mapping.validator.query;

import org.eclipse.jnosql.mapping.validator.model.TypeDescriptor;

import java.util.Set;

/**
 * The families of values a query can compare, following the Jakarta Query typing: numbers with each other, text with
 * text, and so on. Only a closed set of well-known JDK types belongs to a family; any other type, such as an enum or a
 * custom value type, is {@link #OTHER}, because a converter or a value reader may give it any behavior.
 */
enum ValueFamily {

    NUMBER(true),
    TEXT(true),
    BOOLEAN(false),
    TEMPORAL(true),
    UUID(false),
    OTHER(false);

    private static final Set<String> NUMBERS = Set.of("java.lang.Byte", "java.lang.Short", "java.lang.Integer", "java.lang.Long",
            "java.lang.Float", "java.lang.Double", "java.math.BigInteger", "java.math.BigDecimal", "java.lang.Number");
    private static final Set<String> TEXTS = Set.of("java.lang.String", "java.lang.Character", "java.lang.CharSequence");
    private static final Set<String> TEMPORALS = Set.of("java.time.LocalDate", "java.time.LocalDateTime", "java.time.LocalTime",
            "java.time.Instant", "java.time.OffsetDateTime", "java.time.OffsetTime", "java.time.ZonedDateTime", "java.time.Year",
            "java.time.YearMonth", "java.util.Date", "java.util.Calendar");

    private final boolean ordered;

    ValueFamily(boolean ordered) {
        this.ordered = ordered;
    }

    boolean ordered() {
        return ordered;
    }

    static ValueFamily of(TypeDescriptor type) {
        String name = type.name();
        if (NUMBERS.contains(name)) {
            return NUMBER;
        }
        if (TEXTS.contains(name)) {
            return TEXT;
        }
        if (TEMPORALS.contains(name)) {
            return TEMPORAL;
        }
        if ("java.lang.Boolean".equals(name)) {
            return BOOLEAN;
        }
        return "java.util.UUID".equals(name) ? UUID : OTHER;
    }
}
