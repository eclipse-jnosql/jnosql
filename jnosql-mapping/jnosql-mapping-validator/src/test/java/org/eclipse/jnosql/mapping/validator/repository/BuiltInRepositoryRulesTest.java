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
import org.eclipse.jnosql.mapping.validator.model.RepositoryDeclaration;
import org.eclipse.jnosql.mapping.validator.model.TypeDescriptor;
import org.eclipse.jnosql.mapping.validator.model.TypeSignature;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.LONG;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.ORDER;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.ORDER_NAME;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.PERSON;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.PERSON_NAME;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.STRING;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.SUMMARY;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.annotation;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.base;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.builtIn;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.declared;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.entity;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.operation;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.variable;

@DisplayName("Built-in repository rules")
class BuiltInRepositoryRulesTest {

    private static final Map<String, org.eclipse.jnosql.mapping.validator.model.EntityDeclaration> ENTITIES =
            Map.of(PERSON_NAME, entity(PERSON_NAME, TypeDescriptor.of("java.lang.Long")));

    private static List<String> ids(RepositoryDeclaration declaration) {
        return RepositoryEngines.of(ValidationMode.ERROR).repository().validate(declaration).violations().stream()
                .map(ValidationViolation::ruleId).toList();
    }

    private static List<TypeSignature> crud(TypeSignature entity, TypeSignature key) {
        return List.of(builtIn("CrudRepository", entity, key));
    }

    @Test
    @DisplayName("Should accept valid built-in repositories, including the specialized NoSQLRepository")
    void shouldAcceptValid() {
        var noSql = TypeSignature.parameterized(TypeDescriptor.of("org.eclipse.jnosql.mapping.NoSQLRepository"), List.of(PERSON, LONG));

        assertThat(ids(declared(crud(PERSON, LONG), List.of(), ENTITIES))).isEmpty();
        assertThat(ids(declared(List.of(noSql, builtIn("BasicRepository", PERSON, LONG)), List.of(), ENTITIES))).isEmpty();
        assertThat(ids(declared(List.of(builtIn("DataRepository", PERSON, LONG)), List.of(), ENTITIES))).isEmpty();
    }

    @Test
    @DisplayName("BIR-001: Should reject raw built-in interfaces and arguments that are not entities")
    void shouldRejectInvalidEntityArgument() {
        var raw = TypeSignature.of(TypeDescriptor.of("jakarta.data.repository.CrudRepository"));

        assertThat(ids(declared(List.of(raw), List.of(), Map.of()))).containsExactly("BIR-001");
        assertThat(ids(declared(crud(SUMMARY, LONG), List.of(), Map.of()))).containsExactly("BIR-001");
        assertThat(ids(declared(crud(TypeSignature.primitive("int"), LONG), List.of(), Map.of()))).containsExactly("BIR-001");
    }

    @Test
    @DisplayName("BIR-001: Should defer unresolved entity arguments")
    void shouldDeferUnresolvedEntity() {
        assertThat(ids(declared(crud(variable("T"), LONG), List.of(), Map.of()))).isEmpty();
        assertThat(ids(declared(crud(TypeSignature.of(TypeDescriptor.unresolved("com.acme.Missing")), LONG), List.of(), Map.of()))).isEmpty();
    }

    @Test
    @DisplayName("BIR-002: Should reject a key that differs from the effective identifier, including Object")
    void shouldRejectIdentifierMismatch() {
        var object = TypeSignature.of(TypeDescriptor.of("java.lang.Object"));

        var violations = RepositoryEngines.of(ValidationMode.ERROR).repository()
                .validate(declared(crud(PERSON, STRING), List.of(), ENTITIES)).violations();

        assertThat(violations).singleElement().satisfies(violation -> {
            assertThat(violation.ruleId()).isEqualTo("BIR-002");
            assertThat(violation.message()).contains("String as the key of Person", "effective identifier id0 is Long");
        });
        assertThat(ids(declared(crud(PERSON, object), List.of(), ENTITIES))).containsExactly("BIR-002");
    }

    @Test
    @DisplayName("BIR-002: Should treat primitive and wrapper identifiers as equivalent and defer unknown facts")
    void shouldAcceptEquivalentOrUnknownIdentifiers() {
        var primitive = Map.of(PERSON_NAME, entity(PERSON_NAME, TypeSignature.primitive("long").type()));
        var twoIds = Map.of(PERSON_NAME, entity(PERSON_NAME, TypeDescriptor.of("java.lang.Long"), TypeDescriptor.of("java.lang.String")));
        var noId = Map.of(PERSON_NAME, entity(PERSON_NAME));

        assertThat(ids(declared(crud(PERSON, LONG), List.of(), primitive))).isEmpty();
        assertThat(ids(declared(crud(PERSON, variable("K")), List.of(), ENTITIES))).isEmpty();
        assertThat(ids(declared(crud(PERSON, STRING), List.of(), twoIds))).isEmpty();
        assertThat(ids(declared(crud(PERSON, STRING), List.of(), noId))).isEmpty();
        assertThat(ids(declared(crud(PERSON, STRING), List.of(), Map.of()))).isEmpty();
    }

