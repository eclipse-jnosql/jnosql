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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.ORDER;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.PERSON;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.STRING;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.SUMMARY;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.annotation;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.crud;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.custom;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.declared;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.generic;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.operation;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.variable;

@DisplayName("Lifecycle operation rules")
class LifecycleRulesTest {

    private static final TypeSignature VOID = TypeSignature.primitive("void");
    private static final TypeSignature LONG_PRIMITIVE = TypeSignature.primitive("long");
    private static final TypeSignature UNKNOWN = TypeSignature.of(TypeDescriptor.unresolved("com.acme.Missing"));
    private static final TypeSignature LIMIT = TypeSignature.of(TypeDescriptor.of(LifecycleSignature.LIMIT));
    private static final TypeSignature PAGE_REQUEST = TypeSignature.of(TypeDescriptor.of(LifecycleSignature.PAGE_REQUEST));

    private static TypeSignature list(TypeSignature element) {
        return generic("java.util.List", element);
    }

    private static List<String> ids(RepositoryDeclaration declaration) {
        return RepositoryEngines.of(ValidationMode.ERROR).repository().validate(declaration).violations().stream()
                .map(ValidationViolation::ruleId).toList();
    }

    private static RepositoryDeclaration builtIn(RepositoryMethod method) {
        return declared(List.of(crud(PERSON, STRING)), List.of(), Map.of(), method);
    }

    private static TypeSignature crud(TypeSignature entity, TypeSignature key) {
        return RepositoryFixtures.builtIn("CrudRepository", entity, key);
    }

    private static RepositoryMethod lifecycle(OperationAnnotation operation, TypeSignature returnType, TypeSignature... parameters) {
        return operation("change", returnType, List.of(parameters), annotation(operation));
    }

    @ParameterizedTest
    @EnumSource(names = {"INSERT", "UPDATE", "SAVE"})
    @DisplayName("Should accept single, array, varargs and collection signatures with void or matching returns")
    void shouldAcceptValidSignatures(OperationAnnotation operation) {
        var people = list(PERSON);
        var valid = List.of(lifecycle(operation, PERSON, PERSON), lifecycle(operation, VOID, PERSON),
                lifecycle(operation, people, people), lifecycle(operation, VOID, people),
                lifecycle(operation, PERSON.arrayOf(), PERSON.arrayOf()), lifecycle(operation, VOID, PERSON.arrayOf()),
                lifecycle(operation, people, generic("java.lang.Iterable", PERSON)),
                lifecycle(operation, generic("java.util.Set", PERSON), generic("java.util.Set", PERSON)),
                lifecycle(operation, VOID, generic("java.util.Collection", PERSON)),
                lifecycle(operation, VOID, generic("java.util.Queue", PERSON)),
                lifecycle(operation, ORDER, ORDER));

        valid.forEach(method -> {
            assertThat(ids(custom(method))).as(method.returnType().displayName()).isEmpty();
            assertThat(ids(builtIn(method))).as(method.returnType().displayName()).isEmpty();
        });
    }

    @ParameterizedTest
    @EnumSource(names = {"INSERT", "UPDATE", "SAVE"})
    @DisplayName("LIF-001: Should reject a missing or excessive number of parameters")
    void shouldRejectParameterCount(OperationAnnotation operation) {
        assertThat(ids(custom(lifecycle(operation, PERSON)))).containsExactly("LIF-001");
        assertThat(ids(builtIn(lifecycle(operation, PERSON, PERSON, STRING)))).containsExactly("LIF-001");
        assertThat(ids(custom(lifecycle(operation, VOID, PERSON, PERSON)))).containsExactly("LIF-001");
    }

    @Test
    @DisplayName("LIF-001: Should describe the problem and the corrective action")
    void shouldDescribeParameterCount() {
        var violations = RepositoryEngines.of(ValidationMode.ERROR).repository()
                .validate(builtIn(operation("update", PERSON, List.of(PERSON, STRING), annotation(OperationAnnotation.UPDATE)))).violations();

        assertThat(violations).hasSize(1);
        assertThat(violations.get(0).message()).isEqualTo("[JNoSQL LIF-001] Method update(Person, String) annotated with"
                + " @Update declares 2 entity parameters, but it requires exactly one."
                + " Declare a single parameter: an entity, a List of entities or an array of entities.");
    }

