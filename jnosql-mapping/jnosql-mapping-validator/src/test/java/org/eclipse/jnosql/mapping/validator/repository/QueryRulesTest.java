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
package org.eclipse.jnosql.mapping.validator.repository;

import org.eclipse.jnosql.mapping.validator.config.ValidationMode;
import org.eclipse.jnosql.mapping.validator.diagnostic.ValidationViolation;
import org.eclipse.jnosql.mapping.validator.engine.RepositoryEngines;
import org.eclipse.jnosql.mapping.validator.model.AnnotationDeclaration;
import org.eclipse.jnosql.mapping.validator.model.AttributeDeclaration;
import org.eclipse.jnosql.mapping.validator.model.Embedding;
import org.eclipse.jnosql.mapping.validator.model.EntityDeclaration;
import org.eclipse.jnosql.mapping.validator.model.MethodKind;
import org.eclipse.jnosql.mapping.validator.model.RepositoryDeclaration;
import org.eclipse.jnosql.mapping.validator.model.RepositoryMethod;
import org.eclipse.jnosql.mapping.validator.model.RepositoryParameter;
import org.eclipse.jnosql.mapping.validator.model.TypeDescriptor;
import org.eclipse.jnosql.mapping.validator.model.TypeSignature;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.PERSON;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.PERSON_NAME;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.REPOSITORY_NAME;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.STRING;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.generic;

@DisplayName("Annotated query rules")
class QueryRulesTest {

    private static final String ADDRESS = "com.acme.Address";
    private static final TypeDescriptor LONG_TYPE = TypeDescriptor.of("java.lang.Long");
    private static final TypeDescriptor STRING_TYPE = TypeDescriptor.of("java.lang.String");
    private static final TypeDescriptor INT_TYPE = TypeDescriptor.of("java.lang.Integer");
    private static final TypeSignature INT = TypeSignature.primitive("int");
    private static final TypeSignature LONG = TypeSignature.primitive("long");
    private static final TypeSignature VOID = TypeSignature.primitive("void");
    private static final TypeSignature DECIMAL = TypeSignature.of(TypeDescriptor.of("java.math.BigDecimal"));
    private static final TypeSignature PEOPLE = generic("java.util.List", PERSON);
    private static final TypeSignature LIMIT = TypeSignature.of(TypeDescriptor.of(LifecycleSignature.LIMIT));
    private static final TypeSignature NUMBERS = TypeSignature.parameterized(new TypeDescriptor("java.util.List",
            java.util.Set.of("java.util.List", "java.util.Collection", "java.lang.Iterable")),
            List.of(TypeSignature.of(TypeDescriptor.of("java.lang.Integer"))));
    private static final String QUERY = OperationAnnotation.QUERY.annotation();
    private static final String PARAM = "jakarta.data.repository.Param";

    private static final Map<String, EntityDeclaration> ENTITIES = Map.of(
            PERSON_NAME, entity(PERSON_NAME, true, new AttributeDeclaration("code", "_id", LONG_TYPE, true, "_id", "", null),
                    attribute("name", STRING_TYPE), attribute("age", INT_TYPE),
                    new AttributeDeclaration("address", "address", TypeDescriptor.of(ADDRESS), false, "", "", null, new Embedding(ADDRESS, true))),
            ADDRESS, entity(ADDRESS, false, attribute("city", STRING_TYPE)));

    private static AttributeDeclaration attribute(String property, TypeDescriptor type) {
        return new AttributeDeclaration(property, property, type, false, "", "", null);
    }

    private static EntityDeclaration entity(String name, boolean entity, AttributeDeclaration... attributes) {
        return new EntityDeclaration(name, name.substring(name.lastIndexOf('.') + 1), "a class", entity, false, !entity, false, false,
                false, false, List.of(attributes), List.of(), List.of());
    }

    private static AnnotationDeclaration query(String text) {
        return new AnnotationDeclaration(QUERY, Map.of("value", text), false);
    }

    private static RepositoryParameter param(String name, TypeSignature type, String bound) {
        return new RepositoryParameter(name, type, bound == null ? List.of() : List.of(new AnnotationDeclaration(PARAM, Map.of("value", bound), false)));
    }

    private static RepositoryMethod method(AnnotationDeclaration annotation, TypeSignature returnType, RepositoryParameter... parameters) {
        return new RepositoryMethod("find", returnType, List.of(parameters), List.of(annotation), MethodKind.ABSTRACT, REPOSITORY_NAME);
    }

    private static List<String> ids(RepositoryMethod method, ValidationMode mode) {
        RepositoryDeclaration declaration = RepositoryFixtures.declared(List.of(RepositoryFixtures.builtIn("CrudRepository", PERSON, STRING)), List.of(),
                ENTITIES, method);
        return RepositoryEngines.of(mode).repository().validate(declaration).violations().stream().map(ValidationViolation::ruleId)
                .filter(id -> id.startsWith("QRY-")).toList();
    }

