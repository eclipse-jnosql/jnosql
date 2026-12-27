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
package org.eclipse.jnosql.communication.query.format;

import jakarta.data.Sort;
import org.eclipse.jnosql.communication.Condition;
import org.eclipse.jnosql.communication.query.DeleteQuery;
import org.eclipse.jnosql.communication.query.NumberQueryValue;
import org.eclipse.jnosql.communication.query.QueryPath;
import org.eclipse.jnosql.communication.query.Where;
import org.eclipse.jnosql.communication.query.data.DeleteParser;
import org.eclipse.jnosql.communication.query.data.DefaultQueryCondition;
import org.eclipse.jnosql.communication.query.data.SelectParser;
import org.eclipse.jnosql.communication.query.data.UpdateParser;
import org.eclipse.jnosql.communication.query.method.DeleteByMethodQueryParser;
import org.eclipse.jnosql.communication.query.method.SelectMethodQueryParser;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("The readable representation of complete queries")
class QueryRepresentationTest {

    private String select(String query) {
        return new SelectParser().apply(query, "Product").toString();
    }

    private String delete(String query) {
        return new DeleteParser().apply(query).toString();
    }

    private String update(String query) {
        return new UpdateParser().apply(query).toString();
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = ';', value = {
            "FROM Product;FROM Product",
            "SELECT name, price FROM Product;SELECT name, price FROM Product",
            "FROM Product WHERE price > 100;FROM Product WHERE price > 100",
            "SELECT COUNT(THIS) FROM Product WHERE active = TRUE;SELECT COUNT(THIS) FROM Product WHERE active = TRUE",
            "SELECT name, price FROM Product ORDER BY price DESC, name ASC;"
                    + "SELECT name, price FROM Product ORDER BY price DESC, name ASC",
            "FROM Product ORDER BY name;FROM Product ORDER BY name ASC",
            "FROM Product WHERE stock < minimumStock;FROM Product WHERE stock < minimumStock",
            "FROM Product WHERE (a = 1 OR b = 2) AND c = :c;FROM Product WHERE (a = 1 OR b = 2) AND c = :c",
            "FROM Product WHERE a = 1 OR (b = 2 AND c = ?1);FROM Product WHERE a = 1 OR (b = 2 AND c = ?1)",
            "FROM Product WHERE UPPER(LEFT(name, 3)) = 'JAV' AND NOT (price * 2 < 10);"
                    + "FROM Product WHERE UPPER(LEFT(name, 3)) = 'JAV' AND NOT (price * 2 < 10)"})
    @DisplayName("should show parsed SELECT queries")
    void shouldShowSelect(String query, String expected) {
        assertThat(select(query)).isEqualTo(expected);
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = ';', value = {
            "DELETE FROM Product;DELETE FROM Product",
            "DELETE FROM Product WHERE active = FALSE;DELETE FROM Product WHERE active = FALSE",
            "DELETE FROM Product WHERE stock = 0 AND discontinued = TRUE;"
                    + "DELETE FROM Product WHERE stock = 0 AND discontinued = TRUE"})
    @DisplayName("should show parsed DELETE queries")
    void shouldShowDelete(String query, String expected) {
        assertThat(delete(query)).isEqualTo(expected);
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = ';', value = {
            "UPDATE Product SET active = FALSE;UPDATE Product SET active = FALSE",
            "UPDATE Product SET name = :name, price = :price;UPDATE Product SET name = :name, price = :price",
            "UPDATE Product SET stock = stock - 1 WHERE id = :id;UPDATE Product SET stock = stock - 1 WHERE id = :id",
            "UPDATE Product SET price = price * (1 - :discount);UPDATE Product SET price = price * (1 - :discount)",
            "UPDATE Product SET name = UPPER(name);UPDATE Product SET name = UPPER(name)",
            "UPDATE Product SET description = NULL;UPDATE Product SET description = NULL",
            "UPDATE Product SET code = 'A' || suffix, copy = other;UPDATE Product SET code = 'A' || suffix, copy = other",
            "UPDATE Product SET price = price - (discount + tax);UPDATE Product SET price = price - (discount + tax)",
            "UPDATE Product SET name = 'O''Neil';UPDATE Product SET name = 'O''''Neil'"})
    @DisplayName("should show parsed UPDATE queries, keeping references apart from literals")
    void shouldShowUpdate(String query, String expected) {
        assertThat(update(query)).isEqualTo(expected);
    }

    @Test
    @DisplayName("should show field-level deletion and the options beyond JCQL as diagnostics")
    void shouldShowDiagnostics() {
        var condition = new DefaultQueryCondition(QueryPath.of("age"), Condition.GREATER_THAN, NumberQueryValue.of(10));
        assertThat(DeleteQuery.of("Person", List.of("name", "age"), Where.of(condition)))
                .hasToString("DELETE [FIELDS name, age] FROM Person WHERE age > 10");
        assertThat(DeleteQuery.of("Person", null)).hasToString("DELETE FROM Person");
        assertThat(DeleteQuery.of("", null)).hasToString("DELETE FROM <entity>");
    }

    @Test
    @DisplayName("should show a query built from a method name like a parsed one")
    void shouldShowMethodQueries() {
        var select = new SelectMethodQueryParser().apply("findByNameOrderByAgeDesc", "Person").toString();
        assertThat(select).startsWith("FROM Person WHERE name = ").endsWith("ORDER BY age DESC");
        assertThat(new SelectMethodQueryParser().apply("countBy", "Person")).hasToString("SELECT COUNT(THIS) FROM Person");
        assertThat(new SelectMethodQueryParser().apply("findFirst3By", "Person")).hasToString("FROM Person LIMIT 3");
        assertThat(new DeleteByMethodQueryParser().apply("deleteByAge", "Person").toString())
                .startsWith("DELETE FROM Person WHERE age = ");
    }

    @Test
    @DisplayName("should show sort options as diagnostics")
    void shouldShowSortOptions() {
        var query = new SelectParser().apply("FROM Product ORDER BY name", "Product");
        var sorts = List.<Sort<?>>of(Sort.asc("name"), Sort.desc("price"), Sort.ascIgnoreCase("code"));
        var rendered = SelectQueryFormatter.format(new org.eclipse.jnosql.communication.query.SelectQuery() {
            public List<String> fields() { return List.of(); }
            public String entity() { return "Product"; }
            public java.util.Optional<Where> where() { return java.util.Optional.empty(); }
            public long skip() { return 5; }
            public long limit() { return 10; }
            public List<Sort<?>> orderBy() { return sorts; }
            public boolean isCount() { return false; }
        });
        assertThat(query.orderBy()).hasSize(1);
        assertThat(rendered).isEqualTo("FROM Product ORDER BY name ASC, price DESC, code ASC [IGNORE CASE] LIMIT 10 OFFSET 5");
    }

    @Test
    @DisplayName("should not change the query nor its equality when formatted")
    void shouldNotChangeQuery() {
        var parser = new UpdateParser();
        var query = parser.apply("UPDATE Product SET name = UPPER(name) WHERE id = :id");
        var hash = query.hashCode();
        var representation = query.toString();
        assertThat(query).hasToString(representation);
        assertThat(query.hashCode()).isEqualTo(hash);
        assertThat(query).isEqualTo(query);
        assertThat(query.set()).hasSize(1);
    }
}