    @ParameterizedTest
    @EnumSource(names = {"INSERT", "UPDATE", "SAVE"})
    @DisplayName("LIF-002: Should reject parameters that are not entities or supported batches, and defer unresolved ones")
    void shouldRejectInvalidParameters(OperationAnnotation operation) {
        assertThat(ids(custom(lifecycle(operation, VOID, STRING)))).containsExactly("LIF-002");
        assertThat(ids(builtIn(lifecycle(operation, VOID, SUMMARY)))).containsExactly("LIF-002");
        assertThat(ids(builtIn(lifecycle(operation, VOID, list(SUMMARY))))).containsExactly("LIF-002");
        assertThat(ids(builtIn(lifecycle(operation, VOID, SUMMARY.arrayOf())))).containsExactly("LIF-002");
        assertThat(ids(builtIn(lifecycle(operation, VOID, TypeSignature.primitive("long"))))).containsExactly("LIF-002");
        assertThat(ids(builtIn(lifecycle(operation, VOID, PERSON.arrayOf().arrayOf())))).containsExactly("LIF-002");
        assertThat(ids(builtIn(lifecycle(operation, VOID, generic("java.util.Optional", PERSON))))).containsExactly("LIF-002");
        assertThat(ids(builtIn(lifecycle(operation, VOID, generic("java.util.Map", STRING, PERSON))))).containsExactly("LIF-002");
        assertThat(ids(builtIn(lifecycle(operation, VOID, generic("java.util.stream.Stream", PERSON))))).containsExactly("LIF-002");
        assertThat(ids(builtIn(lifecycle(operation, VOID, list(list(PERSON)))))).containsExactly("LIF-002");
        assertThat(ids(builtIn(lifecycle(operation, VOID, UNKNOWN)))).isEmpty();
        assertThat(ids(builtIn(lifecycle(operation, VOID, variable("T"))))).isEmpty();
        assertThat(ids(builtIn(lifecycle(operation, VOID, TypeSignature.of(TypeDescriptor.of("java.util.List")))))).isEmpty();
        assertThat(ids(builtIn(lifecycle(operation, VOID, list(UNKNOWN))))).isEmpty();
    }

    @ParameterizedTest
    @EnumSource(names = {"INSERT", "UPDATE", "SAVE"})
    @DisplayName("LIF-003: Should reject return types that do not match the input type and shape, including asynchronous ones")
    void shouldRejectIncompatibleReturns(OperationAnnotation operation) {
        var people = list(PERSON);

        assertThat(ids(builtIn(lifecycle(operation, LONG_PRIMITIVE, PERSON)))).containsExactly("LIF-003");
        assertThat(ids(custom(lifecycle(operation, TypeSignature.of(TypeDescriptor.of("java.lang.Long")), PERSON)))).containsExactly("LIF-003");
        assertThat(ids(builtIn(lifecycle(operation, STRING, PERSON)))).containsExactly("LIF-003");
        assertThat(ids(builtIn(lifecycle(operation, ORDER, PERSON)))).containsExactly("LIF-003");
        assertThat(ids(builtIn(lifecycle(operation, people, PERSON)))).containsExactly("LIF-003");
        assertThat(ids(builtIn(lifecycle(operation, PERSON, people)))).containsExactly("LIF-003");
        assertThat(ids(builtIn(lifecycle(operation, PERSON.arrayOf(), people)))).containsExactly("LIF-003");
        assertThat(ids(builtIn(lifecycle(operation, list(ORDER), people)))).containsExactly("LIF-003");
        assertThat(ids(builtIn(lifecycle(operation, generic("java.util.concurrent.CompletionStage", PERSON), PERSON)))).containsExactly("LIF-003");
        assertThat(ids(builtIn(lifecycle(operation, generic("java.util.concurrent.CompletableFuture", people), people))))
                .containsExactly("LIF-003");
        assertThat(ids(builtIn(lifecycle(operation, generic("java.util.Optional", PERSON), PERSON)))).containsExactly("LIF-003");
        assertThat(ids(builtIn(lifecycle(operation, UNKNOWN, PERSON)))).isEmpty();
        assertThat(ids(builtIn(lifecycle(operation, variable("T"), PERSON)))).isEmpty();
    }

