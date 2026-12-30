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
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.JNOSQL_PERSON;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.PERSON;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.STRING;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.abstractMethod;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.annotation;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.crud;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.inherited;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.jnosql;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.method;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.repository;

@DisplayName("Repository validation rules")
class RepositoryValidationRulesTest {

    private static final TypeSignature INTEGER = TypeSignature.of(TypeDescriptor.of("java.lang.Integer"));

    private static List<String> ids(RepositoryDeclaration declaration) {
        return RepositoryEngines.of(ValidationMode.ERROR).repository().validate(declaration).violations().stream()
                .map(ValidationViolation::ruleId).toList();
    }

    @Test
    @DisplayName("Should accept a valid repository with built-in, derived, annotated and implemented methods")
    void shouldAcceptValidRepository() {
        var declaration = jnosql(RepositoryFixtures.operation("findByName", RepositoryFixtures.generic("java.util.List", PERSON), List.of(RepositoryFixtures.STRING)),
                abstractMethod("people", annotation(OperationAnnotation.QUERY)),
                RepositoryFixtures.operation("add", PERSON, List.of(PERSON), annotation(OperationAnnotation.INSERT)),
                method("helper", MethodKind.DEFAULT, RepositoryFixtures.REPOSITORY_NAME),
                method("findAll", MethodKind.ABSTRACT, "jakarta.data.repository.CrudRepository"),
                method("secret", MethodKind.PRIVATE, RepositoryFixtures.REPOSITORY_NAME),
                method("create", MethodKind.STATIC, RepositoryFixtures.REPOSITORY_NAME));

        assertThat(ids(declaration)).isEmpty();
    }

    @Test
    @DisplayName("REP-001: Should reject a JNoSQL declaration that is not an interface")
    void shouldRejectNonInterface() {
        var declaration = repository("Eclipse_JNoSQL", false, List.of(), Map.of());

        var violations = RepositoryEngines.of(ValidationMode.ERROR).repository().validate(declaration).violations();

        assertThat(violations).hasSize(1);
        assertThat(violations.get(0).message()).isEqualTo("[JNoSQL REP-001] Repository PersonRepository is not an interface,"
                + " so it cannot be implemented as a repository. Declare PersonRepository as an interface.");
    }

    @Test
    @DisplayName("REP-002: Should reject multiple operation annotations and name the conflicting ones")
    void shouldRejectConflictingOperations() {
        var declaration = jnosql(abstractMethod("findByName", annotation(OperationAnnotation.FIND), annotation(OperationAnnotation.QUERY)),
                RepositoryFixtures.operation("people", RepositoryFixtures.generic("java.util.List", RepositoryFixtures.PERSON), List.of(),
                        annotation(OperationAnnotation.FIND), new AnnotationDeclaration("jakarta.data.repository.OrderBy", java.util.Map.of("value", "name"))));

        var violations = RepositoryEngines.of(ValidationMode.ERROR).repository().validate(declaration).violations();

        assertThat(violations).singleElement().satisfies(violation -> {
            assertThat(violation.ruleId()).isEqualTo("REP-002");
            assertThat(violation.member()).isEqualTo("findByName()");
            assertThat(violation.description()).contains("@Query, @Find");
        });
    }

    @Test
    @DisplayName("REP-003: Should reject abstract methods without an operation, even when the entity is unresolved")
    void shouldRejectUnsupportedAbstractMethod() {
        var unresolved = repository("Eclipse_JNoSQL", true, List.of(), Map.of(), abstractMethod("process"));

        assertThat(ids(jnosql(abstractMethod("process")))).containsExactly("REP-003");
        assertThat(ids(unresolved)).containsExactly("REP-003");
    }

    @Test
    @DisplayName("REP-004: Should reject inherited methods whose operation or return type conflict")
    void shouldRejectConflictingInheritedContracts() {
        var byOperation = jnosql(inherited("people", "com.acme.A", STRING, annotation(OperationAnnotation.FIND)),
                inherited("people", "com.acme.B", STRING, annotation(OperationAnnotation.QUERY)));
        var byReturnType = jnosql(inherited("findByName", "com.acme.A", STRING), inherited("findByName", "com.acme.B", INTEGER));

        assertThat(ids(byOperation)).containsExactly("REP-004");
        assertThat(ids(byReturnType)).containsExactly("REP-004");
    }

