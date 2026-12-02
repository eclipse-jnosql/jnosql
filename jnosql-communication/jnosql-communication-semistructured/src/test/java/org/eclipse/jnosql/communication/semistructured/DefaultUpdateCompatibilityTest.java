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

import org.eclipse.jnosql.communication.ReferenceToken;
import org.eclipse.jnosql.communication.function.FunctionArgument;
import org.eclipse.jnosql.communication.function.NativeFunction;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("The default DatabaseManager update implementation")
class DefaultUpdateCompatibilityTest {

    private DatabaseManager manager;

    private CommunicationEntity stored;

    @BeforeEach
    void setUp() {
        manager = Mockito.mock(DatabaseManager.class, Mockito.CALLS_REAL_METHODS);
        stored = CommunicationEntity.of("Product");
        stored.add("id", 1);
        stored.add("stock", 3);
        Mockito.doReturn(Stream.of(stored)).when(manager).select(Mockito.any(SelectQuery.class));
        Mockito.doReturn(stored).when(manager).update(Mockito.any(CommunicationEntity.class));
    }

    private CommunicationEntity updated() {
        var captor = ArgumentCaptor.forClass(CommunicationEntity.class);
        Mockito.verify(manager).update(captor.capture());
        return captor.getValue();
    }

    private void run(String query, Object... bindings) {
        var statement = new UpdateQueryParser().prepare(query, manager, CommunicationObserverParser.EMPTY);
        for (int index = 0; index < bindings.length; index += 2) {
            statement.bind((String) bindings[index], bindings[index + 1]);
        }
        statement.result();
    }

    private void verifyNothingRan() {
        Mockito.verify(manager, Mockito.never()).select(Mockito.any(SelectQuery.class));
        Mockito.verify(manager, Mockito.never()).update(Mockito.any(CommunicationEntity.class));
    }

    private static UpdateQuery query(Element... sets) {
        return new DefaultUpdateQuery("Product", List.of(sets), CriteriaCondition.eq("id", 1));
    }

    @Nested
    @DisplayName("When updating with supported assignments")
    class WhenTheAssignmentsAreSupported {

        @Test
        @DisplayName("Should keep applying an ordinary assignment")
        void shouldApplyOrdinary() {
            run("UPDATE Product SET stock = 10 WHERE id = 1");
            assertThat(updated().find("stock").orElseThrow().get()).isEqualTo(10);
        }

        @Test
        @DisplayName("Should keep applying several ordinary assignments")
        void shouldApplyMultipleOrdinary() {
            run("UPDATE Product SET stock = 10, name = 'Ada' WHERE id = 1");
            var entity = updated();
            assertSoftly(softly -> {
                softly.assertThat(entity.find("stock").orElseThrow().get()).as("entity.find('stock').orElseThrow().get()").isEqualTo(10);
                softly.assertThat(entity.find("name").orElseThrow().get()).as("entity.find('name').orElseThrow().get()").isEqualTo("Ada");
            });
        }

        @Test
        @DisplayName("Should keep applying a bound parameter")
        void shouldApplyParameter() {
            run("UPDATE Product SET stock = :stock WHERE id = 1", "stock", 11);
            assertThat(updated().find("stock").orElseThrow().get()).isEqualTo(11);
        }

        @ParameterizedTest(name = "{0}")
        @CsvSource(delimiter = ';', value = {
                "UPDATE Product SET name = UPPER(:v) WHERE id = 1;ada;name;ADA",
                "UPDATE Product SET name = LEFT(:v, 2) WHERE id = 1;ada;name;ad",
                "UPDATE Product SET stock = :v + 10 WHERE id = 1;5;stock;15",
                "UPDATE Product SET stock = :v * 2 - 1 WHERE id = 1;5;stock;9",
                "UPDATE Product SET stock = -:v WHERE id = 1;5;stock;-5",
                "UPDATE Product SET name = :v || '!' WHERE id = 1;ada;name;ada!",
                "UPDATE Product SET name = :v || ' ' || :v WHERE id = 1;ada;name;ada ada"})
        @DisplayName("Should apply evaluable function and arithmetic assignments through Value")
        void shouldApplyEvaluable(String query, String bound, String field, String expected) {
            Object value = bound.matches("\\d+") ? Integer.valueOf(bound) : bound;
            run(query, "v", value);
            assertThat(String.valueOf(updated().find(field).orElseThrow().get())).isEqualTo(expected);
        }