    @Test
    @DisplayName("Should resolve entity and key through indirect inheritance with type substitution")
    void shouldResolveIndirectInheritance() {
        var base = base("com.acme.Base", List.of("E", "K"), builtIn("CrudRepository", variable("E"), variable("K")));
        var middle = base("com.acme.Middle", List.of("E"), TypeSignature.parameterized(TypeDescriptor.of("com.acme.Base"), List.of(variable("E"), STRING)));
        var direct = TypeSignature.parameterized(TypeDescriptor.of("com.acme.Base"), List.of(PERSON, LONG));
        var viaMiddle = TypeSignature.parameterized(TypeDescriptor.of("com.acme.Middle"), List.of(PERSON));

        assertThat(ids(declared(List.of(direct), List.of(base), ENTITIES))).isEmpty();
        assertThat(ids(declared(List.of(viaMiddle), List.of(base, middle), ENTITIES))).containsExactly("BIR-002");
    }

    @Test
    @DisplayName("Should defer raw or unresolved generic parents instead of guessing")
    void shouldDeferRawParents() {
        var base = base("com.acme.Base", List.of("E", "K"), builtIn("CrudRepository", variable("E"), variable("K")));
        var raw = TypeSignature.of(TypeDescriptor.of("com.acme.Base"));
        var unknown = TypeSignature.of(TypeDescriptor.of("com.acme.Unknown"));

        assertThat(ids(declared(List.of(raw), List.of(base), ENTITIES))).isEmpty();
        assertThat(ids(declared(List.of(unknown), List.of(), ENTITIES))).isEmpty();
    }

    @Test
    @DisplayName("BIR-003: Should reject built-in interfaces inherited with conflicting entity or key types")
    void shouldRejectConflictingInheritance() {
        var conflictingEntity = List.of(builtIn("CrudRepository", PERSON, LONG), builtIn("BasicRepository", ORDER, LONG));
        var conflictingKey = List.of(builtIn("CrudRepository", PERSON, LONG), builtIn("BasicRepository", PERSON, STRING));
        var entities = Map.of(PERSON_NAME, entity(PERSON_NAME, TypeDescriptor.of("java.lang.Long")),
                ORDER_NAME, entity(ORDER_NAME, TypeDescriptor.of("java.lang.Long")));

        assertThat(ids(declared(conflictingEntity, List.of(), entities))).containsExactly("BIR-003");
        assertThat(ids(declared(conflictingKey, List.of(), entities))).contains("BIR-003");
    }

    @Test
    @DisplayName("BIR-004: Should reject a built-in operation redeclared with a different operation annotation")
    void shouldRejectIncompatibleOverride() {
        var findAll = operation("findAll", TypeSignature.of(TypeDescriptor.of("java.util.List")), List.of(), annotation(OperationAnnotation.QUERY));
        var save = operation("save", PERSON, List.of(PERSON), annotation(OperationAnnotation.INSERT));
        var naturalSave = operation("save", PERSON, List.of(PERSON), annotation(OperationAnnotation.SAVE));
        var plain = operation("findById", PERSON, List.of(LONG));

        assertThat(ids(declared(crud(PERSON, LONG), List.of(), ENTITIES, findAll, save))).containsExactly("BIR-004", "BIR-004");
        assertThat(ids(declared(crud(PERSON, LONG), List.of(), ENTITIES, naturalSave, plain))).isEmpty();
        assertThat(ids(declared(List.of(), List.of(), ENTITIES, findAll))).doesNotContain("BIR-004");
    }

    @Test
    @DisplayName("BIR-004: Should treat an overload with other parameter types as a new operation")
    void shouldAllowOverloads() {
        var byName = operation("findById", PERSON, List.of(STRING), annotation(OperationAnnotation.FIND));
        var byKey = operation("findById", PERSON, List.of(LONG), annotation(OperationAnnotation.FIND));

        assertThat(ids(declared(crud(PERSON, LONG), List.of(), ENTITIES, byName))).doesNotContain("BIR-004");
        assertThat(ids(declared(crud(PERSON, LONG), List.of(), ENTITIES, byKey))).contains("BIR-004");
    }

    @Test
    @DisplayName("Should not validate foreign providers and should honor the validation modes")
    void shouldHonorOwnershipAndModes() {
        var foreign = new RepositoryDeclaration(RepositoryFixtures.REPOSITORY_NAME, "mongodb", crud(PERSON, STRING),
                List.of(AnnotationDeclaration.of(RepositoryOwnershipResolver.REPOSITORY)), List.of(), true, RepositoryFixtures.TYPES, List.of(), ENTITIES);
        var invalid = declared(crud(PERSON, STRING), List.of(), ENTITIES);

        assertThat(ids(foreign)).isEmpty();
        assertThat(RepositoryEngines.of(ValidationMode.OFF).repository().validate(invalid).isValid()).isTrue();
        assertThat(RepositoryEngines.of(ValidationMode.WARN).repository().validate(invalid).violations()).hasSize(1);
    }
}
