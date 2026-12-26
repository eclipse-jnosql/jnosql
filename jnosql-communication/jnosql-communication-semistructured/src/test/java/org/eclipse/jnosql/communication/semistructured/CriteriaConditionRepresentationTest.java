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
package org.eclipse.jnosql.communication.semistructured;

import org.eclipse.jnosql.communication.Condition;
import org.eclipse.jnosql.communication.TypeSupplier;
import org.eclipse.jnosql.communication.Value;
import org.eclipse.jnosql.communication.function.FunctionArgument;
import org.eclipse.jnosql.communication.function.NativeFunction;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("The readable representation of criteria conditions")
class CriteriaConditionRepresentationTest {

    private CriteriaCondition select(String where, String name, Object value) {
        var manager = Mockito.mock(DatabaseManager.class);
        var statement = new SelectQueryParser().prepare("FROM Product WHERE " + where, null, manager,
                CommunicationObserverParser.EMPTY);
        if (name != null) {
            statement.bind(name, value);
        }
        statement.result();
        var captor = ArgumentCaptor.forClass(SelectQuery.class);
        Mockito.verify(manager).select(captor.capture());
        return captor.getValue().condition().orElseThrow();
    }

    private CriteriaCondition eq(String name, Object value) {
        return CriteriaCondition.eq(name, value);
    }

    @Test
    @DisplayName("should show comparison, in, like and contains predicates")
    void shouldShowPredicates() {
        assertThat(eq("name", "Otavio")).hasToString("name = 'Otavio'");
        assertThat(CriteriaCondition.gt("price", 100)).hasToString("price > 100");
        assertThat(CriteriaCondition.gte("price", 100)).hasToString("price >= 100");
        assertThat(CriteriaCondition.lt("price", 100)).hasToString("price < 100");
        assertThat(CriteriaCondition.lte("price", 100)).hasToString("price <= 100");
        assertThat(CriteriaCondition.in("status", List.of("ACTIVE", "PENDING")))
                .hasToString("status IN ('ACTIVE', 'PENDING')");
        assertThat(CriteriaCondition.like("name", "Java%")).hasToString("name LIKE 'Java%'");
        assertThat(CriteriaCondition.between("price", List.of(100, 500))).hasToString("price BETWEEN 100 AND 500");
        assertThat(CriteriaCondition.contains(Element.of("name", "av"))).hasToString("name CONTAINS 'av'");
        assertThat(CriteriaCondition.startsWith(Element.of("name", "Ja"))).hasToString("name STARTS WITH 'Ja'");
        assertThat(CriteriaCondition.endsWith(Element.of("name", "va"))).hasToString("name ENDS WITH 'va'");
    }

    @Test
    @DisplayName("should show negations, nulls and attribute comparisons")
    void shouldShowNegationsAndReferences() {
        assertThat(eq("name", "a").negate()).hasToString("name <> 'a'");
        assertThat(CriteriaCondition.in("s", List.of(1)).negate()).hasToString("s NOT IN (1)");
        assertThat(CriteriaCondition.between("p", List.of(1, 2)).negate()).hasToString("p NOT BETWEEN 1 AND 2");
        assertThat(CriteriaCondition.like("n", "a%").negate()).hasToString("n NOT LIKE 'a%'");
        assertThat(CriteriaCondition.of(Element.of("deletedAt", Value.ofNull()), Condition.EQUALS))
                .hasToString("deletedAt IS NULL");
        assertThat(CriteriaCondition.of(new CriteriaOperand.Attribute("stock"),
                Condition.LESSER_THAN, new CriteriaOperand.Attribute("minimumStock")))
                .hasToString("stock < minimumStock");
    }

    @Test
    @DisplayName("should preserve boolean grouping and tell similar conditions apart")
    void shouldPreserveGrouping() {
        var a = eq("a", 1);
        var b = eq("b", 2);
        var c = eq("c", 3);
        var orFirst = CriteriaCondition.and(CriteriaCondition.or(a, b), c);
        var andFirst = CriteriaCondition.or(a, CriteriaCondition.and(b, c));
        assertThat(orFirst).hasToString("(a = 1 OR b = 2) AND c = 3");
        assertThat(andFirst).hasToString("a = 1 OR (b = 2 AND c = 3)");
        assertThat(CriteriaCondition.and(a, b, c)).hasToString("a = 1 AND b = 2 AND c = 3");
        assertThat(CriteriaCondition.not(CriteriaCondition.and(b, c))).hasToString("NOT (b = 2 AND c = 3)");
        assertThat(CriteriaCondition.not(CriteriaCondition.not(a))).hasToString("a = 1");
        assertThat(CriteriaCondition.and(CriteriaCondition.between("p", List.of(1, 2)), a))
                .hasToString("(p BETWEEN 1 AND 2) AND a = 1");
        assertThat(CriteriaCondition.ignoreCase(a)).hasToString("IGNORE_CASE(a = 1)");
    }

    @Test
    @DisplayName("should show conditions parsed from a query with parameters and expressions")
    void shouldShowParsedConditions() {
        assertThat(select("price * quantity > 100", null, null)).hasToString("price * quantity > 100");
        assertThat(select("UPPER(name) = 'JAVA'", null, null)).hasToString("UPPER(name) = 'JAVA'");
        assertThat(select("stock < minimumStock AND (a = 1 OR b = 2)", null, null))
                .hasToString("stock < minimumStock AND (a = 1 OR b = 2)");
        assertThat(select("NOT (a = 1 AND b = 2)", null, null)).hasToString("NOT (a = 1 AND b = 2)");
        assertThat(select("name LIKE :p ESCAPE '!'", "p", "x")).hasToString("LIKE(name, <value>, '!') = TRUE");
    }

    @Test
    @DisplayName("should show a native function predicate without executing it")
    void shouldShowNativeFunction() {
        var function = new CriteriaOperand.Function(NativeFunction.of("UPPER", FunctionArgument.attribute("name")));
        var condition = CriteriaCondition.of(function, Condition.EQUALS,
                new CriteriaOperand.Constant(Value.of("JAVA")));
        assertThat(condition).hasToString("UPPER(name) = 'JAVA'");
    }

    @Test
    @DisplayName("should not read opaque or lazy values nor change the condition")
    void shouldNotReadValues() {
        var reads = new AtomicInteger();
        Value lazy = new Value() {
            @Override
            public Object get() {
                reads.incrementAndGet();
                return "secret";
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
            public boolean isInstanceOf(Class<?> typeClass) {
                reads.incrementAndGet();
                return false;
            }

            @Override
            public boolean isNull() {
                reads.incrementAndGet();
                return false;
            }
        };
        var condition = CriteriaCondition.eq(Element.of("name", lazy));
        assertThat(condition).hasToString("name = <value>");
        assertThat(CriteriaCondition.and(condition, eq("a", 1))).hasToString("name = <value> AND a = 1");
        assertThat(reads).hasValue(0);
    }

    @Test
    @DisplayName("should not expose the value bound to a parameter and keep the condition read-only")
    void shouldKeepReadOnly() {
        var condition = CriteriaCondition.readOnly(CriteriaCondition.and(eq("a", 1), eq("b", 2)));
        assertThat(condition).hasToString("a = 1 AND b = 2");
        assertThatThrownBy(() -> condition.negate())
                .isInstanceOf(IllegalStateException.class);
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({"a,1", "b,2"})
    @DisplayName("should show each element by name and value")
    void shouldShowElements(String name, int value) {
        assertThat(eq(name, value)).hasToString(name + " = " + value);
    }
}
