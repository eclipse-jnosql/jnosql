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

import org.eclipse.jnosql.mapping.validator.model.AnnotationDeclaration;
import org.eclipse.jnosql.mapping.validator.model.MethodKind;
import org.eclipse.jnosql.mapping.validator.model.RepositoryMethod;
import org.eclipse.jnosql.mapping.validator.model.TypeDescriptor;
import org.eclipse.jnosql.mapping.validator.model.TypeSignature;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.REPOSITORY_NAME;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.VOID;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.abstractMethod;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.annotation;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.jnosql;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.method;

@DisplayName("RepositoryMethodClassifier")
class RepositoryMethodClassifierTest {

    private static RepositoryMethodKind classify(RepositoryMethod method) {
        return RepositoryMethodClassifier.classify(jnosql(method), method);
    }

    @ParameterizedTest
    @ValueSource(strings = {"jakarta.data.repository.CrudRepository", "jakarta.data.repository.BasicRepository",
            "jakarta.data.repository.DataRepository", "org.eclipse.jnosql.mapping.NoSQLRepository"})
    @DisplayName("Should classify inherited built-in operations as built-in, even when named like derived queries")
    void shouldClassifyBuiltIn(String declaringType) {
        assertThat(classify(method("findAll", MethodKind.ABSTRACT, declaringType))).isEqualTo(RepositoryMethodKind.BUILT_IN);
        assertThat(classify(method("deleteById", MethodKind.ABSTRACT, declaringType))).isEqualTo(RepositoryMethodKind.BUILT_IN);
    }

    @ParameterizedTest
    @EnumSource(value = MethodKind.class, names = {"DEFAULT", "STATIC", "PRIVATE"})
    @DisplayName("Should classify default, static and private helpers as implemented, never as derived queries")
    void shouldClassifyImplemented(MethodKind kind) {
        assertThat(classify(method("findHelper", kind, REPOSITORY_NAME, annotation(OperationAnnotation.QUERY))))
                .isEqualTo(RepositoryMethodKind.IMPLEMENTED);
    }

    @Test
    @DisplayName("Should classify the methods of Object")
    void shouldClassifyObjectMethods() {
        assertThat(classify(method("toString", MethodKind.ABSTRACT, "java.lang.Object"))).isEqualTo(RepositoryMethodKind.OBJECT_METHOD);
    }

    @Test
    @DisplayName("Should classify lifecycle, parameter-based and explicit query annotations")
    void shouldClassifyOperationAnnotations() {
        assertThat(classify(abstractMethod("add", annotation(OperationAnnotation.INSERT)))).isEqualTo(RepositoryMethodKind.LIFECYCLE);
        assertThat(classify(abstractMethod("store", annotation(OperationAnnotation.SAVE)))).isEqualTo(RepositoryMethodKind.LIFECYCLE);
        assertThat(classify(abstractMethod("change", annotation(OperationAnnotation.UPDATE)))).isEqualTo(RepositoryMethodKind.LIFECYCLE);
        assertThat(classify(abstractMethod("remove", annotation(OperationAnnotation.DELETE)))).isEqualTo(RepositoryMethodKind.LIFECYCLE);
        assertThat(classify(abstractMethod("people", annotation(OperationAnnotation.FIND)))).isEqualTo(RepositoryMethodKind.PARAMETER_BASED);
        assertThat(classify(abstractMethod("people", annotation(OperationAnnotation.QUERY)))).isEqualTo(RepositoryMethodKind.EXPLICIT_QUERY);
    }

    @Test
    @DisplayName("Should give explicit operation annotations precedence over the method name")
    void shouldPreferAnnotationOverName() {
        assertThat(classify(abstractMethod("findByName", annotation(OperationAnnotation.QUERY)))).isEqualTo(RepositoryMethodKind.EXPLICIT_QUERY);
        assertThat(classify(abstractMethod("deleteByName", annotation(OperationAnnotation.FIND)))).isEqualTo(RepositoryMethodKind.PARAMETER_BASED);
    }

    @Test
    @DisplayName("Should not treat modifiers as operation annotations")
    void shouldIgnoreModifiers() {
        var orderBy = AnnotationDeclaration.of("jakarta.data.repository.OrderBy");

        assertThat(classify(abstractMethod("findByName", orderBy))).isEqualTo(RepositoryMethodKind.QUERY_BY_METHOD_NAME);
        assertThat(classify(abstractMethod("people", orderBy))).isEqualTo(RepositoryMethodKind.UNKNOWN);
    }

    @ParameterizedTest
    @ValueSource(strings = {"findByName", "findAll", "deleteByAge", "countAll", "countByAge", "existsByName"})
    @DisplayName("Should classify supported prefixes as query by method name")
    void shouldClassifyDerivedQueries(String name) {
        assertThat(classify(abstractMethod(name))).isEqualTo(RepositoryMethodKind.QUERY_BY_METHOD_NAME);
    }

    @Test
    @DisplayName("Should classify provider-specific annotations before any other contract")
    void shouldClassifyProviderOperation() {
        var provider = new AnnotationDeclaration("org.acme.Cypher", Map.of(), true);

        assertThat(classify(abstractMethod("findByName", provider))).isEqualTo(RepositoryMethodKind.PROVIDER_OPERATION);
    }

    @Test
    @DisplayName("Should classify cursor pagination by its return type")
    void shouldClassifyCursorPagination() {
        var cursored = TypeSignature.parameterized(TypeDescriptor.of("jakarta.data.page.CursoredPage"), List.of(RepositoryFixtures.PERSON));
        var method = new RepositoryMethod("page", cursored, List.of(), List.of(), MethodKind.ABSTRACT, REPOSITORY_NAME);

        assertThat(classify(method)).isEqualTo(RepositoryMethodKind.CURSOR_PAGINATION);
    }

    @Test
    @DisplayName("Should not claim methods inherited from custom interfaces, but classify the unsupported ones as unknown")
    void shouldClassifyCustomAndUnknown() {
        assertThat(classify(method("helper", MethodKind.ABSTRACT, "com.acme.Custom"))).isEqualTo(RepositoryMethodKind.CUSTOM_REPOSITORY);
        assertThat(classify(new RepositoryMethod("helper", VOID, List.of(), List.of(), MethodKind.ABSTRACT, REPOSITORY_NAME)))
                .isEqualTo(RepositoryMethodKind.UNKNOWN);
    }
}
