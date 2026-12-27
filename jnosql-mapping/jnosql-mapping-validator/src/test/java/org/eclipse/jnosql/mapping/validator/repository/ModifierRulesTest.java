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
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.PERSON;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.PERSON_NAME;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.REPOSITORY_NAME;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.STRING;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.generic;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.operation;

@DisplayName("Modifier rules")
class ModifierRulesTest {

    private static final TypeDescriptor LONG_TYPE = TypeDescriptor.of("java.lang.Long");
    private static final TypeDescriptor STRING_TYPE = TypeDescriptor.of("java.lang.String");
    private static final TypeDescriptor INT_TYPE = TypeDescriptor.of("java.lang.Integer");
    private static final TypeSignature LONG = TypeSignature.of(LONG_TYPE);
    private static final TypeSignature PRIMITIVE_LONG = TypeSignature.primitive("long");
    private static final TypeSignature PEOPLE = generic("java.util.List", PERSON);
    private static final TypeSignature NAMES = generic("java.util.List", STRING);
    private static final TypeSignature AGES = generic("java.util.List", TypeSignature.of(INT_TYPE));
    private static final TypeSignature LIMIT = TypeSignature.of(TypeDescriptor.of(LifecycleSignature.LIMIT));
    private static final TypeSignature PAGE_REQUEST = TypeSignature.of(TypeDescriptor.of(LifecycleSignature.PAGE_REQUEST));
    private static final TypeSignature ORDER = generic(LifecycleSignature.ORDER, PERSON);
    private static final TypeSignature SORT = generic(LifecycleSignature.SORT, PERSON);
    private static final TypeSignature FOREIGN_SORT = generic(LifecycleSignature.SORT, TypeSignature.of(TypeDescriptor.of("com.acme.Other")));
    private static final TypeSignature RESTRICTION = generic(LifecycleSignature.RESTRICTION, PERSON);
    private static final TypeSignature RAW_RESTRICTION = TypeSignature.of(TypeDescriptor.of(LifecycleSignature.RESTRICTION));
    private static final TypeSignature PAGE = generic("jakarta.data.page.Page", PERSON);
    private static final TypeSignature CURSORED = generic("jakarta.data.page.CursoredPage", PERSON);
    private static final TypeSignature ASYNC_PAGE = generic("java.util.concurrent.CompletableFuture", PAGE);

    private static final Map<String, EntityDeclaration> ENTITIES = Map.of(
            PERSON_NAME, entity(PERSON_NAME, new AttributeDeclaration("code", "_id", LONG_TYPE, true, "_id", "", null),
                    attribute("name", STRING_TYPE), attribute("age", INT_TYPE), attribute("tags", new TypeDescriptor("java.util.List",
                            Set.of("java.util.List", "java.util.Collection", "java.lang.Iterable")))));

    private static AttributeDeclaration attribute(String property, TypeDescriptor type) {
        return new AttributeDeclaration(property, property, type, false, "", "", null);
    }

    private static EntityDeclaration entity(String name, AttributeDeclaration... attributes) {
        return new EntityDeclaration(name, name.substring(name.lastIndexOf('.') + 1), "a class", true, false, false, false, false,
                false, false, List.of(attributes), List.of(), List.of());
    }

    private static AnnotationDeclaration annotation(String simple, String... values) {
        Map<String, String> declared = new java.util.LinkedHashMap<>();
        for (int index = 0; index < values.length; index += 2) {
            declared.put(values[index], values[index + 1]);
        }
        return new AnnotationDeclaration("jakarta.data.repository." + simple, declared);
    }

    private static AnnotationDeclaration find() {
        return annotation("Find");
    }

    private static AnnotationDeclaration orderBy(String value) {
        return annotation("OrderBy", "value", value);
    }

    private static AnnotationDeclaration first(String value) {
        return annotation("First", "value", value);
    }

    private static AnnotationDeclaration select(String value) {
        return annotation("Select", "value", value);
    }

    private static RepositoryDeclaration repository(RepositoryMethod method) {
        return RepositoryFixtures.declared(List.of(RepositoryFixtures.builtIn("CrudRepository", PERSON, LONG)), List.of(), ENTITIES, method);
    }

    private static List<String> modifiers(RepositoryDeclaration declaration, ValidationMode mode) {
        return RepositoryEngines.of(mode).repository().validate(declaration).violations().stream().map(ValidationViolation::ruleId)
                .filter(id -> id.startsWith("MOD-")).toList();
    }

    private static List<String> modifiers(RepositoryMethod method) {
        return modifiers(repository(method), ValidationMode.ERROR);
    }

    private static RepositoryMethod found(TypeSignature returnType, List<TypeSignature> parameters, AnnotationDeclaration... annotations) {
        var all = new java.util.ArrayList<AnnotationDeclaration>();
        all.add(find());
        all.addAll(List.of(annotations));
        return operation("find", returnType, parameters, all.toArray(AnnotationDeclaration[]::new));
    }

