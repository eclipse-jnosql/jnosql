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
import org.eclipse.jnosql.mapping.validator.model.RepositoryMethod;
import org.eclipse.jnosql.mapping.validator.model.TypeDescriptor;
import org.eclipse.jnosql.mapping.validator.model.TypeSignature;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.ORDER;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.PERSON;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.STRING;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.annotation;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.custom;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.declared;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.generic;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.operation;

@DisplayName("Delete operation rules")
class DeletionRulesTest {

    private static final TypeSignature VOID = TypeSignature.primitive("void");
    private static final TypeSignature INT = TypeSignature.primitive("int");
    private static final TypeSignature LONG = TypeSignature.primitive("long");
    private static final TypeSignature UNKNOWN = TypeSignature.of(TypeDescriptor.unresolved("com.acme.Missing"));
    private static final TypeSignature LIMIT = TypeSignature.of(TypeDescriptor.of(LifecycleSignature.LIMIT));
    private static final TypeSignature PAGE_REQUEST = TypeSignature.of(TypeDescriptor.of(LifecycleSignature.PAGE_REQUEST));
    private static final TypeSignature ORDER_BY_NAME = generic(LifecycleSignature.ORDER, PERSON);
    private static final TypeSignature SORT = generic(LifecycleSignature.SORT, PERSON);
    private static final TypeSignature RESTRICTION = generic(LifecycleSignature.RESTRICTION, PERSON);
    private static final AnnotationDeclaration DELETE = annotation(OperationAnnotation.DELETE);

    private static List<String> ids(RepositoryDeclaration declaration) {
        return RepositoryEngines.of(ValidationMode.ERROR).repository().validate(declaration).violations().stream()
                .map(ValidationViolation::ruleId).toList();
    }

    private static RepositoryDeclaration builtIn(RepositoryMethod method) {
        return declared(List.of(RepositoryFixtures.builtIn("CrudRepository", PERSON, STRING)), List.of(), Map.of(), method);
    }

    private static RepositoryMethod delete(TypeSignature returnType, TypeSignature... parameters) {
        return operation("remove", returnType, List.of(parameters), DELETE);
    }

    private static TypeSignature list(TypeSignature element) {
        return generic("java.util.List", element);
    }

    @Test
    @DisplayName("Should accept lifecycle and parameter-based deletions, including zero-parameter and restriction signatures")
    void shouldAcceptValidDeletions() {
        var valid = List.of(delete(VOID, PERSON), delete(VOID, list(PERSON)), delete(VOID, PERSON.arrayOf()),
                delete(VOID, generic("java.lang.Iterable", PERSON)), delete(VOID, generic("java.util.Set", PERSON)),
                delete(VOID), delete(INT), delete(LONG), delete(VOID, STRING), delete(LONG, STRING),
                delete(INT, STRING, STRING), delete(VOID, RESTRICTION), delete(LONG, STRING, RESTRICTION),
                delete(TypeSignature.of(TypeDescriptor.of("java.lang.Long")), STRING),
                delete(TypeSignature.of(TypeDescriptor.of("java.lang.Integer")), STRING),
                delete(VOID, list(STRING)));

        valid.forEach(method -> {
            assertThat(ids(builtIn(method))).as(method.signature() + method.returnType().displayName()).isEmpty();
            assertThat(ids(custom(method, operation("add", VOID, List.of(PERSON), annotation(OperationAnnotation.INSERT)))))
                    .as(method.signature()).isEmpty();
        });
    }

    @Test
    @DisplayName("DEL-001: Should reject a malformed lifecycle deletion instead of treating it as parameter-based")
    void shouldRejectMalformedLifecycleDeletion() {
        assertThat(ids(builtIn(delete(VOID, PERSON, STRING)))).containsExactly("DEL-001");
        assertThat(ids(builtIn(delete(LONG, PERSON, STRING)))).containsExactly("DEL-001");
        assertThat(ids(builtIn(delete(VOID, PERSON, PERSON)))).containsExactly("DEL-001");
        assertThat(ids(builtIn(delete(VOID, list(PERSON), STRING)))).containsExactly("DEL-001");
        assertThat(ids(builtIn(delete(VOID, generic("java.util.Optional", PERSON))))).containsExactly("DEL-001");
        assertThat(ids(builtIn(delete(VOID, generic("java.util.stream.Stream", PERSON))))).containsExactly("DEL-001");
        assertThat(ids(builtIn(delete(VOID, PERSON.arrayOf().arrayOf())))).isEmpty();
    }

    @Test
    @DisplayName("DEL-002: Should reject a lifecycle deletion that does not return void")
    void shouldRejectLifecycleDeletionReturns() {
        assertThat(ids(builtIn(delete(PERSON, PERSON)))).containsExactly("DEL-002");
        assertThat(ids(builtIn(delete(INT, PERSON)))).containsExactly("DEL-002");
        assertThat(ids(builtIn(delete(LONG, list(PERSON))))).containsExactly("DEL-002");
        assertThat(ids(builtIn(delete(generic("java.util.concurrent.CompletionStage", PERSON), PERSON)))).containsExactly("DEL-002");
        assertThat(ids(builtIn(delete(UNKNOWN, PERSON)))).isEmpty();
        assertThat(ids(builtIn(delete(LONG, PERSON, STRING)))).containsExactly("DEL-001");
    }

