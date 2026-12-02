/*
 *  Copyright (c) 2026 Contributors to the Eclipse Foundation
 *  All rights reserved. This program and the accompanying materials
 *  are made available under the terms of the Eclipse Public License 2.0
 *  and Apache License v2.0 which accompanies this distribution.
 *  The Eclipse Public License is available at https://www.eclipse.org/legal/epl-2.0
 *  and the Apache License v2.0 is available at https://www.apache.org/licenses/LICENSE-2.0.
 *  You may elect to redistribute this code under either of these licenses.
 *  Contributors:
 *  Otavio Santana
 */
package org.eclipse.jnosql.communication.function;

import org.eclipse.jnosql.communication.ReferenceToken;
import org.eclipse.jnosql.communication.Value;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.eclipse.jnosql.communication.function.FunctionArgument.literal;

@DisplayName("The internal scalar operations")
class ScalarOperationTest {

    private static Object eval(String name, Object... values) {
        var arguments = new FunctionArgument[values.length];
        for (int index = 0; index < values.length; index++) {
            arguments[index] = literal(values[index]);
        }
        return EvaluableFunction.of(name, arguments).get();
    }

    static Stream<Arguments> arithmetic() {
        return Stream.of(
                Arguments.of("ADD", (byte) 1, (byte) 2, 3),
                Arguments.of("ADD", (short) 1, 2, 3),
                Arguments.of("ADD", 1, 2L, 3L),
                Arguments.of("ADD", 1L, 1.5f, 2.5f),
                Arguments.of("ADD", 1, 1.5d, 2.5d),
                Arguments.of("ADD", BigInteger.ONE, 2, BigInteger.valueOf(3)),
                Arguments.of("ADD", BigInteger.ONE, 1.5d, 2.5d),
                Arguments.of("ADD", new BigDecimal("0.1"), new BigDecimal("0.2"), new BigDecimal("0.3")),
                Arguments.of("ADD", new BigDecimal("0.1"), 2, new BigDecimal("2.1")),
                Arguments.of("SUBTRACT", 5, 7, -2),
                Arguments.of("SUBTRACT", 5L, 7, -2L),
                Arguments.of("MULTIPLY", 6, 7, 42),
                Arguments.of("MULTIPLY", 2.5d, 2, 5.0d),
                Arguments.of("MULTIPLY", new BigDecimal("1.5"), new BigDecimal("2"), new BigDecimal("3.0")),
                Arguments.of("DIVIDE", 7, 2, 3),
                Arguments.of("DIVIDE", -7, 2, -3),
                Arguments.of("DIVIDE", 7L, 2, 3L),
                Arguments.of("DIVIDE", 7.0d, 2, 3.5d),
                Arguments.of("DIVIDE", 1, 4f, 0.25f),
                Arguments.of("DIVIDE", BigInteger.TEN, BigInteger.valueOf(3), BigInteger.valueOf(3)),
                Arguments.of("DIVIDE", new BigDecimal("1"), new BigDecimal("4"), new BigDecimal("0.25")),
                Arguments.of("NEGATE", (byte) 3, null, -3),
                Arguments.of("NEGATE", 3L, null, -3L),
                Arguments.of("NEGATE", 1.5d, null, -1.5d),
                Arguments.of("NEGATE", new BigDecimal("1.5"), null, new BigDecimal("-1.5")),
                Arguments.of("POSITIVE", (short) 3, null, 3),
                Arguments.of("POSITIVE", 3.5f, null, 3.5f));
    }

    @ParameterizedTest(name = "{0}({1}, {2}) = {3}")
    @MethodSource("arithmetic")
    @DisplayName("Should evaluate with Java numeric promotion without converting everything to double")
    void shouldEvaluateArithmetic(String name, Object first, Object second, Object expected) {
        var result = second == null ? eval(name, first) : eval(name, first, second);
        assertThat(result).isEqualTo(expected).isExactlyInstanceOf(expected.getClass());
    }

    @Test
    @DisplayName("Should keep exact decimal precision")
    void shouldKeepDecimalPrecision() {
        assertThat((BigDecimal) eval("DIVIDE", BigDecimal.ONE, new BigDecimal("3")))
                .isEqualByComparingTo(new BigDecimal("0.3333333333333333333333333333333333"));
    }

