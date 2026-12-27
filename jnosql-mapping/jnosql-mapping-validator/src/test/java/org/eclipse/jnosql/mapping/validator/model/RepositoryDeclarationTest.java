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
package org.eclipse.jnosql.mapping.validator.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Repository declaration models")
class RepositoryDeclarationTest {

    private static final String REPOSITORY = "jakarta.data.repository.Repository";
    private static final String PARAM = "jakarta.data.repository.Param";
    private static final String QUERY = "jakarta.data.repository.Query";

    private static final TypeSignature STRING = TypeSignature.of(TypeDescriptor.of("java.lang.String"));
    private static final TypeSignature PERSON = TypeSignature.of(TypeDescriptor.of("com.acme.Person"));
    private static final TypeSignature PEOPLE = TypeSignature.parameterized(TypeDescriptor.of("java.util.List"), List.of(PERSON));
    private static final TypeSignature CRUD = TypeSignature.parameterized(TypeDescriptor.of("jakarta.data.repository.CrudRepository"),
            List.of(PERSON, STRING));

    private static RepositoryMethod findPeople() {
        var param = new RepositoryParameter("name", STRING, List.of(new AnnotationDeclaration(PARAM, Map.of("value", "name"))));
        var query = new AnnotationDeclaration(QUERY, Map.of("value", "WHERE name = :name"));
        return new RepositoryMethod("findPeople", PEOPLE, List.of(param), List.of(query), MethodKind.ABSTRACT, "com.acme.PersonRepository");
    }

    @Test
    @DisplayName("Should describe a repository with its interfaces, annotations and methods")
    void shouldDescribeRepository() {
        var repository = new RepositoryDeclaration("com.acme.PersonRepository", "mongodb", List.of(CRUD),
                List.of(new AnnotationDeclaration(REPOSITORY, Map.of("provider", "mongodb"))), List.of(findPeople()), true, Map.of(), List.of(), Map.of());

        assertThat(repository.simpleName()).isEqualTo("PersonRepository");
        assertThat(repository.hasProvider()).isTrue();
        assertThat(repository.interfaces().get(0).arguments()).containsExactly(PERSON, STRING);
        assertThat(repository.annotation(REPOSITORY)).hasValueSatisfying(a -> assertThat(a.value("provider")).contains("mongodb"));
        assertThat(repository.annotation(QUERY)).isEmpty();
        assertThat(repository.methods()).hasSize(1);
    }

    @Test
    @DisplayName("Should accept a repository that does not select a provider")
    void shouldAcceptAnyProvider() {
        var repository = new RepositoryDeclaration("com.acme.PersonRepository", "", List.of(), List.of(), List.of(), true, Map.of(), List.of(), Map.of());

        assertThat(repository.hasProvider()).isFalse();
    }

    @Test
    @DisplayName("Should expose a method with its parameters, annotations and signature")
    void shouldDescribeMethod() {
        var method = findPeople();

        assertThat(method.signature()).isEqualTo("findPeople(String)");
        assertThat(method.returnType().displayName()).isEqualTo("List<Person>");
        assertThat(method.annotation(QUERY)).hasValueSatisfying(a -> assertThat(a.value("value")).contains("WHERE name = :name"));
        assertThat(method.parameters().get(0).annotation(PARAM)).isPresent();
        assertThat(method.parameters().get(0).annotation(QUERY)).isEmpty();
        assertThat(method.kind()).isEqualTo(MethodKind.ABSTRACT);
    }

    @Test
    @DisplayName("Should render array and primitive parameters in the signature")
    void shouldRenderSignature() {
        var method = new RepositoryMethod("findByAges", PEOPLE,
                List.of(new RepositoryParameter("ages", TypeSignature.primitive("int").arrayOf(), List.of()),
                        new RepositoryParameter("limit", TypeSignature.primitive("long"), List.of())),
                List.of(), MethodKind.DEFAULT, "com.acme.PersonRepository");

        assertThat(method.signature()).isEqualTo("findByAges(int[], long)");
        assertThat(method.kind()).isEqualTo(MethodKind.DEFAULT);
    }

    @Test
    @DisplayName("Should order annotation values deterministically and keep them unmodifiable")
    void shouldOrderAnnotationValues() {
        var annotation = new AnnotationDeclaration(QUERY, Map.of("z", "1", "a", "2", "m", "3"));

        assertThat(annotation.values().keySet()).containsExactly("a", "m", "z");
        assertThatThrownBy(() -> annotation.values().put("x", "y")).isInstanceOf(UnsupportedOperationException.class);
        assertThat(AnnotationDeclaration.of(QUERY).values()).isEmpty();
    }

    @Test
    @DisplayName("Should copy collections and reject invalid declarations")
    void shouldBeImmutableAndValidated() {
        var methods = new java.util.ArrayList<>(List.of(findPeople()));
        var repository = new RepositoryDeclaration("com.acme.PersonRepository", "", List.of(), List.of(), methods, true, Map.of(), List.of(), Map.of());
        methods.clear();

        assertThat(repository.methods()).hasSize(1);
        assertThatThrownBy(() -> repository.methods().clear()).isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> new RepositoryDeclaration(" ", "", List.of(), List.of(), List.of(), true, Map.of(), List.of(), Map.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RepositoryMethod("", PEOPLE, List.of(), List.of(), MethodKind.ABSTRACT, "x"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RepositoryParameter("name", null, List.of())).isInstanceOf(NullPointerException.class);
    }
}
