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

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("The scalar expression formatter")
class ScalarExpressionFormatterTest {

    private static Fragment atom(String text) {
        return Fragment.atom(text);
    }

    private static Fragment binary(String name, Fragment left, Fragment right) {
        return ScalarExpressionFormatter.format(name, List.of(left, right));
    }

    private static Fragment unary(String name, Fragment operand) {
        return ScalarExpressionFormatter.format(name, List.of(operand));
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({"ADD,a + b", "SUBTRACT,a - b", "MULTIPLY,a * b", "DIVIDE,a / b", "CONCAT,a || b", "add,a + b"})
    @DisplayName("should format a binary operation as an infix expression")
    void shouldFormatInfix(String name, String expected) {
        assertThat(binary(name, atom("a"), atom("b")).text()).isEqualTo(expected);
    }

    @Test
    @DisplayName("should format a function call with its arguments in order")
    void shouldFormatCall() {
        assertThat(ScalarExpressionFormatter.format("LEFT", List.of(atom(":name"), atom("3"))).text())
                .isEqualTo("LEFT(:name, 3)");
        assertThat(ScalarExpressionFormatter.format("UPPER", List.of(atom("name"))).precedence())
                .isEqualTo(Fragment.ATOM);
    }

    @Test
    @DisplayName("should keep the structure of non-associative operations")
    void shouldKeepNonAssociativeStructure() {
        var sum = binary("ADD", atom("discount"), atom("tax"));
        var product = binary("MULTIPLY", atom("a"), atom("b"));
        assertThat(binary("SUBTRACT", atom("price"), sum).text()).isEqualTo("price - (discount + tax)");
        assertThat(binary("SUBTRACT", binary("SUBTRACT", atom("a"), atom("b")), atom("c")).text())
                .isEqualTo("a - b - c");
        assertThat(binary("SUBTRACT", atom("a"), binary("SUBTRACT", atom("b"), atom("c"))).text())
                .isEqualTo("a - (b - c)");
        assertThat(binary("DIVIDE", atom("a"), product).text()).isEqualTo("a / (a * b)");
        assertThat(binary("ADD", atom("a"), binary("ADD", atom("b"), atom("c"))).text()).isEqualTo("a + (b + c)");
    }

    @Test
    @DisplayName("should add parentheses only where the precedence requires them")
    void shouldFollowPrecedence() {
        var sum = binary("ADD", atom("a"), atom("b"));
        var product = binary("MULTIPLY", atom("a"), atom("b"));
        assertThat(binary("MULTIPLY", sum, atom("c")).text()).isEqualTo("(a + b) * c");
        assertThat(binary("ADD", product, atom("c")).text()).isEqualTo("a * b + c");
        assertThat(binary("ADD", atom("c"), product).text()).isEqualTo("c + a * b");
        assertThat(binary("CONCAT", sum, atom("c")).text()).isEqualTo("a + b || c");
        assertThat(binary("ADD", binary("CONCAT", atom("a"), atom("b")), atom("c")).text())
                .isEqualTo("(a || b) + c");
    }

    @Test
    @DisplayName("should format unary operators")
    void shouldFormatUnary() {
        var sum = binary("ADD", atom("a"), atom("b"));
        assertThat(unary("NEGATE", atom("price")).text()).isEqualTo("-price");
        assertThat(unary("POSITIVE", atom("price")).text()).isEqualTo("+price");
        assertThat(unary("NEGATE", sum).text()).isEqualTo("-(a + b)");
        assertThat(unary("NEGATE", unary("NEGATE", atom("a"))).text()).isEqualTo("-(-a)");
        assertThat(unary("NEGATE", atom("-5")).text()).isEqualTo("-(-5)");
        assertThat(binary("MULTIPLY", atom("a"), unary("NEGATE", atom("b"))).text()).isEqualTo("a * -b");
    }

    @Test
    @DisplayName("should fall back to a call when the arity does not match the operator")
    void shouldFallBackOnArity() {
        assertThat(ScalarExpressionFormatter.format("ADD", List.of(atom("a"))).text()).isEqualTo("ADD(a)");
        assertThat(ScalarExpressionFormatter.format("NEGATE", List.of(atom("a"), atom("b"))).text())
                .isEqualTo("NEGATE(a, b)");
    }
}