        @Test
        @DisplayName("Should keep the behavior of an empty selection")
        void shouldKeepEmptySelection() {
            Mockito.doReturn(Stream.empty()).when(manager).select(Mockito.any(SelectQuery.class));
            run("UPDATE Product SET stock = :v + 1 WHERE id = 1", "v", 1);
            Mockito.verify(manager, Mockito.never()).update(Mockito.any(CommunicationEntity.class));
        }

        @Test
        @DisplayName("Should not evaluate a lazy assignment while validating it")
        void shouldNotEvaluateWhileValidating() {
            var statement = new UpdateQueryParser().prepare("UPDATE Product SET stock = :v + 1 WHERE id = 1",
                    manager, CommunicationObserverParser.EMPTY);
            statement.bind("v", "not a number");
            // validation and the default execution only copy the lazy value; nothing reads it, so nothing fails
            statement.result();
            var value = updated().find("stock").orElseThrow().value();
            assertThatThrownBy(value::get).isNotInstanceOf(UnsupportedOperationException.class);
        }

        @Test
        @DisplayName("Should evaluate a function once and keep its memoized result")
        void shouldMemoize() {
            run("UPDATE Product SET stock = :v + 1 WHERE id = 1", "v", 1);
            var entity = updated();
            var value = entity.find("stock").orElseThrow().value();
            assertSoftly(softly -> {
                softly.assertThat(value.get()).as("value.get()").isEqualTo(2);
                softly.assertThat(value.get(Integer.class)).as("value.get(Integer.class)").isEqualTo(2);
            });
        }
    }

    @Nested
    @DisplayName("When updating with assignments that need the database")
    class WhenTheAssignmentsAreRejected {

        @Test
        @DisplayName("Should reject a native function assignment before selecting or updating")
        void shouldRejectNative() {
            var function = NativeFunction.of("SUBTRACT", new FunctionArgument.AttributePath("stock"),
                    FunctionArgument.literal(1));
            assertThatThrownBy(() -> manager.update(query(Element.of("stock", function))))
                    .isInstanceOf(UnsupportedOperationException.class);
            verifyNothingRan();
        }

        @Test
        @DisplayName("Should reject a reference token assignment before selecting or updating")
        void shouldRejectReference() {
            assertThatThrownBy(() -> manager.update(query(Element.of("stock", new ReferenceToken("minimumStock")))))
                    .isInstanceOf(UnsupportedOperationException.class);
            verifyNothingRan();
        }

        @ParameterizedTest(name = "{0}")
        @CsvSource(delimiter = ';', value = {
                "UPDATE Product SET stock = stock - 1 WHERE id = 1",
                "UPDATE Product SET stock = minimumStock WHERE id = 1",
                "UPDATE Product SET name = 'a', stock = stock - 1 WHERE id = 1",
                "UPDATE Product SET stock = stock - 1, name = 'a' WHERE id = 1",
                "UPDATE Product SET name = UPPER(name) WHERE id = 1",
                "UPDATE Product SET name = first || ' ' || last WHERE id = 1"})
        @DisplayName("Should reject the whole parsed operation when any assignment needs the database")
        void shouldRejectWholeOperation(String query) {
            assertThatThrownBy(() -> run(query)).isInstanceOf(UnsupportedOperationException.class);
            verifyNothingRan();
            assertSoftly(softly -> {
                softly.assertThat(stored.find("name")).as("stored.find('name')").isEmpty();
                softly.assertThat(stored.find("stock").orElseThrow().get()).as("stored.find('stock').orElseThrow().get()").isEqualTo(3);
            });
        }
    }
}
