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
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.LONG;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.ORDER;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.ORDER_NAME;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.PERSON;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.PERSON_NAME;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.STRING;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.SUMMARY;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.SUMMARY_NAME;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.annotation;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.base;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.custom;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.declared;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.generic;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.operation;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.variable;

@DisplayName("Custom repository rules and entity inference")
class CustomRepositoryRulesTest {

    private static final TypeSignature LONG_PRIMITIVE = TypeSignature.primitive("long");
    private static final TypeSignature VOID = TypeSignature.primitive("void");
    private static final AnnotationDeclaration INSERT = annotation(OperationAnnotation.INSERT);

    private static List<String> ids(RepositoryDeclaration declaration) {
        return RepositoryEngines.of(ValidationMode.ERROR).repository().validate(declaration).violations().stream()
                .map(ValidationViolation::ruleId).toList();
    }

    private static TypeSignature list(TypeSignature element) {
        return generic("java.util.List", element);
    }

    private static AnnotationDeclaration find(String entity) {
        return new AnnotationDeclaration("jakarta.data.repository.Find", Map.of("value", entity));
    }

    @Test
    @DisplayName("Should infer the primary entity from an unambiguous lifecycle method, including batch parameters")
    void shouldInferPrimaryFromLifecycle() {
        assertThat(RepositoryEntities.of(custom(operation("add", VOID, List.of(PERSON), INSERT))).primary())
                .isEqualTo(EntityResolution.resolved(PERSON_NAME, "primary entity"));
        assertThat(RepositoryEntities.of(custom(operation("addAll", VOID, List.of(list(PERSON)), INSERT),
                operation("remove", VOID, List.of(PERSON.arrayOf()), annotation(OperationAnnotation.DELETE)))).primary().entity())
                .isEqualTo(PERSON_NAME);
        assertThat(ids(custom(operation("add", VOID, List.of(PERSON), INSERT), operation("countByName", LONG_PRIMITIVE, List.of(STRING))))).isEmpty();
    }

    @Test
    @DisplayName("CUR-001: Should reject operations that need a primary entity when it is missing or ambiguous")
    void shouldRejectMissingPrimary() {
        var count = operation("countByName", LONG_PRIMITIVE, List.of(STRING));
        var ambiguous = custom(operation("add", VOID, List.of(PERSON), INSERT), operation("addOrder", VOID, List.of(ORDER), INSERT), count);

        assertThat(ids(custom(count))).containsExactly("CUR-001");
        assertThat(ids(ambiguous)).containsExactly("CUR-001");
        assertThat(RepositoryEngines.of(ValidationMode.ERROR).repository().validate(ambiguous).messages().get(0))
                .contains("several entities: " + PERSON_NAME + " and " + ORDER_NAME);
    }

    @Test
    @DisplayName("Should allow a custom repository to manage several entities")
    void shouldAllowMultipleEntities() {
        var declaration = custom(operation("add", VOID, List.of(PERSON), INSERT), operation("addOrder", VOID, List.of(ORDER), INSERT),
                operation("findByName", list(PERSON), List.of(STRING)), operation("findByCode", ORDER, List.of(STRING)));

        assertThat(ids(declaration)).isEmpty();
    }

    @Test
    @DisplayName("Should not treat scalar or projection return types as entities")
    void shouldNotTreatProjectionsAsEntities() {
        var projection = operation("findByName", list(SUMMARY), List.of(STRING));

        assertThat(ids(custom(projection))).containsExactly("CUR-001");
        assertThat(ids(custom(projection, operation("add", VOID, List.of(PERSON), INSERT)))).isEmpty();
        assertThat(RepositoryEntities.of(custom(projection, operation("add", VOID, List.of(PERSON), INSERT))).of(projection, Optional.empty())
                .entity()).isEqualTo(PERSON_NAME);
    }

    @Test
    @DisplayName("LIF-002 owns lifecycle parameters that are not entities, so CUR-002 does not repeat it, and unresolved ones are deferred")
    void shouldRejectInvalidLifecycleEntity() {
        var unknown = TypeSignature.of(TypeDescriptor.unresolved("com.acme.Missing"));

        assertThat(ids(custom(operation("add", VOID, List.of(STRING), INSERT)))).containsExactly("LIF-002");
        assertThat(ids(custom(operation("add", VOID, List.of(list(SUMMARY)), INSERT)))).containsExactly("LIF-002");
        assertThat(ids(custom(operation("add", VOID, List.of(unknown), INSERT)))).isEmpty();
        assertThat(ids(custom(operation("add", VOID, List.of(variable("T")), INSERT)))).isEmpty();
    }

