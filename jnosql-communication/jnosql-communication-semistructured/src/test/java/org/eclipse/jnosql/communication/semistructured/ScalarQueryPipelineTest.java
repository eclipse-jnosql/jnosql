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
package org.eclipse.jnosql.communication.semistructured;

import org.eclipse.jnosql.communication.Condition;
import org.eclipse.jnosql.communication.ReferenceToken;
import org.eclipse.jnosql.communication.function.FunctionArgument;
import org.eclipse.jnosql.communication.function.NativeFunction;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

import java.util.Map;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("The scalar expressions from the query to the communication boundary")
class ScalarQueryPipelineTest {

    private static final Map<String, String> FIELDS = Map.of("minimumStock", "minimum_stock",
            "stock", "stock_qty", "price", "unit_price", "quantity", "qty");

    private final CommunicationObserverParser observer = new CommunicationObserverParser() {
        @Override
        public String fireSelectField(String entity, String field) {
            return FIELDS.getOrDefault(field, field);
        }

        @Override
        public String fireConditionField(String entity, String field) {
            return FIELDS.getOrDefault(field, field);
        }
    };

    private DatabaseManager manager;

    @BeforeEach
    void setUp() {
        manager = Mockito.mock(DatabaseManager.class);
        Mockito.when(manager.select(Mockito.any(SelectQuery.class))).thenReturn(Stream.empty());
    }

    private CriteriaCondition select(String query, Object... bindings) {
        var statement = new SelectQueryParser().prepare(query, null, manager, observer);
        for (int index = 0; index < bindings.length; index += 2) {
            statement.bind((String) bindings[index], bindings[index + 1]);
        }
        statement.result();
        var captor = ArgumentCaptor.forClass(SelectQuery.class);
        Mockito.verify(manager, Mockito.atLeastOnce()).select(captor.capture());
        return captor.getAllValues().getLast().condition().orElseThrow();
    }

    private UpdateQuery update(String query, Object... bindings) {
        var statement = new UpdateQueryParser().prepare(query, manager, observer);
        for (int index = 0; index < bindings.length; index += 2) {
            statement.bind((String) bindings[index], bindings[index + 1]);
        }
        statement.result();
        var captor = ArgumentCaptor.forClass(UpdateQuery.class);
        Mockito.verify(manager, Mockito.atLeastOnce()).update(captor.capture());
        return captor.getAllValues().getLast();
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = ';', value = {
            "FROM Product WHERE stock < minimumStock;LESSER_THAN",
            "FROM Product WHERE stock <= minimumStock;LESSER_EQUALS_THAN",
            "FROM Product WHERE stock > minimumStock;GREATER_THAN",
            "FROM Product WHERE stock >= minimumStock;GREATER_EQUALS_THAN",
            "FROM Product WHERE stock = minimumStock;EQUALS"})
    @DisplayName("Should represent an attribute on the right as a mapped reference token")
    void shouldCompareAttributes(String query, Condition expected) {
        var condition = select(query);
        assertThat(condition.condition()).isEqualTo(expected);
        assertThat(condition.element().name()).isEqualTo("stock_qty");
        assertThat(condition.element().value().get()).isEqualTo(new ReferenceToken("minimum_stock"));
    }

    @Test
    @DisplayName("Should keep a string literal as a literal and never map it")
    void shouldNotMapLiterals() {
        var condition = select("FROM Product WHERE stock < 'minimumStock'");
        assertThat(condition.element().value().get()).isEqualTo("minimumStock");
    }

    @Test
    @DisplayName("Should deliver a native MULTIPLY with mapped attribute arguments")
    void shouldDeliverNativeArithmetic() {
        var condition = select("FROM Product WHERE price * quantity > 1000");
        var function = ((CriteriaOperand.Function) condition.leftOperand()).function();
        assertThat(condition.condition()).isEqualTo(Condition.GREATER_THAN);
        assertThat(function.name()).isEqualTo("MULTIPLY");
        assertThat(function.arguments()).containsExactly(new FunctionArgument.AttributePath("unit_price"),
                new FunctionArgument.AttributePath("qty"));
        assertThat(((CriteriaOperand.Constant) condition.rightOperand()).value().get()).isEqualTo(1000);
    }

    @Test
    @DisplayName("Should evaluate an independent arithmetic expression to an ordinary value")
    void shouldEvaluateIndependentArithmetic() {
        var condition = select("FROM Product WHERE price > :amount * 2", "amount", 21);
        assertThat(condition.isNative()).isFalse();
        assertThat(condition.element().name()).isEqualTo("unit_price");
        assertThat(condition.element().value().get()).isEqualTo(42);
    }

    @Test
    @DisplayName("Should mirror an independent expression on the left of a stored attribute")
    void shouldSupportOperandSymmetry() {
        var condition = select("FROM Product WHERE :price * 2 < stock", "price", 5);
        assertThat(condition.condition()).isEqualTo(Condition.GREATER_THAN);
        assertThat(condition.element().name()).isEqualTo("stock_qty");
        assertThat(condition.element().value().get()).isEqualTo(10);
    }

    @Test
    @DisplayName("Should evaluate the independent part and keep the native part of a mixed expression")
    void shouldSplitMixedExpression() {
        var condition = select("FROM Product WHERE price * (:quantity + 1) > 1000", "quantity", 4);
        var function = ((CriteriaOperand.Function) condition.leftOperand()).function();
        assertThat(function.name()).isEqualTo("MULTIPLY");
        assertThat(function.arguments().get(0)).isEqualTo(new FunctionArgument.AttributePath("unit_price"));
        var argument = (FunctionArgument.ValueArgument) function.arguments().get(1);
        assertThat(argument.value().get()).isEqualTo(5);
    }

