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
package org.eclipse.jnosql.communication.function;

import org.eclipse.jnosql.communication.Params;
import org.eclipse.jnosql.communication.TypeSupplier;
import org.eclipse.jnosql.communication.Value;
import org.eclipse.jnosql.communication.format.ReadableValue;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("The readable representation of functions")
class FunctionRepresentationTest {

    private static FunctionArgument literal(Object value) {
        return FunctionArgument.literal(value);
    }

    @Test
    @DisplayName("should show literals, parameters and nested evaluable functions")
    void shouldFormatEvaluable() {
        var left = EvaluableFunction.of("LEFT", FunctionArgument.named("name"), literal(3));
        var upper = EvaluableFunction.of("UPPER", FunctionArgument.function(left));
        assertThat(upper).hasToString("UPPER(LEFT(:name, 3))");
        assertThat(EvaluableFunction.of("LOWER", literal("O'Neil"))).hasToString("LOWER('O''Neil')");
        assertThat(EvaluableFunction.of("ABS", FunctionArgument.positional(1))).hasToString("ABS(?1)");
    }

    @Test
    @DisplayName("should show a native function with its attribute and nested functions")
    void shouldFormatNative() {
        var length = EvaluableFunction.of("LENGTH", FunctionArgument.named("prefix"));
        var left = NativeFunction.of("LEFT", FunctionArgument.attribute("name"), FunctionArgument.function(length));
        var upper = NativeFunction.of("UPPER", FunctionArgument.function(left));
        assertThat(left).hasToString("LEFT(name, LENGTH(:prefix))");
        assertThat(upper).hasToString("UPPER(LEFT(name, LENGTH(:prefix)))");
        assertThat(NativeFunction.of("ST_Distance", FunctionArgument.attribute("location"), literal(1)))
                .hasToString("ST_Distance(location, 1)");
    }

    @Test
    @DisplayName("should show scalar operations by their operators with the right precedence")
    void shouldFormatScalarOperations() {
        var sum = EvaluableFunction.of("ADD", FunctionArgument.named("discount"), FunctionArgument.named("tax"));
        var subtract = NativeFunction.of("SUBTRACT", FunctionArgument.attribute("price"),
                FunctionArgument.function(sum));
        var multiply = NativeFunction.of("MULTIPLY", FunctionArgument.attribute("price"),
                FunctionArgument.attribute("quantity"));
        var concat = NativeFunction.of("CONCAT", FunctionArgument.attribute("firstName"),
                FunctionArgument.attribute("lastName"));
        var negate = NativeFunction.of("NEGATE", FunctionArgument.attribute("price"));
        assertThat(subtract).hasToString("price - (:discount + :tax)");
        assertThat(multiply).hasToString("price * quantity");
        assertThat(concat).hasToString("firstName || lastName");
        assertThat(negate).hasToString("-price");
        assertThat(NativeFunction.of("MULTIPLY", FunctionArgument.function(subtract), literal(2)))
                .hasToString("(price - (:discount + :tax)) * 2");
    }

    @Test
    @DisplayName("should show an unbound parameter by name and never expose a bound value")
    void shouldNotExposeBoundParameter() {
        var params = Params.newParams();
        var name = params.add("name");
        var position = params.add("?1");
        var upper = EvaluableFunction.of("LEFT", new FunctionArgument.ValueArgument(name),
                new FunctionArgument.ValueArgument(position));
        assertThat(upper).hasToString("LEFT(:name, ?1)");

        params.bind("name", "secret");
        params.bind("?1", 3);
        assertThat(upper).hasToString("LEFT(:name, ?1)");
        assertThat(upper.toString()).doesNotContain("secret");
    }

    @Test
    @DisplayName("should not expose a materialized value")
    void shouldNotExposeMaterializedValue() {
        var function = NativeFunction.of("LEFT", FunctionArgument.attribute("name"),
                new FunctionArgument.ValueArgument(Value.of(42)));
        assertThat(function).hasToString("LEFT(name, <value>)");
    }

    @Test
    @DisplayName("should show a value that describes itself by its own structure")
    void shouldShowReadableValue() {
        var readable = new ReadableTestValue();
        var function = NativeFunction.of("LEFT", FunctionArgument.attribute("name"),
                new FunctionArgument.ValueArgument(readable));
        assertThat(function).hasToString("LEFT(name, LOCAL DATE)");
        assertThat(readable.reads).hasValue(0);
    }

    private static final class ReadableTestValue implements Value, ReadableValue {

        private final AtomicInteger reads = new AtomicInteger();

        @Override
        public String readable() {
            return "LOCAL DATE";
        }

        @Override
        public Object get() {
            reads.incrementAndGet();
            return null;
        }

        @Override
        public <T> T get(Class<T> type) {
            reads.incrementAndGet();
            return null;
        }

        @Override
        public <T> T get(TypeSupplier<T> supplier) {
            reads.incrementAndGet();
            return null;
        }

        @Override
        public boolean isInstanceOf(Class<?> type) {
            reads.incrementAndGet();
            return false;
        }

        @Override
        public boolean isNull() {
            reads.incrementAndGet();
            return false;
        }
    }

    @Test
    @DisplayName("should format without evaluating or reading any value")
    void shouldNotEvaluate() {
        var reads = new AtomicInteger();
        Value counting = new Value() {
            @Override
            public Object get() {
                reads.incrementAndGet();
                return "A";
            }

            @Override
            public <T> T get(Class<T> type) {
                reads.incrementAndGet();
                return null;
            }

            @Override
            public <T> T get(TypeSupplier<T> supplier) {
                reads.incrementAndGet();
                return null;
            }

            @Override
            public boolean isInstanceOf(Class<?> type) {
                reads.incrementAndGet();
                return false;
            }

            @Override
            public boolean isNull() {
                reads.incrementAndGet();
                return false;
            }

            @Override
            public String toString() {
                reads.incrementAndGet();
                return "touched";
            }
        };
        var nested = EvaluableFunction.of("LOWER", new FunctionArgument.ValueArgument(counting));
        var upper = EvaluableFunction.of("UPPER", FunctionArgument.function(nested));

        assertThat(upper).hasToString("UPPER(LOWER(<value>))");
        assertThat(reads).hasValue(0);
    }

    @Test
    @DisplayName("should keep the evaluation result unaffected by formatting")
    void shouldKeepResult() {
        var upper = EvaluableFunction.of("UPPER", literal("a"));
        assertThat(upper).hasToString("UPPER('a')");
        assertThat(upper.get()).isEqualTo("A");
        assertThat(upper).hasToString("UPPER('a')");
    }
}