    @ParameterizedTest(name = "{0} by zero")
    @ValueSource(strings = {"DIVIDE"})
    @DisplayName("Should reject an integer or decimal division by zero and follow IEEE for floating point")
    void shouldHandleDivisionByZero(String name) {
        assertThatThrownBy(() -> eval(name, 1, 0)).isInstanceOf(ArithmeticException.class);
        assertThatThrownBy(() -> eval(name, 1L, 0L)).isInstanceOf(ArithmeticException.class);
        assertThatThrownBy(() -> eval(name, BigDecimal.ONE, BigDecimal.ZERO)).isInstanceOf(ArithmeticException.class);
        assertThat(eval(name, 1.0d, 0)).isEqualTo(Double.POSITIVE_INFINITY);
        assertThat((Double) eval(name, 0.0d, 0)).isNaN();
    }

    static Stream<Arguments> overflow() {
        return Stream.of(
                Arguments.of("ADD", Integer.MAX_VALUE, 1),
                Arguments.of("SUBTRACT", Long.MIN_VALUE, 1L),
                Arguments.of("MULTIPLY", Long.MAX_VALUE, 2L));
    }

    @ParameterizedTest(name = "{0}({1}, {2}) overflows")
    @MethodSource("overflow")
    @DisplayName("Should reject an overflow instead of wrapping around")
    void shouldRejectOverflow(String name, Object first, Object second) {
        assertThatThrownBy(() -> eval(name, first, second)).isInstanceOf(ArithmeticException.class);
    }

    @Test
    @DisplayName("Should reject the overflow of negating the minimum value")
    void shouldRejectNegateOverflow() {
        assertThatThrownBy(() -> eval("NEGATE", Integer.MIN_VALUE)).isInstanceOf(ArithmeticException.class);
    }

