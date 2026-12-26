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

import org.eclipse.jnosql.communication.Condition;
import org.eclipse.jnosql.communication.query.ConditionQueryValue;
import org.eclipse.jnosql.communication.query.NumberQueryValue;
import org.eclipse.jnosql.communication.query.QueryCondition;
import org.eclipse.jnosql.communication.query.QueryPath;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("The readable representation of query conditions")
class QueryConditionRepresentationTest {

    private final SelectParser parser = new SelectParser();

    private QueryCondition condition(String where) {
        return parser.apply("FROM Product WHERE " + where, "Product").where().orElseThrow().condition();
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = ';', value = {
            "name = :name;name = :name",
            "price >= 100;price >= 100",
            "price > ?1;price > ?1",
            "price <= 5;price <= 5",
            "price < 5;price < 5",
            "price <> 5;price <> 5",
            "stock < minimumStock;stock < minimumStock",
            "status = 'ACTIVE';status = 'ACTIVE'",
            "name = 'O''Neil';name = 'O''''Neil'",
            "active = TRUE;active = TRUE",
            "name = LOWER(other);name = LOWER(other)"})
    @DisplayName("should show comparisons, parameters and attribute references")
    void shouldShowComparisons(String where, String expected) {
        assertThat(condition(where)).hasToString(expected);
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = ';', value = {
            "status IN ('ACTIVE', 'PENDING');status IN ('ACTIVE', 'PENDING')",
            "status NOT IN ('ACTIVE', 1);status NOT IN ('ACTIVE', 1)",
            "id IN :ids;id IN (:ids)",
            "price BETWEEN 100 AND 500;price BETWEEN 100 AND 500",
            "price NOT BETWEEN :min AND :max;price NOT BETWEEN :min AND :max",
            "name LIKE 'Java%';name LIKE 'Java%'",
            "name NOT LIKE :pattern;name NOT LIKE :pattern",
            "name LIKE 'A!_%' ESCAPE '!';name LIKE 'A!_%' ESCAPE '!'",
            "name NOT LIKE :p ESCAPE '!';name NOT LIKE :p ESCAPE '!'",
            "deletedAt IS NULL;deletedAt IS NULL",
            "deletedAt IS NOT NULL;deletedAt IS NOT NULL"})
    @DisplayName("should show in, between, like, escape and null predicates")
    void shouldShowSpecialPredicates(String where, String expected) {
        assertThat(condition(where)).hasToString(expected);
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = ';', value = {
            "UPPER(name) = 'JAVA';UPPER(name) = 'JAVA'",
            "price * quantity > 100;price * quantity > 100",
            "price - (discount + tax) < 10;price - (discount + tax) < 10",
            "firstName || lastName = 'AB';firstName || lastName = 'AB'",
            "created < LOCAL DATE;created < LOCAL DATE",
            "UPPER(LEFT(:name, 3)) = 'JAV';UPPER(LEFT(:name, 3)) = 'JAV'"})
    @DisplayName("should show functions and scalar expressions inside predicates")
    void shouldShowExpressions(String where, String expected) {
        assertThat(condition(where)).hasToString(expected);
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = ';', value = {
            "active = TRUE AND (stock > 0 OR available = TRUE);active = TRUE AND (stock > 0 OR available = TRUE)",
            "(active = TRUE OR featured = TRUE) AND price < 100;(active = TRUE OR featured = TRUE) AND price < 100",
            "(a = 1 OR b = 2) AND c = 3;(a = 1 OR b = 2) AND c = 3",
            "a = 1 OR (b = 2 AND c = 3);a = 1 OR (b = 2 AND c = 3)",
            "a = 1 OR b = 2 AND c = 3;a = 1 OR (b = 2 AND c = 3)",
            "NOT (stock > 0 AND active = TRUE);NOT (stock > 0 AND active = TRUE)",
            "NOT (a = 1 OR b = 2);NOT (a = 1 OR b = 2)",
            "NOT (a IS NULL);a IS NOT NULL",
            "a = 1 AND b = 2 AND c = 3;a = 1 AND b = 2 AND c = 3",
            "price BETWEEN 1 AND 2 AND a = 3;(price BETWEEN 1 AND 2) AND a = 3",
            "a = 1 OR price BETWEEN 1 AND 2;a = 1 OR (price BETWEEN 1 AND 2)"})
    @DisplayName("should preserve boolean grouping and precedence")
    void shouldPreserveGrouping(String where, String expected) {
        assertThat(condition(where)).hasToString(expected);
    }

    @Test
    @DisplayName("should tell apart conditions that differ only in grouping")
    void shouldDistinguishGrouping() {
        assertThat(condition("(a = 1 OR b = 2) AND c = 3").toString())
                .isNotEqualTo(condition("a = 1 OR (b = 2 AND c = 3)").toString());
    }

    @Test
    @DisplayName("should show a negation over a predicate without a dedicated form")
    void shouldShowNegatedPredicate() {
        var negated = new LogicalQueryCondition(Condition.NOT, ConditionQueryValue.of(List.of(
                new DefaultQueryCondition("a", Condition.CONTAINS, NumberQueryValue.of(1)))));
        assertThat(negated).hasToString("NOT (a CONTAINS 1)");
    }

    @Test
    @DisplayName("should show unsupported conditions explicitly instead of omitting them")
    void shouldShowUnsupported() {
        var empty = new LogicalQueryCondition(Condition.AND, ConditionQueryValue.of(List.of()));
        var twoNegated = new LogicalQueryCondition(Condition.NOT, ConditionQueryValue.of(List.of(
                new DefaultQueryCondition("a", Condition.EQUALS, NumberQueryValue.of(1)),
                new DefaultQueryCondition("b", Condition.EQUALS, NumberQueryValue.of(1)))));
        assertThat(empty).hasToString("<unsupported condition: AND>");
        assertThat(twoNegated).hasToString("<unsupported condition: NOT>");
    }

    @Test
    @DisplayName("should keep the condition model unchanged")
    void shouldKeepModel() {
        var condition = condition("a = 1 OR (b = 2 AND c = 3)");
        var before = condition.rightOperand();
        var text = condition.toString();
        assertThat(condition.toString()).isEqualTo(text);
        assertThat(condition.rightOperand()).isSameAs(before);
        assertThat(new DefaultQueryCondition(QueryPath.of("a"), Condition.EQUALS, NumberQueryValue.of(1)).name())
                .isEqualTo("a");
    }
}