    @Test
    @DisplayName("Should compare a native expression with a stored attribute")
    void shouldCompareNativeWithAttribute() {
        var condition = select("FROM Product WHERE price - quantity = stock");
        assertThat(((CriteriaOperand.Function) condition.leftOperand()).function().name()).isEqualTo("SUBTRACT");
        assertThat(condition.rightOperand()).isEqualTo(new CriteriaOperand.Attribute("stock_qty"));
    }

    @Test
    @DisplayName("Should evaluate every execution of a prepared query with the current bindings")
    void shouldUseCurrentBindings() {
        var statement = new SelectQueryParser().prepare("FROM Product WHERE price > :quantity * :unit",
                null, manager, observer);
        statement.bind("quantity", 2).bind("unit", 3).result();
        statement.bind("quantity", 10).bind("unit", 4).result();
        var captor = ArgumentCaptor.forClass(SelectQuery.class);
        Mockito.verify(manager, Mockito.times(2)).select(captor.capture());
        assertThat(captor.getAllValues().get(0).condition().orElseThrow().element().value().get()).isEqualTo(6);
        assertThat(captor.getAllValues().get(1).condition().orElseThrow().element().value().get()).isEqualTo(40);
    }

    @Test
    @DisplayName("Should represent LIKE ESCAPE as a boolean function predicate")
    void shouldRepresentLikeEscape() {
        var condition = select("FROM Product WHERE price LIKE :pattern ESCAPE '!'", "pattern", "A!_%");
        var function = ((CriteriaOperand.Function) condition.leftOperand()).function();
        assertThat(condition.condition()).isEqualTo(Condition.EQUALS);
        assertThat(function.name()).isEqualTo("LIKE");
        assertThat(function.arguments()).hasSize(3);
        assertThat(((CriteriaOperand.Constant) condition.rightOperand()).value().get()).isEqualTo(true);
    }

    @Test
    @DisplayName("Should keep the negation of LIKE ESCAPE instead of comparing with false")
    void shouldNegateLikeEscape() {
        var condition = select("FROM Product WHERE price NOT LIKE 'A!_%' ESCAPE '!'");
        assertThat(condition.condition()).isEqualTo(Condition.NOT);
    }

    @Test
    @DisplayName("Should keep a calculated assignment as a structured native function")
    void shouldKeepNativeAssignment() {
        var query = update("UPDATE Product SET stock = stock - 1 WHERE id = :id", "id", 7);
        var element = query.sets().getFirst();
        var function = (NativeFunction) element.value().get();
        assertThat(element.name()).isEqualTo("stock_qty");
        assertThat(function.name()).isEqualTo("SUBTRACT");
        assertThat(function.arguments().get(0)).isEqualTo(new FunctionArgument.AttributePath("stock_qty"));
        assertThat(function.arguments().get(1)).isEqualTo(FunctionArgument.literal(1));
    }

    @Test
    @DisplayName("Should keep an attribute assignment as a mapped reference token")
    void shouldKeepReferenceAssignment() {
        var query = update("UPDATE Product SET stock = minimumStock WHERE id = :id", "id", 7);
        assertThat(query.sets().getFirst().value().get()).isEqualTo(new ReferenceToken("minimum_stock"));
    }

    @Test
    @DisplayName("Should evaluate an independent assignment and keep ordinary ones")
    void shouldEvaluateIndependentAssignment() {
        var query = update("UPDATE Product SET stock = :quantity + 10, price = 3 WHERE id = :id",
                "quantity", 5, "id", 7);
        assertThat(query.sets().get(0).value().get()).isEqualTo(15);
        assertThat(query.sets().get(1).value().get()).isEqualTo(3);
    }

    @Test
    @DisplayName("Should preserve every assignment of a multiple assignment update")
    void shouldPreserveMultipleAssignments() {
        var query = update("UPDATE Product SET stock = stock - 1, price = :price WHERE id = :id",
                "price", 9, "id", 7);
        assertThat(query.sets()).hasSize(2);
        assertThat(query.sets().get(0).value().get()).isInstanceOf(NativeFunction.class);
        assertThat(query.sets().get(1).value().get()).isEqualTo(9);
    }

    @Test
    @DisplayName("Should resolve the parameters of a calculated update on every execution")
    void shouldResolveUpdateBindingsEveryExecution() {
        var statement = new UpdateQueryParser().prepare("UPDATE Product SET stock = stock + :amount WHERE id = :id",
                manager, observer);
        statement.bind("amount", 1).bind("id", 1).result();
        statement.bind("amount", 2).bind("id", 2).result();
        var captor = ArgumentCaptor.forClass(UpdateQuery.class);
        Mockito.verify(manager, Mockito.times(2)).update(captor.capture());
        var first = (NativeFunction) captor.getAllValues().get(0).sets().getFirst().value().get();
        var second = (NativeFunction) captor.getAllValues().get(1).sets().getFirst().value().get();
        assertThat(((FunctionArgument.ValueArgument) first.arguments().get(1)).value().get()).isEqualTo(1);
        assertThat(((FunctionArgument.ValueArgument) second.arguments().get(1)).value().get()).isEqualTo(2);
    }
}
