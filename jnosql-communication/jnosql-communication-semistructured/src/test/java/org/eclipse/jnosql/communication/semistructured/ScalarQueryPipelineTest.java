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
import org.eclipse.jnosql.communication.Value;
import org.eclipse.jnosql.communication.function.FunctionArgument;
import org.eclipse.jnosql.communication.function.NativeFunction;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

import java.util.Map;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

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

    @Nested
    @DisplayName("When comparing attributes")
    class WhenTheAttributesAreCompared {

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
            assertSoftly(softly -> {
                softly.assertThat(condition.condition()).as("condition.condition()").isEqualTo(expected);
                softly.assertThat(condition.element().name()).as("condition.element().name()").isEqualTo("stock_qty");
                softly.assertThat(condition.element().value().get()).as("condition.element().value().get()").isEqualTo(new ReferenceToken("minimum_stock"));
            });
        }

        @Test
        @DisplayName("Should keep a string literal as a literal and never map it")
        void shouldNotMapLiterals() {
            var condition = select("FROM Product WHERE stock < 'minimumStock'");
            assertThat(condition.element().value().get()).isEqualTo("minimumStock");
        }

        @Test
        @DisplayName("Should compare a native expression with a stored attribute")
        void shouldCompareNativeWithAttribute() {
            var condition = select("FROM Product WHERE price - quantity = stock");
            assertSoftly(softly -> {
                softly.assertThat(((CriteriaOperand.Function) condition.leftOperand()).function().name()).as("((CriteriaOperand.Function) condition.le").isEqualTo("SUBTRACT");
                softly.assertThat(condition.rightOperand()).as("condition.rightOperand()").isEqualTo(new CriteriaOperand.Attribute("stock_qty"));
            });
        }
    }

    @Nested
    @DisplayName("When converting scalar expressions in a condition")
    class WhenTheExpressionIsConverted {

        @Test
        @DisplayName("Should deliver a native MULTIPLY with mapped attribute arguments")
        void shouldDeliverNativeArithmetic() {
            var condition = select("FROM Product WHERE price * quantity > 1000");
            var function = ((CriteriaOperand.Function) condition.leftOperand()).function();
            assertSoftly(softly -> {
                softly.assertThat(condition.condition()).as("condition.condition()").isEqualTo(Condition.GREATER_THAN);
                softly.assertThat(function.name()).as("function.name()").isEqualTo("MULTIPLY");
            });
            assertThat(function.arguments()).containsExactly(new FunctionArgument.AttributePath("unit_price"),
                    new FunctionArgument.AttributePath("qty"));
            assertThat(((CriteriaOperand.Constant) condition.rightOperand()).value().get()).isEqualTo(1000);
        }

        @Test
        @DisplayName("Should evaluate an independent arithmetic expression to an ordinary value")
        void shouldEvaluateIndependentArithmetic() {
            var condition = select("FROM Product WHERE price > :amount * 2", "amount", 21);
            assertSoftly(softly -> {
                softly.assertThat(condition.isNative()).as("condition.isNative()").isFalse();
                softly.assertThat(condition.element().name()).as("condition.element().name()").isEqualTo("unit_price");
                softly.assertThat(condition.element().value().get()).as("condition.element().value().get()").isEqualTo(42);
            });
        }

        @ParameterizedTest(name = "{0} is mirrored to {1}")
        @CsvSource({"<,GREATER_THAN", "<=,GREATER_EQUALS_THAN", ">,LESSER_THAN", ">=,LESSER_EQUALS_THAN",
                "=,EQUALS"})
        @DisplayName("Should mirror an independent expression on the left of a stored attribute")
        void shouldSupportOperandSymmetry(String operator, Condition expected) {
            // Given
            var query = "FROM Product WHERE :price * 2 " + operator + " stock";

            // When
            var condition = select(query, "price", 5);

            // Then
            assertSoftly(softly -> {
                softly.assertThat(condition.condition()).as("condition.condition()").isEqualTo(expected);
                softly.assertThat(condition.element().name()).as("condition.element().name()").isEqualTo("stock_qty");
            });
        }

        @Test
        @DisplayName("Should mirror an independent expression against a stored expression")
        void shouldMirrorAgainstStoredExpression() {
            var condition = select("FROM Product WHERE :price * 2 < stock * quantity", "price", 5);
            var function = ((CriteriaOperand.Function) condition.leftOperand()).function();
            assertSoftly(softly -> {
                softly.assertThat(condition.condition()).as("condition.condition()").isEqualTo(Condition.GREATER_THAN);
                softly.assertThat(function.name()).as("function.name()").isEqualTo("MULTIPLY");
            });
        }

        @Test
        @DisplayName("Should map the attributes and keep the native expression of a BETWEEN bound")
        void shouldConvertBetweenBounds() {
            var condition = select("FROM Product WHERE price BETWEEN minimumStock + 1 AND stock");
            var bounds = (java.util.List<?>) condition.element().value().get();
            assertSoftly(softly -> {
                softly.assertThat(condition.element().name()).as("name").isEqualTo("unit_price");
                softly.assertThat(((Value) bounds.get(0)).get()).as("lower").isInstanceOf(NativeFunction.class);
                softly.assertThat(bounds.get(1)).as("upper").isEqualTo(new ReferenceToken("stock_qty"));
            });
        }

        @Test
        @DisplayName("Should evaluate the independent part and keep the native part of a mixed expression")
        void shouldSplitMixedExpression() {
            var condition = select("FROM Product WHERE price * (:quantity + 1) > 1000", "quantity", 4);
            var function = ((CriteriaOperand.Function) condition.leftOperand()).function();
            assertSoftly(softly -> {
                softly.assertThat(function.name()).as("function.name()").isEqualTo("MULTIPLY");
                softly.assertThat(function.arguments().get(0)).as("function.arguments().get(0)").isEqualTo(new FunctionArgument.AttributePath("unit_price"));
            });
            var argument = (FunctionArgument.ValueArgument) function.arguments().get(1);
            assertThat(argument.value().get()).isEqualTo(5);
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
            assertSoftly(softly -> {
                softly.assertThat(captor.getAllValues().get(0).condition().orElseThrow().element().value().get()).as("captor.getAllValues().get(0).condition()").isEqualTo(6);
                softly.assertThat(captor.getAllValues().get(1).condition().orElseThrow().element().value().get()).as("captor.getAllValues().get(1).condition()").isEqualTo(40);
            });
        }

        @Test
        @DisplayName("Should represent LIKE ESCAPE as a boolean function predicate")
        void shouldRepresentLikeEscape() {
            var condition = select("FROM Product WHERE price LIKE :pattern ESCAPE '!'", "pattern", "A!_%");
            var function = ((CriteriaOperand.Function) condition.leftOperand()).function();
            assertSoftly(softly -> {
                softly.assertThat(condition.condition()).as("condition.condition()").isEqualTo(Condition.EQUALS);
                softly.assertThat(function.name()).as("function.name()").isEqualTo("LIKE");
                softly.assertThat(function.arguments()).as("function.arguments()").hasSize(3);
                softly.assertThat(((CriteriaOperand.Constant) condition.rightOperand()).value().get()).as("((CriteriaOperand.Constant) condition.ri").isEqualTo(true);
            });
        }

        @Test
        @DisplayName("Should keep the negation of LIKE ESCAPE instead of comparing with false")
        void shouldNegateLikeEscape() {
            var condition = select("FROM Product WHERE price NOT LIKE 'A!_%' ESCAPE '!'");
            assertThat(condition.condition()).isEqualTo(Condition.NOT);
        }
    }

    @Nested
    @DisplayName("When converting calculated assignments")
    class WhenTheCalculatedUpdateIsConverted {

        @Test
        @DisplayName("Should keep a calculated assignment as a structured native function")
        void shouldKeepNativeAssignment() {
            var query = update("UPDATE Product SET stock = stock - 1 WHERE id = :id", "id", 7);
            var element = query.sets().getFirst();
            var function = (NativeFunction) element.value().get();
            assertSoftly(softly -> {
                softly.assertThat(element.name()).as("element.name()").isEqualTo("stock_qty");
                softly.assertThat(function.name()).as("function.name()").isEqualTo("SUBTRACT");
                softly.assertThat(function.arguments().get(0)).as("function.arguments().get(0)").isEqualTo(new FunctionArgument.AttributePath("stock_qty"));
                softly.assertThat(function.arguments().get(1)).as("function.arguments().get(1)").isEqualTo(FunctionArgument.literal(1));
            });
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
            assertSoftly(softly -> {
                softly.assertThat(query.sets().get(0).value().get()).as("query.sets().get(0).value().get()").isEqualTo(15);
                softly.assertThat(query.sets().get(1).value().get()).as("query.sets().get(1).value().get()").isEqualTo(3);
            });
        }

        @Test
        @DisplayName("Should preserve every assignment of a multiple assignment update")
        void shouldPreserveMultipleAssignments() {
            var query = update("UPDATE Product SET stock = stock - 1, price = :price WHERE id = :id",
                    "price", 9, "id", 7);
            assertSoftly(softly -> {
                softly.assertThat(query.sets()).as("query.sets()").hasSize(2);
                softly.assertThat(query.sets().get(0).value().get()).as("query.sets().get(0).value().get()").isInstanceOf(NativeFunction.class);
                softly.assertThat(query.sets().get(1).value().get()).as("query.sets().get(1).value().get()").isEqualTo(9);
            });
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
            assertSoftly(softly -> {
                softly.assertThat(((FunctionArgument.ValueArgument) first.arguments().get(1)).value().get()).as("((FunctionArgument.ValueArgument) first.").isEqualTo(1);
                softly.assertThat(((FunctionArgument.ValueArgument) second.arguments().get(1)).value().get()).as("((FunctionArgument.ValueArgument) second").isEqualTo(2);
            });
        }
    }
}
