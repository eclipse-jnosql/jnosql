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
import org.junit.jupiter.api.Nested;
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
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.SoftAssertions.assertSoftly;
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

    static Stream<Arguments> exactDivisions() {
        return Stream.of(Arguments.of(1, 0), Arguments.of(1L, 0L), Arguments.of(BigDecimal.ONE, BigDecimal.ZERO));
    }

    static Stream<Arguments> overflow() {
        return Stream.of(
                Arguments.of("ADD", Integer.MAX_VALUE, 1),
                Arguments.of("SUBTRACT", Long.MIN_VALUE, 1L),
                Arguments.of("MULTIPLY", Long.MAX_VALUE, 2L));
    }

    static Stream<Arguments> concat() {
        return Stream.of(
                Arguments.of("a", "b", "ab"),
                Arguments.of("", "b", "b"),
                Arguments.of("a", "", "a"),
                Arguments.of("", "", ""),
                Arguments.of("\u00e7\uD83D\uDE00", "\u00e3", "\u00e7\uD83D\uDE00\u00e3"));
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

    @Nested
    @DisplayName("When evaluating arithmetic")
    class WhenTheArithmeticIsEvaluated {

        @ParameterizedTest(name = "{0}({1}, {2}) = {3}")
        @MethodSource("org.eclipse.jnosql.communication.function.ScalarOperationTest#arithmetic")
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

        @ParameterizedTest(name = "{0} / {1}")
        @MethodSource("org.eclipse.jnosql.communication.function.ScalarOperationTest#exactDivisions")
        @DisplayName("Should reject an integer or decimal division by zero")
        void shouldRejectExactDivisionByZero(Object dividend, Object divisor) {
            // When / Then
            assertThatExceptionOfType(ArithmeticException.class).isThrownBy(() -> eval("DIVIDE", dividend, divisor));
        }

        @Test
        @DisplayName("Should follow IEEE 754 for a floating point division by zero")
        void shouldDivideFloatingPointByZero() {
            // When
            var infinity = eval("DIVIDE", 1.0d, 0);
            var notANumber = (Double) eval("DIVIDE", 0.0d, 0);

            // Then
            assertSoftly(softly -> {
                softly.assertThat(infinity).as("positive infinity").isEqualTo(Double.POSITIVE_INFINITY);
                softly.assertThat(notANumber).as("not a number").isNaN();
            });
        }

        @ParameterizedTest(name = "{0}({1}, {2}) overflows")
        @MethodSource("org.eclipse.jnosql.communication.function.ScalarOperationTest#overflow")
        @DisplayName("Should reject an overflow instead of wrapping around")
        void shouldRejectOverflow(String name, Object first, Object second) {
            assertThatExceptionOfType(ArithmeticException.class).isThrownBy(() -> eval(name, first, second));
        }

        @Test
        @DisplayName("Should reject the overflow of negating the minimum value")
        void shouldRejectNegateOverflow() {
            assertThatExceptionOfType(ArithmeticException.class).isThrownBy(() -> eval("NEGATE", Integer.MIN_VALUE));
        }

        @Test
        @DisplayName("Should propagate NaN and infinity in floating point and reject them for BigDecimal")
        void shouldHandleNaNAndInfinity() {
            assertSoftly(softly -> {
                softly.assertThat((Double) eval("ADD", Double.NaN, 1)).as("NaN propagates").isNaN();
                softly.assertThat(eval("MULTIPLY", Double.POSITIVE_INFINITY, 2)).as("infinity propagates")
                        .isEqualTo(Double.POSITIVE_INFINITY);
            });
            assertThatExceptionOfType(ArithmeticException.class).isThrownBy(() -> eval("ADD", Double.NaN, BigDecimal.ONE));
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
            assertThatIllegalArgumentException().isThrownBy(() -> eval(name, "1", 2));
            assertThatIllegalArgumentException().isThrownBy(() -> eval(name, 1, true));
        }
    }

    @Nested
    @DisplayName("When concatenating strings")
    class WhenTheConcatenationIsEvaluated {

        @ParameterizedTest
        @MethodSource("org.eclipse.jnosql.communication.function.ScalarOperationTest#concat")
        @DisplayName("Should concatenate strings")
        void shouldConcat(String first, String second, String expected) {
            assertThat(eval("CONCAT", first, second)).isEqualTo(expected);
        }

        @Test
        @DisplayName("Should propagate null and reject non string operands in a concatenation")
        void shouldRejectInvalidConcat() {
            assertThat(eval("CONCAT", null, "a")).isNull();
            assertThat(eval("CONCAT", "a", null)).isNull();
            assertThatIllegalArgumentException().isThrownBy(() -> eval("CONCAT", "a", 1));
        }
    }

    @Nested
    @DisplayName("When matching a pattern with an escape")
    class WhenTheLikeIsEvaluated {

        @ParameterizedTest(name = "{0} LIKE {1} ESCAPE {2} = {3}")
        @MethodSource("org.eclipse.jnosql.communication.function.ScalarOperationTest#like")
        @DisplayName("Should match with wildcards and an escape character")
        void shouldMatchLike(String text, String pattern, String escape, boolean expected) {
            assertThat(eval("LIKE", text, pattern, escape)).isEqualTo(expected);
        }

        @ParameterizedTest(name = "escape [{0}]")
        @ValueSource(strings = {"", "ab", "_", "%"})
        @DisplayName("Should reject an invalid escape character")
        void shouldRejectInvalidEscape(String escape) {
            assertThatIllegalArgumentException().isThrownBy(() -> eval("LIKE", "abc", "a%", escape));
            assertThatIllegalArgumentException().isThrownBy(() -> eval("LIKE", null, "a%", escape));
        }

        @ParameterizedTest(name = "pattern [{0}]")
        @ValueSource(strings = {"a!", "a!b"})
        @DisplayName("Should reject a dangling or meaningless escape in the pattern")
        void shouldRejectInvalidPattern(String pattern) {
            assertThatIllegalArgumentException().isThrownBy(() -> eval("LIKE", "abc", pattern, "!"));
        }

        @Test
        @DisplayName("Should return null, the unknown truth value, when the value or the pattern is null")
        void shouldReturnUnknownForNull() {
            assertThat(eval("LIKE", null, "a%", "!")).isNull();
            assertThat(eval("LIKE", "abc", null, "!")).isNull();
        }
    }

    @Nested
    @DisplayName("When composing functions")
    class WhenTheFunctionIsComposed {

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
            assertThatIllegalArgumentException().isThrownBy(() -> EvaluableFunction.of("ADD", literal(1)));
            assertThatIllegalArgumentException().isThrownBy(() -> EvaluableFunction.of("NEGATE", literal(1), literal(2)));
            assertThatIllegalArgumentException().isThrownBy(() -> EvaluableFunction.of("LIKE", literal("a"), literal("b")));
        }
    }
}
