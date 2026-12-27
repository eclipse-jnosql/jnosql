/*
 *  Copyright (c) 2026 Contributors to the Eclipse Foundation
 *   All rights reserved. This program and the accompanying materials
 *   are made available under the terms of the Eclipse Public License 2.0
 *   and Apache License v2.0 which accompanies this distribution.
 *   The Eclipse Public License is available at https://www.eclipse.org/legal/epl-2.0
 *   and the Apache License v2.0 is available at https://www.apache.org/licenses/LICENSE-2.0.
 *
 *   You may elect to redistribute this code under either of these licenses.
 *
 *   Contributors:
 *
 *   Otavio Santana
 */
package org.eclipse.jnosql.mapping.validator.query;

import org.eclipse.jnosql.mapping.validator.model.TypeSignature;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;
import static org.eclipse.jnosql.mapping.validator.query.QueryFixtures.DATE;
import static org.eclipse.jnosql.mapping.validator.query.QueryFixtures.INTEGER;
import static org.eclipse.jnosql.mapping.validator.query.QueryFixtures.STRING;
import static org.eclipse.jnosql.mapping.validator.query.QueryFixtures.listOf;
import static org.eclipse.jnosql.mapping.validator.query.QueryFixtures.personAttributes;
import static org.eclipse.jnosql.mapping.validator.query.QueryFixtures.signature;

@DisplayName("Query statements")
class QueryStatementTest {

    private static final PersistentAttributes PERSON = personAttributes();

    private static Function<QueryPlaceholder, Optional<TypeSignature>> bindings(Map<String, TypeSignature> types) {
        return placeholder -> Optional.ofNullable(types.get(placeholder.token()));
    }

    @Test
    @DisplayName("Should read the entity, selections, attributes and placeholders without any repository")
    void shouldReadStatement() {
        var statement = QueryStatementParser.parse("SELECT name FROM Person WHERE age > ?1 AND (name = :n OR name = :n) ORDER BY birth DESC");

        assertThat(statement.valid()).isTrue();
        assertThat(statement.kind()).isEqualTo(QueryStatement.Kind.SELECT);
        assertThat(statement.entity()).isEqualTo("Person");
        assertThat(statement.selections()).containsExactly("name");
        assertThat(statement.attributes()).containsExactly("name", "age", "birth");
        assertThat(statement.placeholders()).containsExactly(QueryPlaceholder.positional(1), QueryPlaceholder.named("n"));
        assertThat(statement.mixesBindingStyles()).isTrue();
    }

    @Test
    @DisplayName("Should leave the entity empty when the selection omits FROM")
    void shouldOmitEntity() {
        var statement = QueryStatementParser.parse("WHERE name = :name");

        assertThat(statement.hasEntity()).isFalse();
        assertThat(statement.named()).containsExactly(QueryPlaceholder.named("name"));
        assertThat(statement.positional()).isEmpty();
        assertThat(statement.mixesBindingStyles()).isFalse();
    }

    @Test
    @DisplayName("Should read updates, deletes and counts")
    void shouldReadMutations() {
        var update = QueryStatementParser.parse("UPDATE Person SET age = age + 1, name = :name, nickname = NULL WHERE id = ?1");
        var delete = QueryStatementParser.parse("DELETE FROM Person WHERE name = ?1");
        var count = QueryStatementParser.parse("SELECT COUNT(this) FROM Person");

        assertThat(update.kind().mutation()).isTrue();
        assertThat(update.attributes()).containsExactly("age", "name", "nickname", "id");
        assertThat(update.comparisons()).extracting(QueryComparison::attribute).containsExactly("age", "name", "id");
        assertThat(delete.kind()).isEqualTo(QueryStatement.Kind.DELETE);
        assertThat(delete.entity()).isEqualTo("Person");
        assertThat(count.aggregate()).isTrue();
        assertThat(count.kind().mutation()).isFalse();
    }

    @Test
    @DisplayName("Should not read function names, literals or enum constants as attributes")
    void shouldNotReadAttributes() {
        var statement = QueryStatementParser.parse("FROM Person WHERE UPPER(name) = :n AND name = 'age' AND status = ACTIVE AND id(this) = ?1");

        assertThat(statement.attributes()).containsExactly("name", "status", "id");
    }

    @Test
    @DisplayName("Should report malformed text as an invalid statement with no further content")
    void shouldReportSyntax() {
        var statement = QueryStatementParser.parse("WHERE name =");

        assertThat(statement.valid()).isFalse();
        assertThat(statement.error()).isNotBlank();
        assertThat(statement.attributes()).isEmpty();
        assertThat(QueryStatementParser.parse("FROM Person p WHERE p.age > 1").valid()).isFalse();
    }