    @ParameterizedTest
    @EnumSource(names = {"INSERT", "UPDATE", "SAVE"})
    @DisplayName("LIF-004: Should reject special parameters and query modifiers without counting them as entity parameters")
    void shouldRejectModifiers(OperationAnnotation operation) {
        var order = generic(LifecycleSignature.ORDER, PERSON);
        var sort = generic(LifecycleSignature.SORT, PERSON);
        var restriction = generic(LifecycleSignature.RESTRICTION, PERSON);

        assertThat(ids(builtIn(lifecycle(operation, VOID, PERSON, LIMIT)))).containsExactly("LIF-004");
        assertThat(ids(builtIn(lifecycle(operation, VOID, PERSON, order)))).containsExactly("LIF-004");
        assertThat(ids(builtIn(lifecycle(operation, VOID, PERSON, sort)))).containsExactly("LIF-004");
        assertThat(ids(builtIn(lifecycle(operation, VOID, PERSON, PAGE_REQUEST)))).containsExactly("LIF-004");
        assertThat(ids(builtIn(lifecycle(operation, VOID, restriction, PERSON)))).containsExactly("LIF-004");
        assertThat(ids(builtIn(lifecycle(operation, VOID, PERSON, LIMIT, PAGE_REQUEST)))).containsExactly("LIF-004");
        assertThat(ids(builtIn(operation("change", VOID, List.of(PERSON), annotation(operation),
                AnnotationDeclaration.of("jakarta.data.repository.OrderBy"))))).containsExactly("LIF-004");
        assertThat(ids(builtIn(operation("change", VOID, List.of(PERSON), annotation(operation),
                AnnotationDeclaration.of("jakarta.data.repository.First"), AnnotationDeclaration.of("jakarta.data.repository.Select")))))
                .containsExactly("LIF-004");
        assertThat(ids(builtIn(lifecycle(operation, VOID, LIMIT)))).containsExactly("LIF-001", "LIF-004");
    }

    @Test
    @DisplayName("LIF-004: Should list every offending modifier in one diagnostic")
    void shouldListModifiers() {
        var method = operation("change", VOID, List.of(PERSON, LIMIT), annotation(OperationAnnotation.SAVE),
                AnnotationDeclaration.of("jakarta.data.repository.OrderBy"));

        var violations = RepositoryEngines.of(ValidationMode.ERROR).repository().validate(builtIn(method)).violations();

        assertThat(violations).hasSize(1);
        assertThat(violations.get(0).description()).contains("Limit, @OrderBy");
    }

    @Test
    @DisplayName("Should report each problem once and leave an invalid parameter to a single rule")
    void shouldNotDuplicateDiagnostics() {
        assertThat(ids(builtIn(lifecycle(OperationAnnotation.SAVE, LONG_PRIMITIVE, STRING)))).containsExactly("LIF-002");
        assertThat(ids(custom(lifecycle(OperationAnnotation.INSERT, LONG_PRIMITIVE, STRING)))).containsExactly("LIF-002");
        assertThat(ids(builtIn(lifecycle(OperationAnnotation.SAVE, LONG_PRIMITIVE, PERSON, STRING)))).containsExactly("LIF-001");
    }

    @Test
    @DisplayName("Should ignore implemented methods, operations covered by other rules and methods with several operation annotations")
    void shouldIgnoreOtherMethods() {
        var implemented = new RepositoryMethod("create", PERSON, List.of(), List.of(annotation(OperationAnnotation.INSERT)), MethodKind.DEFAULT,
                RepositoryFixtures.REPOSITORY_NAME);
        var conflicting = operation("change", LONG_PRIMITIVE, List.of(), annotation(OperationAnnotation.INSERT), annotation(OperationAnnotation.FIND));

        assertThat(ids(builtIn(implemented))).isEmpty();
        assertThat(ids(builtIn(conflicting))).containsExactly("REP-002");
    }

    @Test
    @DisplayName("Should resolve parameters declared by generic base interfaces")
    void shouldSubstituteInheritedTypes() {
        var base = RepositoryFixtures.base("com.acme.Writer", List.of("T"), TypeSignature.of(TypeDescriptor.of("java.lang.Object")));
        var inherited = new RepositoryMethod("add", variable("T"), List.of(new RepositoryParameter("value",
                variable("T"), List.of())), List.of(annotation(OperationAnnotation.INSERT)), MethodKind.ABSTRACT, "com.acme.Writer");
        var writer = generic("com.acme.Writer", PERSON);
        var wrong = generic("com.acme.Writer", STRING);

        assertThat(ids(declared(List.of(writer), List.of(base), Map.of(), inherited))).isEmpty();
        assertThat(ids(declared(List.of(wrong), List.of(base), Map.of(), inherited))).containsExactly("LIF-002");
    }

    @Test
    @DisplayName("Should not validate foreign providers and should honor the validation modes")
    void shouldHonorOwnershipAndModes() {
        var invalid = builtIn(lifecycle(OperationAnnotation.INSERT, LONG_PRIMITIVE, STRING, STRING));
        var foreign = new RepositoryDeclaration(RepositoryFixtures.REPOSITORY_NAME, "mongodb", List.of(crud(PERSON, STRING)),
                invalid.annotations(), invalid.methods(), true, invalid.typeAnnotations(), List.of(), Map.of());

        assertThat(ids(foreign)).isEmpty();
        assertThat(RepositoryEngines.of(ValidationMode.OFF).repository().validate(invalid).isValid()).isTrue();
        assertThat(RepositoryEngines.of(ValidationMode.WARN).repository().validate(invalid).violations()).hasSize(1);
        assertThat(ids(invalid)).containsExactly("LIF-001");
    }
}