    @Test
    @DisplayName("REP-004: Should not group inherited overloads whose parameter types only share a simple name")
    void shouldTellOverloadsApart() {
        var utilDate = TypeSignature.of(TypeDescriptor.of("java.util.Date"));
        var sqlDate = TypeSignature.of(TypeDescriptor.of("java.sql.Date"));
        var first = new RepositoryMethod("lookup", STRING, List.of(new RepositoryParameter("value", utilDate, List.of())),
                List.of(annotation(OperationAnnotation.FIND)), MethodKind.ABSTRACT, "com.acme.A");
        var second = new RepositoryMethod("lookup", STRING, List.of(new RepositoryParameter("value", sqlDate, List.of())),
                List.of(annotation(OperationAnnotation.QUERY)), MethodKind.ABSTRACT, "com.acme.B");

        assertThat(ids(jnosql(first, second))).doesNotContain("REP-004");
    }

    @Test
    @DisplayName("REP-004: Should not report redeclared, unresolved or agreeing inherited methods")
    void shouldAcceptDeterminableAgreement() {
        var unresolvedType = TypeSignature.of(TypeDescriptor.unresolved("T"));
        var redeclared = jnosql(inherited("findByName", "com.acme.A", STRING), inherited("findByName", "com.acme.B", INTEGER),
                inherited("findByName", RepositoryFixtures.REPOSITORY_NAME, STRING));
        var unresolved = jnosql(inherited("findByName", "com.acme.A", STRING), inherited("findByName", "com.acme.B", unresolvedType));
        var agreeing = jnosql(inherited("people", "com.acme.A", STRING, annotation(OperationAnnotation.QUERY)),
                inherited("people", "com.acme.B", STRING, annotation(OperationAnnotation.QUERY)));

        assertThat(ids(redeclared)).isEmpty();
        assertThat(ids(unresolved)).isEmpty();
        assertThat(ids(agreeing)).isEmpty();
    }

    @Test
    @DisplayName("Should not validate foreign, Jakarta Persistence or undetermined repositories")
    void shouldIgnoreNotOwnedRepositories() {
        var invalid = abstractMethod("process");
        var jpa = Map.of(RepositoryFixtures.PERSON_NAME, List.of(AnnotationDeclaration.of("jakarta.persistence.Entity")));

        assertThat(ids(repository("mongodb", false, List.of(crud(PERSON)), JNOSQL_PERSON, invalid))).isEmpty();
        assertThat(ids(repository("", false, List.of(crud(PERSON)), jpa, invalid))).isEmpty();
        assertThat(ids(repository("", false, List.of(crud(PERSON)), Map.of(), invalid))).isEmpty();
    }

    @Test
    @DisplayName("Should validate repositories that accept any provider when the entity is a Jakarta NoSQL entity")
    void shouldValidateAutomaticProvider() {
        assertThat(ids(repository("", true, List.of(crud(PERSON)), JNOSQL_PERSON, abstractMethod("process")))).containsExactly("REP-003");
    }

    @Test
    @DisplayName("Should aggregate independent violations in a deterministic order")
    void shouldAggregateDeterministically() {
        var declaration = repository("Eclipse_JNoSQL", false, List.of(crud(PERSON)), JNOSQL_PERSON, abstractMethod("process"),
                abstractMethod("findByName", annotation(OperationAnnotation.FIND), annotation(OperationAnnotation.SAVE)));

        assertThat(ids(declaration)).containsExactly("REP-001", "REP-002", "REP-003");
    }

    @Test
    @DisplayName("Should skip the rules in OFF mode and keep reporting in WARN mode")
    void shouldHonorValidationModes() {
        var declaration = jnosql(abstractMethod("process"));

        assertThat(RepositoryEngines.of(ValidationMode.OFF).repository().validate(declaration).isValid()).isTrue();
        assertThat(RepositoryEngines.of(ValidationMode.WARN).repository().validate(declaration).violations()).hasSize(1);
        assertThat(RepositoryEngines.of(ValidationMode.ERROR).repository().validate(declaration).violations()).hasSize(1);
    }
}
