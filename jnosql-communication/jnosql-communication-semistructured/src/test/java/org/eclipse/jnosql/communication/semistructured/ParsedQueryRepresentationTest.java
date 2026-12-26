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

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Readable execution queries translated from query text")
class ParsedQueryRepresentationTest {

    private final CommunicationObserverParser observer = new CommunicationObserverParser() {
    };

    private String select(String text) {
        var manager = Mockito.mock(DatabaseManager.class);
        var captor = ArgumentCaptor.forClass(SelectQuery.class);
        new SelectQueryParser().query(text, null, manager, observer);
        Mockito.verify(manager).select(captor.capture());
        return captor.getValue().toString();
    }

    private String delete(String text) {
        var manager = Mockito.mock(DatabaseManager.class);
        var captor = ArgumentCaptor.forClass(DeleteQuery.class);
        new DeleteQueryParser().query(text, manager, observer);
        Mockito.verify(manager).delete(captor.capture());
        return captor.getValue().toString();
    }

    private String update(String text) {
        var manager = Mockito.mock(DatabaseManager.class);
        var captor = ArgumentCaptor.forClass(UpdateQuery.class);
        new UpdateQueryParser().query(text, manager, observer);
        Mockito.verify(manager).update(captor.capture());
        return captor.getValue().toString();
    }

    @ParameterizedTest(name = "{0}")
    @DisplayName("Should format parsed SELECT queries")
    @CsvSource(delimiter = '|', value = {
            "FROM Product|FROM Product",
            "SELECT name, price FROM Product WHERE price > 100|SELECT name, price FROM Product WHERE price > 100",
            "FROM Product WHERE stock < minimumStock|FROM Product WHERE stock < minimumStock",
            "FROM Product WHERE a = 1 OR b = 2 AND c = 3|FROM Product WHERE a = 1 OR (b = 2 AND c = 3)",
            "FROM Product ORDER BY price DESC, name ASC|FROM Product ORDER BY price DESC, name ASC",
    })
    void shouldFormatSelect(String text, String expected) {
        assertThat(select(text)).isEqualTo(expected);
    }

    @ParameterizedTest(name = "{0}")
    @DisplayName("Should format parsed DELETE queries")
    @CsvSource(delimiter = '|', value = {
            "DELETE FROM Product|DELETE FROM Product",
            "DELETE FROM Product WHERE active = FALSE|DELETE FROM Product WHERE active = FALSE",
            "DELETE FROM Product WHERE stock = 0 AND discontinued = TRUE|DELETE FROM Product WHERE stock = 0 AND discontinued = TRUE",
    })
    void shouldFormatDelete(String text, String expected) {
        assertThat(delete(text)).isEqualTo(expected);
    }

    @ParameterizedTest(name = "{0}")
    @DisplayName("Should format parsed UPDATE queries")
    @CsvSource(delimiter = '|', value = {
            "UPDATE Product SET active = FALSE|UPDATE Product SET active = FALSE",
            "UPDATE Product SET name = UPPER(name)|UPDATE Product SET name = UPPER(name)",
            "UPDATE Product SET description = NULL|UPDATE Product SET description = NULL",
    })
    void shouldFormatUpdate(String text, String expected) {
        assertThat(update(text)).isEqualTo(expected);
    }

    @Test
    @DisplayName("Should show unbound parameters by name before execution")
    void shouldShowUnboundParameters() {
        var manager = Mockito.mock(DatabaseManager.class);
        var statement = new SelectQueryParser().prepare("FROM Product WHERE name = :name AND code = ?1", null, manager, observer);
        assertThat(statement.select().orElseThrow().toString()).isEqualTo("FROM Product WHERE name = :name AND code = ?1");
    }

    @Test
    @DisplayName("Should not expose bound parameter values")
    void shouldNotExposeBoundValues() {
        var manager = Mockito.mock(DatabaseManager.class);
        var statement = new UpdateQueryParser().prepare("UPDATE Product SET stock = stock - :n, name = :name WHERE id = :id", manager, observer);
        statement.bind("n", 7).bind("name", "SECRET").bind("id", 99).result();
        var captor = ArgumentCaptor.forClass(UpdateQuery.class);
        Mockito.verify(manager).update(captor.capture());
        assertThat(captor.getValue().toString())
                .isEqualTo("UPDATE Product SET stock = stock - <value>, name = :name WHERE id = :id")
                .doesNotContain("SECRET", "99");
    }

    @Test
    @DisplayName("Should keep the parameter name in native predicates after binding")
    void shouldNotExposeValuesInNativePredicates() {
        var manager = Mockito.mock(DatabaseManager.class);
        var statement = new SelectQueryParser().prepare("FROM Product WHERE UPPER(name) = :secret", null, manager, observer);
        statement.bind("secret", "SECRET").result();
        var captor = ArgumentCaptor.forClass(SelectQuery.class);
        Mockito.verify(manager).select(captor.capture());
        var query = captor.getValue();
        assertThat(query.toString()).isEqualTo("FROM Product WHERE UPPER(name) = :secret");
        assertThat(query.condition().orElseThrow().rightOperand())
                .isInstanceOf(CriteriaOperand.Constant.class);
        assertThat(((CriteriaOperand.Constant) query.condition().orElseThrow().rightOperand()).value().get())
                .isEqualTo("SECRET");
    }

    @Test
    @DisplayName("Should keep the parentheses of nested evaluable functions in calculated assignments")
    void shouldKeepGroupingOfNestedFunctions() {
        var manager = Mockito.mock(DatabaseManager.class);
        var statement = new UpdateQueryParser().prepare("UPDATE Product SET price = price * (1 - :discount)", manager, observer);
        statement.bind("discount", 2).result();
        var captor = ArgumentCaptor.forClass(UpdateQuery.class);
        Mockito.verify(manager).update(captor.capture());
        assertThat(captor.getValue().toString()).startsWith("UPDATE Product SET price = price * (1 - ");
    }
}
