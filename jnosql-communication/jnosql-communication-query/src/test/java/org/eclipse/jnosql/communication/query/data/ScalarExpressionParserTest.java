/*
 *  Copyright (c) 2024 Contributors to the Eclipse Foundation
 *  All rights reserved. This program and the accompanying materials
 *  are made available under the terms of the Eclipse Public License 2.0
 *  and Apache License v2.0 which accompanies this distribution.
 *  The Eclipse Public License is available at https://www.eclipse.org/legal/epl-2.0
 *  and the Apache License v2.0 is available at https://www.apache.org/licenses/LICENSE-2.0.
 *  You may elect to redistribute this code under either of these licenses.
 *  Contributors:
 *  Otavio Santana
 */
package org.eclipse.jnosql.communication.query.data;

import org.eclipse.jnosql.communication.Condition;
import org.eclipse.jnosql.communication.QueryException;
import org.eclipse.jnosql.communication.query.ConditionQueryValue;
import org.eclipse.jnosql.communication.query.Function;
import org.eclipse.jnosql.communication.query.QueryCondition;
import org.eclipse.jnosql.communication.query.QueryValue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("The scalar expressions of the query parser")
class ScalarExpressionParserTest {

    private SelectParser selectParser;

    private UpdateParser updateParser;

    @BeforeEach
    void setUp() {
        selectParser = new SelectParser();
        updateParser = new UpdateParser();
    }

    private QueryCondition where(String predicate) {
        return selectParser.apply("FROM Product WHERE " + predicate, "Product").where().orElseThrow().condition();
    }

    private static String show(QueryValue<?> value) {
        return switch (value.type()) {
            case FUNCTION -> {
                var function = (Function) value.get();
                yield function.name() + "(" + Stream.of(function.params())
                        .map(p -> show((QueryValue<?>) p)).collect(Collectors.joining(", ")) + ")";
            }
            case STRING -> "'" + value.get() + "'";
            case PARAMETER -> ":" + value.get();
            case PATH -> "@" + value.get();
            case CONDITION -> ((ConditionQueryValue) value).get().stream()
                    .map(c -> c.condition() + "[" + (c.condition() == Condition.AND || c.condition() == Condition.OR
                            ? "" : show(c.leftOperand()) + " ") + show(c.rightOperand()) + "]")
                    .collect(Collectors.joining(", "));
            default -> String.valueOf(value.get());
        };
    }

    @Nested
    @DisplayName("When parsing scalar expressions in a condition")
    class WhenTheScalarExpressionIsParsed {

        @ParameterizedTest(name = "{0}")
        @CsvSource(delimiter = ';', value = {
                "price + tax > 1;ADD(@price, @tax)",
                "price - tax > 1;SUBTRACT(@price, @tax)",
                "price * tax > 1;MULTIPLY(@price, @tax)",
                "price / tax > 1;DIVIDE(@price, @tax)",
                "-balance > 1;NEGATE(@balance)",
                "+balance > 1;POSITIVE(@balance)",
                "first || last > 'a';CONCAT(@first, @last)",
                "price + tax * 2 > 1;ADD(@price, MULTIPLY(@tax, 2))",
                "(price + tax) * 2 > 1;MULTIPLY(ADD(@price, @tax), 2)",
                "amount / 2 * 3 > 1;MULTIPLY(DIVIDE(@amount, 2), 3)",
                "amount * 2 / 3 > 1;DIVIDE(MULTIPLY(@amount, 2), 3)",
                "amount - discount + tax > 1;ADD(SUBTRACT(@amount, @discount), @tax)",
                "-balance * 2 > 1;MULTIPLY(NEGATE(@balance), 2)",
                "a || b || c > 'a';CONCAT(CONCAT(@a, @b), @c)",
                "a + b || c > 'a';CONCAT(ADD(@a, @b), @c)",
                "price - 1 > 1;SUBTRACT(@price, 1)",
                "price > ABS(income - expenses);@price",
                "ABS(income - expenses) > 100;ABS(SUBTRACT(@income, @expenses))",
                "UPPER(first || last) = :name;UPPER(CONCAT(@first, @last))",
                "LEFT(name, LENGTH(:prefix) + 1) = :prefix;LEFT(@name, ADD(LENGTH(:prefix), 1))",
                "price * (:quantity + 1) > 1000;MULTIPLY(@price, ADD(:quantity, 1))"})
        @DisplayName("Should keep the nesting, precedence and associativity of the grammar")
        void shouldBuildStructuredExpression(String predicate, String expected) {
            var condition = where(predicate);
            var left = show(condition.leftOperand());
            var right = show(condition.rightOperand());
            assertThat(left.equals(expected) || right.equals(expected)).as(left + " / " + right).isTrue();
        }

