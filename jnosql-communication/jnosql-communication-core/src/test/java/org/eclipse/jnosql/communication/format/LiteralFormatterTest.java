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
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("The literal formatter")
class LiteralFormatterTest {

    enum Status {
        ACTIVE
    }

    @Test
    @DisplayName("should format null, boolean and numeric literals")
    void shouldFormatScalars() {
        assertThat(LiteralFormatter.format(null)).isEqualTo("NULL");
        assertThat(LiteralFormatter.format(true)).isEqualTo("TRUE");
        assertThat(LiteralFormatter.format(false)).isEqualTo("FALSE");
        assertThat(LiteralFormatter.format(100)).isEqualTo("100");
        assertThat(LiteralFormatter.format(-1.5d)).isEqualTo("-1.5");
        assertThat(LiteralFormatter.format(new BigDecimal("10.50"))).isEqualTo("10.50");
    }

    @Test
    @DisplayName("should quote strings and double the embedded quotes")
    void shouldQuoteStrings() {
        assertThat(LiteralFormatter.format("Otavio")).isEqualTo("'Otavio'");
        assertThat(LiteralFormatter.format("O'Neil")).isEqualTo("'O''Neil'");
        assertThat(LiteralFormatter.format("")).isEqualTo("''");
        assertThat(LiteralFormatter.format('c')).isEqualTo("'c'");
    }

    @Test
    @DisplayName("should keep an attribute reference distinct from a string literal")
    void shouldDistinguishReference() {
        assertThat(LiteralFormatter.format(ReferenceToken.of("minimumStock"))).isEqualTo("minimumStock");
        assertThat(LiteralFormatter.format("minimumStock")).isEqualTo("'minimumStock'");
    }

    @Test
    @DisplayName("should qualify an enum constant by its type")
    void shouldFormatEnum() {
        assertThat(LiteralFormatter.format(Status.ACTIVE)).isEqualTo(Status.class.getCanonicalName() + ".ACTIVE");
        assertThat(LiteralFormatter.format(TimeUnit.DAYS)).isEqualTo("java.util.concurrent.TimeUnit.DAYS");
    }

    @Test
    @DisplayName("should quote temporal and UUID values")
    void shouldFormatImmutableValues() {
        var id = UUID.fromString("123e4567-e89b-12d3-a456-426614174000");
        assertThat(LiteralFormatter.format(LocalDate.of(2026, 1, 2))).isEqualTo("'2026-01-02'");
        assertThat(LiteralFormatter.format(id)).isEqualTo("'123e4567-e89b-12d3-a456-426614174000'");
    }

    @Test
    @DisplayName("should format collections and arrays as a group")
    void shouldFormatGroups() {
        assertThat(LiteralFormatter.format(List.of(1, "a", true))).isEqualTo("(1, 'a', TRUE)");
        assertThat(LiteralFormatter.format(new Object[]{1, null})).isEqualTo("(1, NULL)");
        assertThat(LiteralFormatter.format(new int[]{1, 2, 3})).isEqualTo("(1, 2, 3)");
        assertThat(LiteralFormatter.format(List.of())).isEqualTo("()");
        assertThat(LiteralFormatter.format(List.of(List.of(1), List.of(2)))).isEqualTo("((1), (2))");
    }

    @Test
    @DisplayName("should show an unknown object by its type without calling toString")
    void shouldNotCallToStringOnUnknownObjects() {
        var unknown = new Object() {
            @Override
            public String toString() {
                throw new IllegalStateException("must not be called");
            }
        };
        assertThat(LiteralFormatter.format(unknown)).startsWith("<").endsWith(">");
    }

    @Test
    @DisplayName("should not call toString on application-defined text, numbers or temporals")
    void shouldNotCallToStringOnCustomLiterals() {
        var text = new CharSequence() {
            public int length() {
                return 0;
            }

            public char charAt(int index) {
                return 'x';
            }

            public CharSequence subSequence(int start, int end) {
                return this;
            }

            @Override
            public String toString() {
                throw new IllegalStateException("must not be called");
            }
        };
        var number = new Number() {
            public int intValue() {
                return 0;
            }

            public long longValue() {
                return 0;
            }

            public float floatValue() {
                return 0;
            }

            public double doubleValue() {
                return 0;
            }

            @Override
            public String toString() {
                throw new IllegalStateException("must not be called");
            }
        };
        assertThat(LiteralFormatter.format(text)).startsWith("<");
        assertThat(LiteralFormatter.format(number)).startsWith("<");
    }

    @Test
    @DisplayName("should show a self-referencing container as a cycle and keep repeated values")
    void shouldHandleCycles() {
        var list = new java.util.ArrayList<Object>();
        list.add(1);
        list.add(list);
        var array = new Object[2];
        array[0] = array;
        array[1] = 2;
        var shared = List.of(1);
        assertThat(LiteralFormatter.format(list)).isEqualTo("(1, <cycle>)");
        assertThat(LiteralFormatter.format(array)).isEqualTo("(<cycle>, 2)");
        assertThat(LiteralFormatter.format(List.of(shared, shared))).isEqualTo("((1), (1))");
    }
}