    @Test
    @DisplayName("DEL-003: Should reject a parameter-based deletion that does not return void, int or long")
    void shouldRejectParameterDeletionReturns() {
        assertThat(ids(builtIn(delete(STRING, STRING)))).containsExactly("DEL-003");
        assertThat(ids(builtIn(delete(PERSON)))).containsExactly("DEL-003");
        assertThat(ids(builtIn(delete(TypeSignature.primitive("boolean"))))).containsExactly("DEL-003");
        assertThat(ids(builtIn(delete(list(PERSON), STRING)))).containsExactly("DEL-003");
        assertThat(ids(builtIn(delete(LONG.arrayOf(), STRING)))).containsExactly("DEL-003");
        assertThat(ids(builtIn(delete(generic("java.util.concurrent.CompletableFuture", TypeSignature.of(TypeDescriptor.of("java.lang.Long"))),
                STRING)))).containsExactly("DEL-003");
        assertThat(ids(builtIn(delete(UNKNOWN, STRING)))).isEmpty();
    }

    @Test
    @DisplayName("DEL-003: Should defer a deletion whose parameters are not resolved")
    void shouldDeferUnresolvedParameters() {
        assertThat(ids(builtIn(delete(STRING, UNKNOWN)))).isEmpty();
        assertThat(ids(builtIn(delete(PERSON, list(UNKNOWN))))).isEmpty();
    }

    @Test
    @DisplayName("DEL-004: Should reject pagination, ordering and limit parameters and modifiers, but allow a restriction")
    void shouldRejectModifiers() {
        assertThat(ids(builtIn(delete(VOID, STRING, LIMIT)))).containsExactly("DEL-004");
        assertThat(ids(builtIn(delete(LONG, STRING, ORDER_BY_NAME)))).containsExactly("DEL-004");
        assertThat(ids(builtIn(delete(LONG, STRING, SORT)))).containsExactly("DEL-004");
        assertThat(ids(builtIn(delete(LONG, STRING, PAGE_REQUEST)))).containsExactly("DEL-004");
        assertThat(ids(builtIn(delete(LONG, LIMIT)))).containsExactly("DEL-004");
        assertThat(ids(builtIn(delete(LONG, STRING, RESTRICTION, LIMIT)))).containsExactly("DEL-004");
        assertThat(ids(builtIn(delete(VOID, PERSON, LIMIT)))).containsExactly("DEL-004");
        assertThat(ids(builtIn(delete(VOID, PERSON, RESTRICTION)))).containsExactly("DEL-004");
        assertThat(ids(builtIn(operation("remove", VOID, List.of(STRING), DELETE, AnnotationDeclaration.of("jakarta.data.repository.OrderBy")))))
                .containsExactly("DEL-004");
        assertThat(ids(builtIn(operation("remove", VOID, List.of(), DELETE, AnnotationDeclaration.of("jakarta.data.repository.First")))))
                .containsExactly("DEL-004");
    }

    @Test
    @DisplayName("DEL-004: Should describe the problem and the corrective action")
    void shouldDescribeModifiers() {
        var violations = RepositoryEngines.of(ValidationMode.ERROR).repository().validate(builtIn(delete(LONG, STRING, LIMIT))).violations();

        assertThat(violations).hasSize(1);
        assertThat(violations.get(0).message()).isEqualTo("[JNoSQL DEL-004] Method remove(String, Limit) annotated with @Delete declares the"
                + " unsupported query modifiers Limit. Remove Limit; @Delete does not run a query with ordering, limits or pagination.");
    }

    @Test
    @DisplayName("Should resolve the primary entity of a parameter-based deletion and report a missing or ambiguous one")
    void shouldRequirePrimaryEntity() {
        var clear = delete(VOID);
        var insertPerson = operation("add", VOID, List.of(PERSON), annotation(OperationAnnotation.INSERT));
        var insertOrder = operation("add", VOID, List.of(ORDER), annotation(OperationAnnotation.INSERT));

        assertThat(ids(custom(clear))).containsExactly("CUR-001");
        assertThat(ids(custom(delete(LONG, STRING)))).containsExactly("CUR-001");
        assertThat(ids(custom(clear, insertPerson))).isEmpty();
        assertThat(ids(custom(clear, insertPerson, insertOrder))).containsExactly("CUR-001");
        assertThat(ids(custom(delete(VOID, ORDER), insertPerson))).isEmpty();
        assertThat(RepositoryEntities.of(custom(clear, insertPerson)).of(clear, Optional.empty()).entity())
                .isEqualTo(RepositoryFixtures.PERSON_NAME);
        assertThat(ids(builtIn(clear))).isEmpty();
    }

    @Test
    @DisplayName("Should not let deletions contribute a primary entity unless they delete entities")
    void shouldInferPrimaryFromLifecycleDeletion() {
        var remove = delete(VOID, PERSON);
        var clear = delete(VOID);

        assertThat(ids(custom(remove, clear))).isEmpty();
        assertThat(ids(custom(delete(VOID, PERSON), delete(VOID, ORDER), clear))).containsExactly("CUR-001");
        assertThat(ids(custom(delete(VOID, UNKNOWN), clear))).isEmpty();
    }

    @Test
    @DisplayName("Should not validate foreign providers and should honor the validation modes")
    void shouldHonorOwnershipAndModes() {
        var invalid = builtIn(delete(STRING, STRING));
        var foreign = new RepositoryDeclaration(RepositoryFixtures.REPOSITORY_NAME, "mongodb", invalid.interfaces(),
                invalid.annotations(), invalid.methods(), true, invalid.typeAnnotations(), List.of(), Map.of());

        assertThat(ids(foreign)).isEmpty();
        assertThat(RepositoryEngines.of(ValidationMode.OFF).repository().validate(invalid).isValid()).isTrue();
        assertThat(RepositoryEngines.of(ValidationMode.WARN).repository().validate(invalid).violations()).hasSize(1);
        assertThat(ids(invalid)).containsExactly("DEL-003");
    }
}
