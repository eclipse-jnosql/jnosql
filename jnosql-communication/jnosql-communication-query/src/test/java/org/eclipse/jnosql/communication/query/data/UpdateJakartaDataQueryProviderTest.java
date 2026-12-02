/*
 *  Copyright (c) 2024 Contributors to the Eclipse Foundation
 *  All rights reserved. This program and the accompanying materials
 *  are made available under the terms of the Eclipse Public License 2.0
 *  and Apache License v2.0 which accompanies this distribution.
 *  The Eclipse Public License is available at https://www.eclipse.org/legal/epl-2.0
 *  and the Apache License v2.0 is available at https://www.apache.org/licenses/LICENSE-2.0.
 *  You may elect to redistribute this code under either of these licenses.
 *  Contributors:
 *  Otavio Santana
 */
package org.eclipse.jnosql.communication.query.data;

import org.assertj.core.api.Assertions;
import org.assertj.core.api.SoftAssertions;
import org.eclipse.jnosql.communication.Condition;
import org.eclipse.jnosql.communication.query.NumberQueryValue;
import org.eclipse.jnosql.communication.query.QueryPath;
import org.eclipse.jnosql.communication.query.ValueType;
import org.eclipse.jnosql.communication.query.StringQueryValue;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class UpdateJakartaDataQueryProviderTest {

    @Nested
    @DisplayName("When the update jakarta data query provider is used")
    class WhenTheUpdateJakartaDataQueryProvider {
    }

    private UpdateParser updateParser;

    @BeforeEach
    void setUp() {
        updateParser = new UpdateParser();
    }

    @ParameterizedTest(name = "Should parser the query {0}")
    @DisplayName("Should Return Parser Query")
    @ValueSource(strings = "UPDATE entity SET name = 'Ada'")
    void shouldReturnParserQuery(String query) {
        var updateQuery = updateParser.apply(query);

        SoftAssertions.assertSoftly(soft -> {
            soft.assertThat(updateQuery.where()).isEmpty();
            soft.assertThat(updateQuery.entity()).isEqualTo("entity");
            soft.assertThat(updateQuery.set()).isNotNull().hasSize(1)
                    .contains(JDQLUpdateItem.of("name", StringQueryValue.of("Ada")));
        });
    }

    @ParameterizedTest(name = "Should parser the query {0}")
    @DisplayName("Should Return Parser Query Age")
    @ValueSource(strings = "UPDATE entity SET name = 'Ada', age = 10, salary = 10.15")
    void shouldReturnParserQueryAge(String query) {
        var updateQuery = updateParser.apply(query);

        SoftAssertions.assertSoftly(soft -> {
            soft.assertThat(updateQuery.where()).isEmpty();
            soft.assertThat(updateQuery.entity()).isEqualTo("entity");
            soft.assertThat(updateQuery.set()).isNotNull().hasSize(3)
                    .contains(JDQLUpdateItem.of("name", StringQueryValue.of("Ada")),
                            JDQLUpdateItem.of("age", NumberQueryValue.of(10)),
                            JDQLUpdateItem.of("salary", NumberQueryValue.of(10.15)));
        });
    }


    @ParameterizedTest(name = "Should parser the query {0}")
    @DisplayName("Should Return Parser Param")
    @ValueSource(strings = "UPDATE entity SET name = :param")
    void shouldReturnParserParam(String query) {
        var updateQuery = updateParser.apply(query);

        SoftAssertions.assertSoftly(soft -> {
            soft.assertThat(updateQuery.where()).isEmpty();
            soft.assertThat(updateQuery.entity()).isEqualTo("entity");
            soft.assertThat(updateQuery.set()).isNotNull().hasSize(1)
                    .contains(JDQLUpdateItem.of("name", DefaultQueryValue.of("param")));
        });
    }

    @ParameterizedTest(name = "Should parser the query {0}")
    @DisplayName("Should Return Parser Param Index")
    @ValueSource(strings = "UPDATE entity SET name = ?1")
    void shouldReturnParserParamIndex(String query) {
        var updateQuery = updateParser.apply(query);

        SoftAssertions.assertSoftly(soft -> {
            soft.assertThat(updateQuery.where()).isEmpty();
            soft.assertThat(updateQuery.entity()).isEqualTo("entity");
            soft.assertThat(updateQuery.set()).isNotNull().hasSize(1)
                    .contains(JDQLUpdateItem.of("name", DefaultQueryValue.of("?1")));
        });
    }


    @ParameterizedTest(name = "Should parser the query {0}")
    @DisplayName("Should Eq")
    @ValueSource(strings = "UPDATE entity SET name = 'Ada' WHERE age = 10")
    void shouldEq(String query){
        var updateQuery = updateParser.apply(query);

        SoftAssertions.assertSoftly(soft -> {
            soft.assertThat(updateQuery.entity()).isEqualTo("entity");
            soft.assertThat(updateQuery.where()).isNotEmpty();
            var where = updateQuery.where().orElseThrow();
            var condition = where.condition();
            soft.assertThat(condition.condition()).isEqualTo(Condition.EQUALS);
            soft.assertThat(condition.name()).isEqualTo("age");
            soft.assertThat(condition.value()).isEqualTo(NumberQueryValue.of(10));

            soft.assertThat(updateQuery.set()).isNotNull().hasSize(1)
                    .contains(JDQLUpdateItem.of("name", StringQueryValue.of("Ada")));
        });
    }

    @ParameterizedTest(name = "Should parser the query {0}")
    @DisplayName("Should Eq Double")
    @ValueSource(strings = "UPDATE entity SET name = 'Ada' WHERE salary = 10.15")
    void shouldEqDouble(String query){
        var updateQuery = updateParser.apply(query);

        SoftAssertions.assertSoftly(soft -> {
            soft.assertThat(updateQuery.entity()).isEqualTo("entity");
            soft.assertThat(updateQuery.where()).isNotEmpty();
            var where = updateQuery.where().orElseThrow();
            var condition = where.condition();
            soft.assertThat(condition.condition()).isEqualTo(Condition.EQUALS);
            soft.assertThat(condition.name()).isEqualTo("salary");
            soft.assertThat(condition.value()).isEqualTo(NumberQueryValue.of(10.15));

            soft.assertThat(updateQuery.set()).isNotNull().hasSize(1)
                    .contains(JDQLUpdateItem.of("name", StringQueryValue.of("Ada")));
        });
    }

    @ParameterizedTest(name = "Should parser the query {0}")
    @DisplayName("Should Eq String")
    @ValueSource(strings = {"UPDATE entity SET name = 'Ada' WHERE name = \"Otavio\""})
    void shouldEqString(String query){
        var updateQuery = updateParser.apply(query);

        SoftAssertions.assertSoftly(soft -> {
            soft.assertThat(updateQuery.entity()).isEqualTo("entity");
            soft.assertThat(updateQuery.where()).isNotEmpty();
            var where = updateQuery.where().orElseThrow();
            var condition = where.condition();
            soft.assertThat(condition.condition()).isEqualTo(Condition.EQUALS);
            soft.assertThat(condition.name()).isEqualTo("name");
            soft.assertThat(condition.value()).isEqualTo(StringQueryValue.of("Otavio"));

            soft.assertThat(updateQuery.set()).isNotNull().hasSize(1)
                    .contains(JDQLUpdateItem.of("name", StringQueryValue.of("Ada")));
        });
    }

    @ParameterizedTest(name = "Should parser the query {0}")
    @DisplayName("Should Eq String Single Quote")
    @ValueSource(strings = {"UPDATE entity SET name = 'Ada' WHERE name = 'Otavio'"})
    void shouldEqStringSingleQuote(String query){
        var updateQuery = updateParser.apply(query);

        SoftAssertions.assertSoftly(soft -> {
            soft.assertThat(updateQuery.entity()).isEqualTo("entity");
            soft.assertThat(updateQuery.where()).isNotEmpty();
            var where = updateQuery.where().orElseThrow();
            var condition = where.condition();
            soft.assertThat(condition.condition()).isEqualTo(Condition.EQUALS);
            soft.assertThat(condition.name()).isEqualTo("name");
            soft.assertThat(condition.value()).isEqualTo(StringQueryValue.of("Otavio"));

            soft.assertThat(updateQuery.set()).isNotNull().hasSize(1)
                    .contains(JDQLUpdateItem.of("name", StringQueryValue.of("Ada")));
        });
    }

    @ParameterizedTest(name = "Should parse the calculated assignment {0}")
    @DisplayName("Should translate the operators of an assignment into functions")
    @CsvSource(delimiter = ';', value = {
            "UPDATE Box SET length = length + ?1;ADD",
            "UPDATE Box SET length = length - ?1;SUBTRACT",
            "UPDATE Box SET length = length * ?1;MULTIPLY",
            "UPDATE Box SET length = length / ?1;DIVIDE",
            "UPDATE Box SET length = length || ?1;CONCAT"})
    void shouldTranslateOperatorsInUpdate(String query, String operation) {
        var item = updateParser.apply(query).set().get(0);

        var function = (org.eclipse.jnosql.communication.query.Function) item.value().get();
        SoftAssertions.assertSoftly(soft -> {
            soft.assertThat(item.name()).isEqualTo("length");
            soft.assertThat(item.value().type()).isEqualTo(ValueType.FUNCTION);
            soft.assertThat(function.name()).isEqualTo(operation);
            soft.assertThat(function.params()).hasSize(2);
            soft.assertThat(function.params()[0]).isEqualTo(QueryPath.of("length"));
            soft.assertThat(function.isNative()).isTrue();
        });
    }

    @ParameterizedTest(name = "Should parse the query {0}")
    @DisplayName("Should keep an attribute reference in parentheses as the attribute")
    @ValueSource(strings = {"UPDATE Box SET length = (length)"})
    void shouldUnwrapParenthesesInUpdate(String query) {
        var item = updateParser.apply(query).set().get(0);

        Assertions.assertThat(item.value()).isEqualTo(QueryPath.of("length"));
    }

    @ParameterizedTest(name = "Should parse the query {0}")
    @DisplayName("Should parse several calculated assignments")
    @ValueSource(strings = {"UPDATE Coordinate SET x = :newX, y = y / :yDivisor WHERE id = :id"})
    void shouldParseMultipleCalculatedAssignments(String query) {
        var items = updateParser.apply(query).set();

        SoftAssertions.assertSoftly(soft -> {
            soft.assertThat(items).hasSize(2);
            soft.assertThat(items.get(0).value().type()).isEqualTo(ValueType.PARAMETER);
            soft.assertThat(items.get(1).value().type()).isEqualTo(ValueType.FUNCTION);
            soft.assertThat(((org.eclipse.jnosql.communication.query.Function) items.get(1).value().get()).name())
                    .isEqualTo("DIVIDE");
        });
    }

}
