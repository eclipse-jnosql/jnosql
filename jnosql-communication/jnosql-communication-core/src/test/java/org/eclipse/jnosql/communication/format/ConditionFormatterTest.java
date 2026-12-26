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

import org.eclipse.jnosql.communication.Condition;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("The readable form of conditions")
class ConditionFormatterTest {

    @ParameterizedTest(name = "{0}")
    @CsvSource({"EQUALS,=", "GREATER_THAN,>", "GREATER_EQUALS_THAN,>=", "LESSER_THAN,<", "LESSER_EQUALS_THAN,<=",
            "IN,IN", "LIKE,LIKE", "CONTAINS,CONTAINS", "STARTS_WITH,STARTS WITH", "ENDS_WITH,ENDS WITH"})
    @DisplayName("should show the comparison operator")
    void shouldShowOperator(Condition condition, String symbol) {
        assertThat(ConditionFormatter.predicate("a", condition, "b", false).text()).isEqualTo("a " + symbol + " b");
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({"EQUALS,<>", "IN,NOT IN", "LIKE,NOT LIKE", "GREATER_THAN,NOT (a > b)", "CONTAINS,NOT (a CONTAINS b)"})
    @DisplayName("should show a negated predicate without changing its meaning")
    void shouldShowNegatedOperator(Condition condition, String expected) {
        var text = ConditionFormatter.predicate("a", condition, "b", true).text();
        assertThat(text).isEqualTo(expected.startsWith("NOT (") ? expected : "a " + expected + " b");
    }

    @Test
    @DisplayName("should show null, between and escaped like predicates")
    void shouldShowSpecialPredicates() {
        assertThat(ConditionFormatter.isNull("a", false).text()).isEqualTo("a IS NULL");
        assertThat(ConditionFormatter.isNull("a", true).text()).isEqualTo("a IS NOT NULL");
        assertThat(ConditionFormatter.between("a", "1", "2", false).text()).isEqualTo("a BETWEEN 1 AND 2");
        assertThat(ConditionFormatter.between("a", "1", "2", true).text()).isEqualTo("a NOT BETWEEN 1 AND 2");
        assertThat(ConditionFormatter.likeWithEscape("a", "'x!%'", "'!'", false).text())
                .isEqualTo("a LIKE 'x!%' ESCAPE '!'");
        assertThat(ConditionFormatter.likeWithEscape("a", "'x'", "'!'", true).text())
                .isEqualTo("a NOT LIKE 'x' ESCAPE '!'");
    }

    @Test
    @DisplayName("should keep the grouping of nested logical conditions")
    void shouldKeepGrouping() {
        var a = ConditionFormatter.predicate("a", Condition.EQUALS, "1", false);
        var b = ConditionFormatter.predicate("b", Condition.EQUALS, "2", false);
        var c = ConditionFormatter.predicate("c", Condition.EQUALS, "3", false);
        var or = ConditionFormatter.logical(Condition.OR, List.of(a, b));
        var and = ConditionFormatter.logical(Condition.AND, List.of(b, c));
        assertThat(ConditionFormatter.logical(Condition.AND, List.of(or, c)).text())
                .isEqualTo("(a = 1 OR b = 2) AND c = 3");
        assertThat(ConditionFormatter.logical(Condition.OR, List.of(a, and)).text())
                .isEqualTo("a = 1 OR (b = 2 AND c = 3)");
        assertThat(ConditionFormatter.negation(and).text()).isEqualTo("NOT (b = 2 AND c = 3)");
        assertThat(ConditionFormatter.negation(a).text()).isEqualTo("NOT a = 1");
    }

    @Test
    @DisplayName("should not confuse between with a logical and")
    void shouldNotConfuseBetween() {
        var between = ConditionFormatter.between("a", "1", "2", false);
        var other = ConditionFormatter.predicate("b", Condition.EQUALS, "3", false);
        assertThat(ConditionFormatter.logical(Condition.AND, List.of(between, other)).text())
                .isEqualTo("(a BETWEEN 1 AND 2) AND b = 3");
    }

    @Test
    @DisplayName("should show unsupported conditions explicitly")
    void shouldShowUnsupported() {
        assertThat(ConditionFormatter.unsupported(Condition.AND).text()).isEqualTo("<unsupported condition: AND>");
        assertThat(ConditionFormatter.ignoreCase(ConditionFormatter.isNull("a", false)).text())
                .isEqualTo("IGNORE_CASE(a IS NULL)");
    }
}