    private static RepositoryMethod derived(String name, TypeSignature returnType, List<TypeSignature> parameters, AnnotationDeclaration... annotations) {
        return operation(name, returnType, parameters, annotations);
    }

    @Test
    @DisplayName("Should recognize special parameters declared through inherited type variables")
    void shouldSubstituteSpecialParameters() {
        var base = RepositoryFixtures.base("com.acme.Base", List.of("E", "P"));
        var page = new RepositoryMethod("page", generic("jakarta.data.page.Page", RepositoryFixtures.variable("E")),
                List.of(new RepositoryParameter("request", RepositoryFixtures.variable("P"), List.of())), List.of(find()), MethodKind.ABSTRACT,
                "com.acme.Base");
        var inherited = generic("com.acme.Base", PERSON, PAGE_REQUEST);
        var declaration = RepositoryFixtures.declared(List.of(inherited), List.of(base), ENTITIES, page);

        assertThat(modifiers(declaration, ValidationMode.ERROR)).doesNotContain("MOD-007");
    }

    @Test
    @DisplayName("Should accept valid modifiers")
    void shouldAcceptValid() {
        assertThat(modifiers(found(PEOPLE, List.of(), orderBy("name"), orderBy("code")))).isEmpty();
        assertThat(modifiers(found(PEOPLE, List.of(), orderBy("_id")))).isEmpty();
        assertThat(modifiers(found(PEOPLE, List.of(), orderBy("name"), first("10")))).isEmpty();
        assertThat(modifiers(found(PEOPLE, List.of(STRING, SORT, SORT, ORDER)))).isEmpty();
        assertThat(modifiers(found(PEOPLE, List.of(LIMIT, ORDER), orderBy("name")))).isEmpty();
        assertThat(modifiers(found(PAGE, List.of(PAGE_REQUEST, ORDER)))).isEmpty();
        assertThat(modifiers(found(CURSORED, List.of(PAGE_REQUEST)))).isEmpty();
        assertThat(modifiers(found(ASYNC_PAGE, List.of(PAGE_REQUEST)))).isEmpty();
        assertThat(modifiers(found(PEOPLE, List.of(RESTRICTION)))).isEmpty();
        assertThat(modifiers(found(NAMES, List.of(), select("name")))).isEmpty();
        assertThat(modifiers(found(AGES, List.of(), select("age")))).isEmpty();
        assertThat(modifiers(found(PEOPLE, List.of(), select("name"), select("age")))).isEmpty();
        assertThat(modifiers(derived("findByName", PEOPLE, List.of(STRING), orderBy("age"), first("3")))).isEmpty();
        assertThat(modifiers(derived("findFirst3ByName", PEOPLE, List.of(STRING)))).isEmpty();
        assertThat(modifiers(derived("findByName", PAGE, List.of(STRING, PAGE_REQUEST)))).isEmpty();
    }

    @Test
    @DisplayName("Should report MOD-001 for invalid static ordering attributes")
    void shouldReportOrderAttribute() {
        assertThat(modifiers(found(PEOPLE, List.of(), orderBy("unknown")))).containsExactly("MOD-001");
        assertThat(modifiers(found(PEOPLE, List.of(), orderBy("name"), orderBy("unknown"), orderBy("other")))).containsExactly("MOD-001", "MOD-001");
        assertThat(modifiers(found(PEOPLE, List.of(), orderBy("unknown"), orderBy("unknown")))).containsExactly("MOD-001");
        assertThat(modifiers(found(PEOPLE, List.of(), orderBy("")))).containsExactly("MOD-001");
    }

    @Test
    @DisplayName("Should report MOD-002 for incompatible modifiers and ordering targets")
    void shouldReportIncompatibleOperation() {
        assertThat(modifiers(derived("countByName", PRIMITIVE_LONG, List.of(STRING), orderBy("name")))).containsExactly("MOD-002");
        assertThat(modifiers(derived("existsByName", TypeSignature.primitive("boolean"), List.of(STRING), first("1")))).containsExactly("MOD-002");
        assertThat(modifiers(found(PEOPLE, List.of(), orderBy("tags")))).containsExactly("MOD-002");
        assertThat(modifiers(found(PEOPLE, List.of(), annotation("OrderBy", "value", "age", "ignoreCase", "true")))).containsExactly("MOD-002");
        assertThat(modifiers(found(PEOPLE, List.of(), annotation("OrderBy", "value", "name", "ignoreCase", "true")))).isEmpty();
    }