    @Test
    @DisplayName("Should find the attributes the entity definitely lacks, by Java name, storage name and path")
    void shouldFindUnknownAttributes() {
        var statement = QueryStatementParser.parse("SELECT price FROM Person WHERE person_name = :n AND address.city = :c AND id(this) = ?1 AND agee > 1 ORDER BY cost");

        assertThat(QueryStatementChecks.unknownAttributes(statement, PERSON)).containsExactly("price", "agee", "cost");
        assertThat(QueryStatementChecks.unknownAttributes(statement, PersistentAttributes.unresolved())).isEmpty();
    }

    @Test
    @DisplayName("Should type parameters against attributes and judge nothing that is undetermined")
    void shouldCheckTypes() {
        var statement = QueryStatementParser.parse("FROM Person WHERE age > :age AND name = :name AND birth BETWEEN :low AND :high AND tags IN :tags AND nickname = :nick");
        var types = Map.of(":age", signature(STRING), ":name", signature(STRING), ":low", signature(DATE), ":high", signature(INTEGER),
                ":tags", listOf(STRING), ":nick", signature(INTEGER));

        assertThat(QueryStatementChecks.typeProblems(statement, PERSON, bindings(types))).hasSize(2)
                .extracting(QueryTypeChecker.Problem::description)
                .anyMatch(problem -> problem.contains("'age'"))
                .anyMatch(problem -> problem.contains("'birth'"))
                .noneMatch(problem -> problem.contains("'nickname'"));
        assertThat(QueryStatementChecks.typeProblems(statement, PERSON, placeholder -> Optional.empty())).isEmpty();
    }

    @Test
    @DisplayName("Should read a single placeholder after IN as one item or as a collection")
    void shouldReadMembership() {
        var statement = QueryStatementParser.parse("FROM Person WHERE name IN :names AND age IN (1, :age, 3)");

        assertThat(QueryStatementChecks.typeProblems(statement, PERSON, bindings(Map.of(":names", listOf(STRING), ":age", signature(INTEGER))))).isEmpty();
        assertThat(QueryStatementChecks.typeProblems(statement, PERSON, bindings(Map.of(":names", listOf(INTEGER), ":age", signature(STRING)))))
                .hasSize(2);
    }

    @Test
    @DisplayName("Should compare an attribute with another attribute and ignore a bare name that is no attribute")
    void shouldCompareAttributes() {
        var incompatible = QueryStatementParser.parse("FROM Person WHERE age = name");
        var compatible = QueryStatementParser.parse("FROM Person WHERE name = address.city AND age = ACTIVE");

        assertThat(QueryStatementChecks.typeProblems(incompatible, PERSON, placeholder -> Optional.empty())).hasSize(1);
        assertThat(QueryStatementChecks.typeProblems(compatible, PERSON, placeholder -> Optional.empty())).isEmpty();
    }

    @Test
    @DisplayName("Should type an update assignment and ignore arithmetic")
    void shouldCheckAssignments() {
        var statement = QueryStatementParser.parse("UPDATE Person SET age = :age, name = name || 'x' WHERE name = :name");

        assertThat(QueryStatementChecks.typeProblems(statement, PERSON, bindings(Map.of(":age", signature(STRING), ":name", signature(STRING)))))
                .hasSize(1);
    }

    @Test
    @DisplayName("Should find the attribute a single selection reads")
    void shouldSelectAttribute() {
        assertThat(QueryStatementChecks.selectedAttribute(QueryStatementParser.parse("SELECT age FROM Person"), PERSON))
                .hasValueSatisfying(attribute -> assertThat(attribute.name()).isEqualTo("age"));
        assertThat(QueryStatementChecks.selectedAttribute(QueryStatementParser.parse("SELECT age, name FROM Person"), PERSON)).isEmpty();
        assertThat(QueryStatementChecks.selectedAttribute(QueryStatementParser.parse("SELECT price FROM Person"), PERSON)).isEmpty();
    }

    @Test
    @DisplayName("Should parse placeholders as they are written")
    void shouldParsePlaceholders() {
        assertThat(QueryPlaceholder.parse(":name")).contains(QueryPlaceholder.named("name"));
        assertThat(QueryPlaceholder.parse("?2")).contains(QueryPlaceholder.positional(2));
        assertThat(QueryPlaceholder.parse("?x")).isEmpty();
        assertThat(QueryPlaceholder.parse("name")).isEmpty();
        assertThat(QueryPlaceholder.positional(2).token()).isEqualTo("?2");
    }
}