    @Test
    @DisplayName("Should propagate NaN and infinity in floating point and reject them for BigDecimal")
    void shouldHandleNaNAndInfinity() {
        assertThat((Double) eval("ADD", Double.NaN, 1)).isNaN();
        assertThat(eval("MULTIPLY", Double.POSITIVE_INFINITY, 2)).isEqualTo(Double.POSITIVE_INFINITY);
        assertThatThrownBy(() -> eval("ADD", Double.NaN, BigDecimal.ONE)).isInstanceOf(ArithmeticException.class);
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"ADD", "SUBTRACT", "MULTIPLY", "DIVIDE"})
    @DisplayName("Should return null when any operand is null")
    void shouldPropagateNull(String name) {
        assertThat(eval(name, null, 1)).isNull();
        assertThat(eval(name, 1, null)).isNull();
        assertThat(eval("NEGATE", new Object[]{null})).isNull();
        assertThat(eval("POSITIVE", new Object[]{null})).isNull();
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"ADD", "SUBTRACT", "MULTIPLY", "DIVIDE"})
    @DisplayName("Should not convert strings or other objects to numbers")
    void shouldRejectInvalidArguments(String name) {
        assertThatThrownBy(() -> eval(name, "1", 2)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> eval(name, 1, true)).isInstanceOf(IllegalArgumentException.class);
    }

    static Stream<Arguments> concat() {
        return Stream.of(
                Arguments.of("a", "b", "ab"),
                Arguments.of("", "b", "b"),
                Arguments.of("a", "", "a"),
                Arguments.of("", "", ""),
                Arguments.of("\u00e7\uD83D\uDE00", "\u00e3", "\u00e7\uD83D\uDE00\u00e3"));
    }

    @ParameterizedTest
    @MethodSource("concat")
    @DisplayName("Should concatenate strings")
    void shouldConcat(String first, String second, String expected) {
        assertThat(eval("CONCAT", first, second)).isEqualTo(expected);
    }

    @Test
    @DisplayName("Should propagate null and reject non string operands in a concatenation")
    void shouldRejectInvalidConcat() {
        assertThat(eval("CONCAT", null, "a")).isNull();
        assertThat(eval("CONCAT", "a", null)).isNull();
        assertThatThrownBy(() -> eval("CONCAT", "a", 1)).isInstanceOf(IllegalArgumentException.class);
    }

    static Stream<Arguments> like() {
        return Stream.of(
                Arguments.of("ABC_1", "ABC!_%", "!", true),
                Arguments.of("ABCX1", "ABC!_%", "!", false),
                Arguments.of("50%", "%50!%", "!", true),
                Arguments.of("500", "%50!%", "!", false),
                Arguments.of("a_c", "a!_c", "!", true),
                Arguments.of("abc", "a!_c", "!", false),
                Arguments.of("a!c", "a!!c", "!", true),
                Arguments.of("abc", "a_c", "!", true),
                Arguments.of("abc", "a%", "!", true),
                Arguments.of("", "", "!", true),
                Arguments.of("a", "", "!", false),
                Arguments.of("\uD83D\uDE00b", "_b", "!", true),
                Arguments.of("a.c", "a.c", "!", true),
                Arguments.of("abc", "a.c", "!", false),
                Arguments.of("a%c", "a\u00e7%c", "\u00e7", true));
    }

    @ParameterizedTest(name = "{0} LIKE {1} ESCAPE {2} = {3}")
    @MethodSource("like")
    @DisplayName("Should match with wildcards and an escape character")
    void shouldMatchLike(String text, String pattern, String escape, boolean expected) {
        assertThat(eval("LIKE", text, pattern, escape)).isEqualTo(expected);
    }

    @ParameterizedTest(name = "escape [{0}]")
    @ValueSource(strings = {"", "ab", "_", "%"})
    @DisplayName("Should reject an invalid escape character")
    void shouldRejectInvalidEscape(String escape) {
        assertThatThrownBy(() -> eval("LIKE", "abc", "a%", escape)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> eval("LIKE", null, "a%", escape)).isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest(name = "pattern [{0}]")
    @ValueSource(strings = {"a!", "a!b"})
    @DisplayName("Should reject a dangling or meaningless escape in the pattern")
    void shouldRejectInvalidPattern(String pattern) {
        assertThatThrownBy(() -> eval("LIKE", "abc", pattern, "!")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("Should return null, the unknown truth value, when the value or the pattern is null")
    void shouldReturnUnknownForNull() {
        assertThat(eval("LIKE", null, "a%", "!")).isNull();
        assertThat(eval("LIKE", "abc", null, "!")).isNull();
    }

    @Test
    @DisplayName("Should keep the six standard functions and not expose the operations as public syntax")
    void shouldKeepStandardFunctions() {
        assertThat(StandardFunction.values()).hasSize(6);
        assertThat(eval("ABS", -2)).isEqualTo(2);
    }

    @Test
    @DisplayName("Should compose recursively with standard functions")
    void shouldCompose() {
        var sum = FunctionArgument.function(EvaluableFunction.of("ADD", literal(1), literal(2)));
        assertThat(EvaluableFunction.of("LEFT", literal("abcdef"), sum).get()).isEqualTo("abc");
        var concat = FunctionArgument.function(EvaluableFunction.of("CONCAT", literal("a"), literal("b")));
        assertThat(EvaluableFunction.of("UPPER", concat).get()).isEqualTo("AB");
    }

    @Test
    @DisplayName("Should evaluate lazily and memoize the result")
    void shouldBeLazyAndMemoized() {
        var counter = new AtomicInteger();
        Value lazy = new CountingValue(counter, 2);
        var function = EvaluableFunction.of("ADD", new FunctionArgument.ValueArgument(lazy), literal(1));

        assertThat(counter).hasValue(0);
        assertThat(function.get()).isEqualTo(3);
        assertThat(function.get()).isEqualTo(3);
        assertThat(function.get(Integer.class)).isEqualTo(3);
        assertThat(counter).hasValue(1);
    }

    @Test
    @DisplayName("Should classify a function with an attribute as native and never evaluate a reference")
    void shouldClassify() {
        var attribute = new FunctionArgument.AttributePath("price");
        var nativeFunction = NativeFunction.of("MULTIPLY", attribute, literal(2));
        assertThat(nativeFunction.name()).isEqualTo("MULTIPLY");
        assertThat(nativeFunction.arguments()).hasSize(2);

        var reference = new FunctionArgument.ValueArgument(Value.of(new ReferenceToken("price")));
        assertThatThrownBy(() -> EvaluableFunction.of("ADD", reference, literal(1)).get())
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("Should validate the argument count and types")
    void shouldValidateArguments() {
        assertThatThrownBy(() -> EvaluableFunction.of("ADD", literal(1))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> EvaluableFunction.of("NEGATE", literal(1), literal(2)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> EvaluableFunction.of("LIKE", literal("a"), literal("b")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private record CountingValue(AtomicInteger counter, Object content) implements Value {
        @Override
        public Object get() {
            counter.incrementAndGet();
            return content;
        }

        @Override
        public <T> T get(Class<T> type) {
            return type.cast(get());
        }

        @Override
        public <T> T get(org.eclipse.jnosql.communication.TypeSupplier<T> typeSupplier) {
            throw new UnsupportedOperationException();
        }

        @Override
        public boolean isInstanceOf(Class<?> type) {
            return type.isInstance(content);
        }

        @Override
        public boolean isNull() {
            return content == null;
        }
    }
}