        @ParameterizedTest(name = "{0}")
        @CsvSource(delimiter = ';', value = {
                "stock < minimumStock;LESSER_THAN",
                "stock <= minimumStock;LESSER_EQUALS_THAN",
                "stock > minimumStock;GREATER_THAN",
                "stock >= minimumStock;GREATER_EQUALS_THAN",
                "stock = minimumStock;EQUALS"})
        @DisplayName("Should keep an attribute on the right distinct from a literal string")
        void shouldCompareAttributes(String predicate, Condition expected) {
            var condition = where(predicate);
            assertSoftly(softly -> {
                softly.assertThat(condition.condition()).as("condition.condition()").isEqualTo(expected);
                softly.assertThat(show(condition.rightOperand())).as("show(condition.rightOperand())").isEqualTo("@minimumStock");
                softly.assertThat(show(where("stock < 'minimumStock'").rightOperand())).as("show(where('stock < 'minimumStock'').rig").isEqualTo("'minimumStock'");
            });
        }

        @Test
        @DisplayName("Should keep expressions on both sides of a comparison")
        void shouldKeepBothSides() {
            var condition = where("price * quantity > :minimum * 1.20");
            assertSoftly(softly -> {
                softly.assertThat(show(condition.leftOperand())).as("show(condition.leftOperand())").isEqualTo("MULTIPLY(@price, @quantity)");
                softly.assertThat(show(condition.rightOperand())).as("show(condition.rightOperand())").isEqualTo("MULTIPLY(:minimum, 1.2)");
                softly.assertThat(condition.condition()).as("condition.condition()").isEqualTo(Condition.GREATER_THAN);
            });
        }

        @Test
        @DisplayName("Should keep the Boolean precedence with scalar expressions")
        void shouldKeepBooleanPrecedence() {
            var condition = where("a + 1 > 2 AND b * 2 < 3 OR c = 4");
            assertThat(condition.condition()).isEqualTo(Condition.OR);
            assertThat(show(condition.rightOperand())).startsWith("AND[").contains("ADD(@a, 1)");
        }

        @ParameterizedTest(name = "{0}")
        @ValueSource(strings = {"price + > 1", "price * * 2 > 1", "price > ", "(price + 1 > 2", "price || > 'a'",
                "code LIKE ESCAPE '!'"})
        @DisplayName("Should reject invalid expressions")
        void shouldRejectInvalidExpressions(String predicate) {
            assertThatThrownBy(() -> where(predicate)).isInstanceOf(RuntimeException.class);
        }
    }

    @Nested
    @DisplayName("When parsing LIKE with an escape")
    class WhenTheLikeEscapeIsParsed {

        @Test
        @DisplayName("Should parse a LIKE with an ESCAPE as a LIKE function")
        void shouldParseLikeEscape() {
            var condition = where("code LIKE 'ABC!_%' ESCAPE '!'");
            assertSoftly(softly -> {
                softly.assertThat(condition.condition()).as("condition.condition()").isEqualTo(Condition.EQUALS);
                softly.assertThat(show(condition.leftOperand())).as("show(condition.leftOperand())").isEqualTo("LIKE(@code, 'ABC!_%', '!')");
                softly.assertThat(show(condition.rightOperand())).as("show(condition.rightOperand())").isEqualTo("true");
            });
        }

        @Test
        @DisplayName("Should keep NOT LIKE ESCAPE as a negation of the predicate")
        void shouldParseNotLikeEscape() {
            var condition = where("code NOT LIKE 'ABC!_%' ESCAPE '!'");
            assertThat(condition.condition()).isEqualTo(Condition.NOT);
            assertThat(show(condition.rightOperand())).contains("LIKE(@code, 'ABC!_%', '!')");
        }

        @Test
        @DisplayName("Should parse a LIKE ESCAPE with a parameter pattern")
        void shouldParseLikeEscapeParameter() {
            var condition = where("name LIKE :pattern ESCAPE '!'");
            assertThat(show(condition.leftOperand())).isEqualTo("LIKE(@name, :pattern, '!')");
        }

