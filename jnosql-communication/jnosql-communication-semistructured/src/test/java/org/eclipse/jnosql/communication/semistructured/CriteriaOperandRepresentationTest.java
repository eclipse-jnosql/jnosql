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

import org.eclipse.jnosql.communication.Params;
import org.eclipse.jnosql.communication.ReferenceToken;
import org.eclipse.jnosql.communication.TypeSupplier;
import org.eclipse.jnosql.communication.Value;
import org.eclipse.jnosql.communication.function.FunctionArgument;
import org.eclipse.jnosql.communication.function.NativeFunction;
import org.eclipse.jnosql.communication.query.TemporalQueryValue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("The readable representation of criteria operands")
class CriteriaOperandRepresentationTest {

    private DatabaseManager manager;

    @BeforeEach
    void setUp() {
        manager = Mockito.mock(DatabaseManager.class);
    }

    private CriteriaCondition select(String query, String name, Object value) {
        var statement = new SelectQueryParser().prepare(query, null, manager, CommunicationObserverParser.EMPTY);
        if (name != null) {
            statement.bind(name, value);
        }
        statement.result();
        var captor = ArgumentCaptor.forClass(SelectQuery.class);
        Mockito.verify(manager).select(captor.capture());
        return captor.getValue().condition().orElseThrow();
    }

    @Test
    @DisplayName("should show an attribute by its name and a constant by its literal form")
    void shouldShowAttributeAndLiterals() {
        assertThat(new CriteriaOperand.Attribute("minimumStock")).hasToString("minimumStock");
        assertThat(new CriteriaOperand.Constant(Value.of("Otavio"))).hasToString("'Otavio'");
        assertThat(new CriteriaOperand.Constant(Value.of("O'Neil"))).hasToString("'O''Neil'");
        assertThat(new CriteriaOperand.Constant(Value.of(100))).hasToString("100");
        assertThat(new CriteriaOperand.Constant(Value.of(true))).hasToString("TRUE");
        assertThat(new CriteriaOperand.Constant(Value.ofNull())).hasToString("NULL");
        assertThat(new CriteriaOperand.Constant(Value.of(ReferenceToken.of("minimumStock"))))
                .hasToString("minimumStock");
    }

    @Test
    @DisplayName("should show a collection of constants as a group")
    void shouldShowCollections() {
        var params = Params.newParams();
        var list = List.of(Value.of(1), params.add("?1"), "text");
        assertThat(new CriteriaOperand.Constant(Value.of(list))).hasToString("(1, ?1, 'text')");
    }

    @Test
    @DisplayName("should show a parameter by name and never expose its bound value")
    void shouldNotExposeBoundParameter() {
        var params = Params.newParams();
        var constant = new CriteriaOperand.Constant(params.add("name"));
        var positional = new CriteriaOperand.Constant(params.add("?1"));
        assertThat(constant).hasToString(":name");
        assertThat(positional).hasToString("?1");

        params.bind("name", "secret");
        params.bind("?1", "secret");
        assertThat(constant).hasToString(":name");
        assertThat(positional).hasToString("?1");
    }

    @Test
    @DisplayName("should show a temporal expression without reading the clock")
    void shouldNotResolveTemporal() {
        var reads = new AtomicInteger();
        var clock = new Clock() {
            @Override
            public ZoneId getZone() {
                reads.incrementAndGet();
                return ZoneId.of("UTC");
            }

            @Override
            public Clock withZone(ZoneId zone) {
                return this;
            }

            @Override
            public Instant instant() {
                reads.incrementAndGet();
                return Instant.now();
            }
        };
        var reference = TemporalReference.live(clock);
        var date = new TemporalValue(TemporalQueryValue.LOCAL_DATE, reference);
        var dateTime = new TemporalValue(TemporalQueryValue.LOCAL_DATETIME, reference);

        assertThat(new CriteriaOperand.Constant(date)).hasToString("LOCAL DATE");
        assertThat(new CriteriaOperand.Constant(dateTime)).hasToString("LOCAL DATETIME");
        assertThat(reads).hasValue(0);
    }

    @Test
    @DisplayName("should not read a value of an unknown implementation")
    void shouldNotReadUnknownValue() {
        var reads = new AtomicInteger();
        Value unknown = new Value() {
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
        };
        assertThat(new CriteriaOperand.Constant(unknown)).hasToString("<value>");
        assertThat(reads).hasValue(0);
    }

    @Test
    @DisplayName("should show a native function operand")
    void shouldShowNativeFunction() {
        var function = NativeFunction.of("UPPER", FunctionArgument.attribute("name"));
        assertThat(new CriteriaOperand.Function(function)).hasToString("UPPER(name)");
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = ';', value = {
            "UPPER(name) = :value;UPPER(name)",
            "price * quantity > :value;price * quantity",
            "price - (discount + tax) > :value;price - (discount + tax)",
            "firstName || lastName = :value;firstName || lastName",
            "LEFT(name, LENGTH(:value)) = 'x';LEFT(name, LENGTH(:value))"})
    @DisplayName("should show the operands of a parsed query without exposing the bound parameter")
    void shouldShowParsedOperands(String predicate, String left) {
        var condition = select("FROM Person WHERE " + predicate, "value", "secret");
        assertThat(condition.leftOperand()).hasToString(left);
        assertThat(condition.leftOperand().toString()).doesNotContain("secret");
    }

    @Test
    @DisplayName("should show an evaluable function on the right by its structure")
    void shouldShowEvaluableFunction() {
        var condition = select("FROM Person WHERE name = UPPER(:value)", "value", "secret");
        assertThat(condition.rightOperand()).hasToString("UPPER(:value)");
        assertThat(condition.rightOperand().toString()).doesNotContain("secret");
        assertThat(condition.leftOperand()).hasToString("name");
    }
}