    @Test
    @DisplayName("Should use an explicit entity of @Find and reject invalid or contradictory declarations")
    void shouldHandleExplicitFindEntity() {
        assertThat(ids(custom(operation("count", LONG_PRIMITIVE, List.of(STRING), find(PERSON_NAME))))).isEmpty();
        assertThat(ids(custom(operation("count", LONG_PRIMITIVE, List.of(STRING), find(PERSON_NAME + ".class"))))).isEmpty();
        assertThat(ids(custom(operation("count", LONG_PRIMITIVE, List.of(STRING), find(SUMMARY_NAME))))).containsExactly("CUR-002");
        assertThat(ids(custom(operation("people", list(ORDER), List.of(STRING), find(PERSON_NAME))))).containsExactly("CUR-002");
        assertThat(ids(custom(operation("people", list(PERSON), List.of(STRING), find(PERSON_NAME))))).isEmpty();
        assertThat(ids(custom(operation("count", LONG_PRIMITIVE, List.of(STRING), find("com.acme.Missing"))))).isEmpty();
    }

    @Test
    @DisplayName("Should prepare the entity resolution for an explicit query source without parsing queries")
    void shouldAcceptExplicitQuerySource() {
        var query = operation("people", list(SUMMARY), List.of(), annotation(OperationAnnotation.QUERY));
        var entities = RepositoryEntities.of(custom(query));

        assertThat(entities.of(query, Optional.empty()).status()).isEqualTo(EntityResolution.Status.NOT_REQUIRED);
        assertThat(entities.of(query, Optional.of(PERSON_NAME)).entity()).isEqualTo(PERSON_NAME);
        assertThat(entities.of(query, Optional.of(SUMMARY_NAME)).status()).isEqualTo(EntityResolution.Status.INVALID);
        assertThat(ids(custom(query))).isEmpty();
    }

    @Test
    @DisplayName("Should resolve the primary entity of a built-in repository for derived operations and leave built-ins alone")
    void shouldUseBuiltInPrimaryEntity() {
        var crud = List.of(RepositoryFixtures.builtIn("CrudRepository", PERSON, LONG));
        var count = operation("countByName", LONG_PRIMITIVE, List.of(STRING));

        assertThat(RepositoryEntities.of(declared(crud, List.of(), Map.of(), count)).of(count, Optional.empty()).entity()).isEqualTo(PERSON_NAME);
        assertThat(ids(declared(crud, List.of(), Map.of(), count))).isEmpty();
    }

    @Test
    @DisplayName("CUR-003: Should reject methods inherited from a generic interface extended without type arguments")
    void shouldRejectRawInheritedContract() {
        var generic = base("com.acme.Base", List.of("T"));
        var inherited = new RepositoryMethod("add", VOID, List.of(new RepositoryParameter("value", variable("T"), List.of())),
                List.of(INSERT), MethodKind.ABSTRACT, "com.acme.Base");
        var raw = TypeSignature.of(TypeDescriptor.of("com.acme.Base"));
        var parameterized = generic("com.acme.Base", PERSON);

        assertThat(ids(declared(List.of(raw), List.of(generic), Map.of(), inherited))).containsExactly("CUR-003");
        assertThat(ids(declared(List.of(parameterized), List.of(generic), Map.of(), inherited))).isEmpty();
        assertThat(ids(declared(List.of(raw), List.of(), Map.of(), inherited))).isEmpty();
    }

    @Test
    @DisplayName("Should resolve inherited lifecycle contracts through type substitution")
    void shouldSubstituteInheritedLifecycle() {
        var generic = base("com.acme.Base", List.of("T"));
        var inherited = new RepositoryMethod("add", VOID, List.of(new RepositoryParameter("value", variable("T"), List.of())),
                List.of(INSERT), MethodKind.ABSTRACT, "com.acme.Base");

        assertThat(ids(declared(List.of(generic("com.acme.Base", STRING)), List.of(generic), Map.of(), inherited))).containsExactly("LIF-002");
        assertThat(RepositoryEntities.of(declared(List.of(generic("com.acme.Base", PERSON)), List.of(generic), Map.of(), inherited)).primary().entity())
                .isEqualTo(PERSON_NAME);
    }

    @Test
    @DisplayName("Should not validate foreign providers and should honor the validation modes")
    void shouldHonorOwnershipAndModes() {
        var invalid = operation("add", VOID, List.of(STRING), INSERT);
        var foreign = new RepositoryDeclaration(RepositoryFixtures.REPOSITORY_NAME, "mongodb", List.of(),
                List.of(AnnotationDeclaration.of(RepositoryOwnershipResolver.REPOSITORY)), List.of(invalid), true, RepositoryFixtures.TYPES,
                List.of(), Map.of());

        assertThat(ids(foreign)).isEmpty();
        assertThat(RepositoryEngines.of(ValidationMode.OFF).repository().validate(custom(invalid)).isValid()).isTrue();
        assertThat(RepositoryEngines.of(ValidationMode.WARN).repository().validate(custom(invalid)).violations()).hasSize(1);
    }
}