    private static List<String> ids(String text, TypeSignature returnType, RepositoryParameter... parameters) {
        return ids(method(query(text), returnType, parameters), ValidationMode.ERROR);
    }

    @Test
    @DisplayName("Should accept the documented valid queries")
    void shouldAcceptValid() {
        assertThat(ids("WHERE name = :name", PEOPLE, param("name", STRING, "name"))).isEmpty();
        assertThat(ids("WHERE age > ?1", PEOPLE, param("age", INT, null))).isEmpty();
        assertThat(ids("DELETE FROM Person WHERE name = ?1", VOID, param("name", STRING, null))).isEmpty();
        assertThat(ids("DELETE FROM Person WHERE name = ?1", VOID, param("name", STRING, null))).isEmpty();
        assertThat(ids("FROM Person WHERE name = :name OR name = :name ORDER BY age DESC", PEOPLE, param("name", STRING, null))).isEmpty();
        assertThat(ids("UPDATE Person SET age = age + 1, name = name || 'x' WHERE id = :id", VOID, param("id", LONG, "id"))).isEmpty();
        assertThat(ids("WHERE address.city = :city AND age = age", PEOPLE, param("city", STRING, "city"))).isEmpty();
        assertThat(ids("WHERE age > ?1", PEOPLE, param("age", INT, null), param("limit", LIMIT, null))).isEmpty();
        assertThat(ids("WHERE name = ACTIVE AND UPPER(name) = :n", PEOPLE, param("n", STRING, "n"))).isEmpty();
    }

    @Test
    @DisplayName("Should report QRY-001 alone for malformed text")
    void shouldReportSyntax() {
        assertThat(ids("WHERE name =", PEOPLE, param("name", STRING, "name"))).containsExactly("QRY-001");
        assertThat(ids("FROM Person p WHERE p.age > 1", PEOPLE)).containsExactly("QRY-001");
    }

    @Test
    @DisplayName("Should apply the Jakarta Query grammar to every standard query, whatever the database")
    void shouldRejectUnsupportedCommands() {
        assertThat(ids("get @id", PEOPLE, param("id", STRING, "id"))).containsExactly("QRY-001");
        assertThat(ids("GET \"12\"", PEOPLE)).containsExactly("QRY-001");
        assertThat(ids("put @id", PEOPLE, param("id", STRING, "id"))).containsExactly("QRY-001");
        assertThat(ids("FROM Person WHERE name = :id", PEOPLE, param("id", STRING, "id"))).isEmpty();
    }

    @Test
    @DisplayName("Should report QRY-002 only when the queried entity is established as unknown")
    void shouldReportEntity() {
        assertThat(ids("DELETE FROM Missing WHERE name = ?1", VOID, param("name", STRING, null))).doesNotContain("QRY-001");
        assertThat(ids("FROM Person WHERE name = :name", PEOPLE, param("name", STRING, "name"))).isEmpty();
    }

    @Test
    @DisplayName("Should report QRY-003 for unknown attributes in every clause")
    void shouldReportUnknownAttributes() {
        assertThat(ids("WHERE price > :price", PEOPLE, param("price", DECIMAL, "price"))).containsExactly("QRY-003");
        assertThat(ids("SELECT cost FROM Person", PEOPLE)).contains("QRY-003");
        assertThat(ids("WHERE name = :n ORDER BY cost", PEOPLE, param("n", STRING, "n"))).containsExactly("QRY-003");
        assertThat(ids("UPDATE Person SET cost = 1 WHERE name = :n", VOID, param("n", STRING, "n"))).containsExactly("QRY-003");
        assertThat(ids("WHERE address.zip = :z", PEOPLE, param("z", STRING, "z"))).contains("QRY-003");
        assertThat(ids("WHERE LOWER(cost) = :n", PEOPLE, param("n", STRING, "n"))).contains("QRY-003");
    }

    @Test
    @DisplayName("Should report QRY-004 for mixed styles and invalid positional indices")
    void shouldReportBindingStyle() {
        assertThat(ids("WHERE name = :name AND age > ?1", PEOPLE, param("name", STRING, "name"), param("age", INT, null))).contains("QRY-004");
        assertThat(ids("WHERE age > ?0", PEOPLE, param("age", INT, null))).contains("QRY-004");
        assertThat(ids("WHERE age > ?2", PEOPLE, param("age", INT, null))).contains("QRY-004");
    }