    @Test
    @DisplayName("Should report MOD-003 for invalid or conflicting limits")
    void shouldReportLimit() {
        assertThat(modifiers(found(PEOPLE, List.of(), first("0")))).containsExactly("MOD-003");
        assertThat(modifiers(found(PEOPLE, List.of(), first("-2")))).containsExactly("MOD-003");
        assertThat(modifiers(found(PEOPLE, List.of(LIMIT), first("10")))).containsExactly("MOD-003");
        assertThat(modifiers(found(PEOPLE, List.of(PAGE_REQUEST), first("10")))).contains("MOD-003");
        assertThat(modifiers(found(PAGE, List.of(PAGE_REQUEST), first("10")))).containsExactly("MOD-003", "MOD-003");
        assertThat(modifiers(derived("findFirst3ByName", PEOPLE, List.of(STRING, LIMIT)))).containsExactly("MOD-003");
        assertThat(modifiers(derived("findFirst3ByName", PEOPLE, List.of(STRING), first("2")))).containsExactly("MOD-003");
    }

    @Test
    @DisplayName("Should report MOD-004 for invalid selections")
    void shouldReportSelection() {
        assertThat(modifiers(found(NAMES, List.of(), select("unknown")))).containsExactly("MOD-004");
        assertThat(modifiers(found(PEOPLE, List.of(), select("name"), select("name")))).containsExactly("MOD-004");
        assertThat(modifiers(found(NAMES, List.of(), select("age")))).containsExactly("MOD-004");
    }

    @Test
    @DisplayName("Should report MOD-005 for unsupported selection placement")
    void shouldReportSelectionPlacement() {
        assertThat(modifiers(derived("countByName", PRIMITIVE_LONG, List.of(STRING), select("name")))).containsExactly("MOD-005");
        assertThat(modifiers(found(NAMES, List.of(), select("")))).containsExactly("MOD-005");
    }

    @Test
    @DisplayName("Should report MOD-006 for conflicting special parameters")
    void shouldReportConflicts() {
        assertThat(modifiers(found(PEOPLE, List.of(LIMIT, PAGE_REQUEST)))).containsExactly("MOD-006");
        assertThat(modifiers(found(PEOPLE, List.of(LIMIT, LIMIT)))).containsExactly("MOD-006");
        assertThat(modifiers(found(PEOPLE, List.of(ORDER, ORDER)))).containsExactly("MOD-006");
        assertThat(modifiers(found(PEOPLE, List.of(PAGE_REQUEST, PAGE_REQUEST)))).containsExactly("MOD-006");
        assertThat(modifiers(found(PAGE, List.of(LIMIT)))).contains("MOD-006");
    }

    @Test
    @DisplayName("Should report MOD-007 for unsupported placement, type and result contracts")
    void shouldReportPlacement() {
        assertThat(modifiers(found(PEOPLE, List.of(SORT, STRING)))).containsExactly("MOD-007");
        assertThat(modifiers(found(PEOPLE, List.of(FOREIGN_SORT)))).containsExactly("MOD-007");
        assertThat(modifiers(found(PAGE, List.of()))).containsExactly("MOD-007");
        assertThat(modifiers(found(CURSORED, List.of(ORDER)))).containsExactly("MOD-007");
        assertThat(modifiers(found(ASYNC_PAGE, List.of()))).containsExactly("MOD-007");
    }

    @Test
    @DisplayName("Should report MOD-008 for invalid restriction declarations")
    void shouldReportRestriction() {
        assertThat(modifiers(found(PEOPLE, List.of(RAW_RESTRICTION)))).containsExactly("MOD-008");
        assertThat(modifiers(found(PEOPLE, List.of(RESTRICTION, RESTRICTION)))).containsExactly("MOD-008");
    }

    @Test
    @DisplayName("Should not report modifiers on lifecycle, deletion or foreign repositories")
    void shouldIsolate() {
        assertThat(modifiers(operation("delete", TypeSignature.primitive("void"), List.of(PERSON), annotation("Delete"), orderBy("unknown")))).isEmpty();
        assertThat(modifiers(operation("save", PERSON, List.of(PERSON), annotation("Save"), first("0")))).isEmpty();
        var foreign = RepositoryFixtures.repository("org.springframework", true, List.of(), Map.of(PERSON_NAME, List.of()),
                found(PEOPLE, List.of(), orderBy("unknown")));
        assertThat(modifiers(foreign, ValidationMode.ERROR)).isEmpty();
    }

    @Test
    @DisplayName("Should honor the validation modes")
    void shouldHonorModes() {
        var declaration = repository(found(PEOPLE, List.of(), orderBy("unknown")));
        assertThat(modifiers(declaration, ValidationMode.ERROR)).containsExactly("MOD-001");
        assertThat(modifiers(declaration, ValidationMode.WARN)).containsExactly("MOD-001");
        assertThat(modifiers(declaration, ValidationMode.OFF)).isEmpty();
    }

    @Test
    @DisplayName("Should not duplicate diagnostics from the other rules")
    void shouldNotDuplicate() {
        var all = RepositoryEngines.of(ValidationMode.ERROR).repository().validate(repository(found(PEOPLE, List.of(LIMIT), first("0"))))
                .violations();
        assertThat(all).extracting(ValidationViolation::message).doesNotHaveDuplicates();
    }
}