        @Test
        @DisplayName("Should keep a LIKE without ESCAPE unchanged")
        void shouldKeepLike() {
            var condition = where("name LIKE 'a%'");
            assertSoftly(softly -> {
                softly.assertThat(condition.condition()).as("condition.condition()").isEqualTo(Condition.LIKE);
                softly.assertThat(show(condition.rightOperand())).as("show(condition.rightOperand())").isEqualTo("'a%'");
            });
        }

        @Test
        @DisplayName("Should accept a quote written as two quotes as the escape character")
        void shouldDecodeDoubledQuoteEscape() {
            var condition = where("code LIKE 'it''s' ESCAPE ''''");
            assertThat(show(condition.leftOperand())).isEqualTo("LIKE(@code, 'it's', ''')");
        }

        @Test
        @DisplayName("Should accept an escaped backslash as the escape character")
        void shouldDecodeBackslashEscape() {
            var condition = where("code LIKE '50\\%' ESCAPE '\\\\'");
            assertThat(show(condition.leftOperand())).isEqualTo("LIKE(@code, '50\\%', '\\')");
        }

        @ParameterizedTest(name = "{0}")
        @ValueSource(strings = {"code LIKE 'a' ESCAPE 'ab'", "code LIKE 'a' ESCAPE ''"})
        @DisplayName("Should reject an escape that is not one character")
        void shouldRejectInvalidEscape(String predicate) {
            assertThatThrownBy(() -> where(predicate)).isInstanceOf(QueryException.class);
        }
    }

    @Nested
    @DisplayName("When parsing calculated assignments")
    class WhenTheCalculatedUpdateIsParsed {

        @ParameterizedTest(name = "{0}")
        @CsvSource(delimiter = ';', value = {
                "UPDATE Product SET stock = stock - 1 WHERE id = :id;SUBTRACT(@stock, 1)",
                "UPDATE Product SET stock = :quantity + 10 WHERE id = :id;ADD(:quantity, 10)",
                "UPDATE Person SET name = UPPER(name);UPPER(@name)",
                "UPDATE Person SET fullName = firstName || ' ' || lastName;CONCAT(CONCAT(@firstName, ' '), @lastName)",
                "UPDATE Product SET stock = -stock;NEGATE(@stock)"})
        @DisplayName("Should parse calculated assignments")
        void shouldParseCalculatedAssignments(String query, String expected) {
            assertThat(show(updateParser.apply(query).set().getFirst().value())).isEqualTo(expected);
        }

        @Test
        @DisplayName("Should parse an attribute reference and keep ordinary assignments ordinary")
        void shouldParseReferenceAssignment() {
            var items = updateParser.apply("UPDATE Product SET stock = minimumStock, name = 'a', age = 10").set();
            assertSoftly(softly -> {
                softly.assertThat(show(items.get(0).value())).as("show(items.get(0).value())").isEqualTo("@minimumStock");
                softly.assertThat(show(items.get(1).value())).as("show(items.get(1).value())").isEqualTo("'a'");
                softly.assertThat(show(items.get(2).value())).as("show(items.get(2).value())").isEqualTo("10");
            });
        }

        @Test
        @DisplayName("Should keep several calculated assignments in order")
        void shouldKeepMultipleAssignments() {
            var items = updateParser.apply(
                    "UPDATE Product SET stock = stock - 1, updatedAt = LOCAL DATETIME WHERE id = :id").set();
            assertSoftly(softly -> {
                softly.assertThat(items).as("items").hasSize(2);
                softly.assertThat(show(items.get(0).value())).as("show(items.get(0).value())").isEqualTo("SUBTRACT(@stock, 1)");
                softly.assertThat(items.get(1).name()).as("items.get(1).name()").isEqualTo("updatedAt");
            });
        }

        @ParameterizedTest(name = "{0}")
        @ValueSource(strings = {"UPDATE Product SET stock = stock -", "UPDATE Product SET stock = * 2",
                "UPDATE Product SET stock = (stock + 1"})
        @DisplayName("Should reject invalid assignments")
        void shouldRejectInvalidAssignments(String query) {
            assertThatThrownBy(() -> updateParser.apply(query)).isInstanceOf(RuntimeException.class);
        }
    }
}