    @Test
    @DisplayName("Should report QRY-005 for missing, unused and duplicate bindings")
    void shouldReportBindings() {
        assertThat(ids("WHERE name = :name", PEOPLE, param("name", STRING, "other"))).contains("QRY-005");
        assertThat(ids("WHERE name = :name", PEOPLE)).containsExactly("QRY-005");
        assertThat(ids("WHERE name = :name", PEOPLE, param("name", STRING, "name"), param("age", INT, "age"))).containsExactly("QRY-005");
        assertThat(ids("WHERE name = :name", PEOPLE, param("a", STRING, "name"), param("b", STRING, "name"))).contains("QRY-005");
    }

    @Test
    @DisplayName("Should not read unavailable Java names as bindings")
    void shouldIgnoreUnavailableNames() {
        assertThat(ids("WHERE name = :name", PEOPLE, param("arg0", STRING, null))).contains("QRY-005");
        assertThat(ids("WHERE name = ?1", PEOPLE, param("arg0", STRING, null))).isEmpty();
    }

    @Test
    @DisplayName("Should report QRY-006 for incompatible parameter and expression types")
    void shouldReportTypes() {
        assertThat(ids("WHERE age > :age", PEOPLE, param("age", STRING, "age"))).containsExactly("QRY-006");
        assertThat(ids("WHERE name = ?1", PEOPLE, param("name", INT, null))).containsExactly("QRY-006");
        assertThat(ids("WHERE age = name", PEOPLE)).containsExactly("QRY-006");
        assertThat(ids("WHERE age BETWEEN :a AND :b", PEOPLE, param("a", INT, "a"), param("b", STRING, "b"))).containsExactly("QRY-006");
        assertThat(ids("WHERE name IN :names", PEOPLE, param("names", NUMBERS, "names"))).containsExactly("QRY-006");
    }

    @Test
    @DisplayName("Should report QRY-007 for unsupported mutation returns")
    void shouldReportMutationReturn() {
        assertThat(ids("DELETE FROM Person WHERE name = ?1", PEOPLE, param("name", STRING, null))).containsExactly("QRY-007");
        assertThat(ids("UPDATE Person SET age = 1 WHERE name = ?1", STRING, param("name", STRING, null))).containsExactly("QRY-007");
        assertThat(ids("UPDATE Person SET age = 1 WHERE name = ?1", generic("java.util.concurrent.CompletionStage", TypeSignature.of(TypeDescriptor.of("java.lang.Void"))),
                param("name", STRING, null))).containsExactly("QRY-007");
    }

    @Test
    @DisplayName("Should report QRY-008 for a result the selection cannot produce")
    void shouldReportSelection() {
        assertThat(ids("SELECT COUNT(this) FROM Person", STRING)).containsExactly("QRY-008");
        assertThat(ids("SELECT COUNT(this) FROM Person", LONG)).isEmpty();
        assertThat(ids("SELECT age FROM Person", generic("java.util.List", STRING))).containsExactly("QRY-008");
        assertThat(ids("SELECT age FROM Person", generic("java.util.List", INT))).isEmpty();
        assertThat(ids("FROM Person", STRING)).containsExactly("QRY-008");
        assertThat(ids("SELECT age, name FROM Person", generic("java.util.List", TypeSignature.of(TypeDescriptor.of("com.acme.Summary"))))).isEmpty();
        assertThat(ids("SELECT age, name FROM Person", PEOPLE)).isEmpty();
    }

    @Test
    @DisplayName("Should report QRY-009 for @Param on special parameters or without a name")
    void shouldReportParam() {
        assertThat(ids("WHERE age > ?1", PEOPLE, param("age", INT, null), param("limit", LIMIT, "limit"))).containsExactly("QRY-009");
        assertThat(ids("WHERE age > :age", PEOPLE, param("age", INT, ""))).contains("QRY-009");
    }

    @Test
    @DisplayName("Should ignore native and unannotated queries and respect the validation modes")
    void shouldIgnoreAndRespectModes() {
        var provider = new AnnotationDeclaration("com.acme.NativeQuery", Map.of("value", "WHERE ???"), true);

        assertThat(ids(method(provider, PEOPLE), ValidationMode.ERROR)).isEmpty();
        assertThat(ids(new RepositoryMethod("find", PEOPLE, List.of(), List.of(), MethodKind.DEFAULT, REPOSITORY_NAME), ValidationMode.ERROR)).isEmpty();
        var invalid = method(query("WHERE price > ?1"), PEOPLE, param("price", DECIMAL, null));
        assertThat(ids(invalid, ValidationMode.ERROR)).containsExactly("QRY-003");
        assertThat(ids(invalid, ValidationMode.WARN)).containsExactly("QRY-003");
        assertThat(ids(invalid, ValidationMode.OFF)).isEmpty();
    }
}
