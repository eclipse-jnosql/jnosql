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
package org.eclipse.jnosql.communication.query.data;

import org.eclipse.jnosql.communication.query.QueryValue;
import org.eclipse.jnosql.communication.query.StringQueryValue;
import org.eclipse.jnosql.communication.query.TemporalQueryValue;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("The readable representation of query expressions")
class QueryExpressionRepresentationTest {

    private final SelectParser parser = new SelectParser();

    private QueryValue<?> value(String expression) {
        var query = parser.apply("FROM Product WHERE stock = " + expression, "Product");
        return query.where().orElseThrow().condition().rightOperand();
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = ';', value = {
            "'Otavio';'Otavio'",
            "100;100",
            "-3;-3",
            "10.5;10.5",
            "TRUE;TRUE",
            "false;FALSE",
            "minimumStock;minimumStock",
            "address.city;address.city",
            ":name;:name",
            "?1;?1",
            "LOCAL DATE;LOCAL DATE",
            "LOCAL DATETIME;LOCAL DATETIME",
            "LOCAL TIME;LOCAL TIME"})
    @DisplayName("should show parsed primary expressions as written")
    void shouldShowPrimary(String expression, String expected) {
        assertThat(value(expression)).hasToString(expected);
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = ';', value = {
            "UPPER(name);UPPER(name)",
            "UPPER(LEFT(:name, 3));UPPER(LEFT(:name, 3))",
            "LEFT(name, LENGTH(:prefix) + 1);LEFT(name, LENGTH(:prefix) + 1)",
            "LOWER('O''Neil');LOWER('O''''Neil')",
            "ABS(-5);ABS(-5)"})
    @DisplayName("should show native, evaluable and nested functions with their arguments")
    void shouldShowFunctions(String expression, String expected) {
        assertThat(value(expression)).hasToString(expected);
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = ';', value = {
            "price * quantity;price * quantity",
            "price - (discount + tax);price - (discount + tax)",
            "price - discount - tax;price - discount - tax",
            "price - (discount - tax);price - (discount - tax)",
            "(price + tax) * quantity;(price + tax) * quantity",
            "price + tax * quantity;price + tax * quantity",
            "price / (a * b);price / (a * b)",
            "-price;-price",
            "-(price + tax);-(price + tax)",
            "price * -tax;price * -tax",
            "firstName || lastName;firstName || lastName",
            "firstName || ' ' || lastName;firstName || ' ' || lastName",
            "firstName || (' ' || lastName);firstName || (' ' || lastName)",
            "price + 1 || 'x';price + 1 || 'x'",
            "(a || b) + c;(a || b) + c"})
    @DisplayName("should preserve the precedence and associativity of arithmetic and concatenation")
    void shouldPreservePrecedence(String expression, String expected) {
        assertThat(value(expression)).hasToString(expected);
    }

    @Test
    @DisplayName("should show a function without a left-over array notation")
    void shouldNotUseArrayNotation() {
        assertThat(value("UPPER(name)").toString()).doesNotContain("[").doesNotContain("@");
    }

    @Test
    @DisplayName("should show a temporal expression inside a function without resolving it")
    void shouldShowNestedTemporal() {
        var function = new DefaultFunction("ADD", TemporalQueryValue.LOCAL_DATE, DefaultQueryValue.of(":days"));
        assertThat(function).hasToString("LOCAL DATE + :days");
        assertThat(new FunctionQueryValue(function)).hasToString("LOCAL DATE + :days");
    }

    @Test
    @DisplayName("should show a collection of values as a group")
    void shouldShowArray() {
        var array = new DataArrayQueryValue(List.of(StringQueryValue.of("a"), DefaultQueryValue.of("?1"),
                DefaultQueryValue.of(":b")));
        assertThat(array).hasToString("('a', ?1, :b)");
        assertThat(new DefaultFunction("UPPER", array)).hasToString("UPPER(('a', ?1, :b))");
    }

    @Test
    @DisplayName("should show named and positional parameters")
    void shouldShowParameters() {
        assertThat(DefaultQueryValue.of(":name")).hasToString(":name");
        assertThat(DefaultQueryValue.of("name")).hasToString(":name");
        assertThat(DefaultQueryValue.of("?1")).hasToString("?1");
    }

    @Test
    @DisplayName("should keep the structure and the value of the parsed expression unchanged")
    void shouldNotChangeTheStructure() {
        var function = (org.eclipse.jnosql.communication.query.Function) value("UPPER(LEFT(:name, 3))").get();
        var before = function.params().length;
        assertThat(function).hasToString("UPPER(LEFT(:name, 3))");
        assertThat(function.name()).isEqualTo("UPPER");
        assertThat(function.params()).hasSize(before);
        assertThat(function.isNative()).isFalse();
        assertThat(((org.eclipse.jnosql.communication.query.Function) value("UPPER(name)").get()).isNative())
                .isTrue();
    }
}
