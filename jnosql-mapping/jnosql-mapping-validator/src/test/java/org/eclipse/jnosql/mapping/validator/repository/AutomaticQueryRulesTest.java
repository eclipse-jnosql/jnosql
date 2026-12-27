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
import org.eclipse.jnosql.mapping.validator.model.EntityDeclaration;
import org.eclipse.jnosql.mapping.validator.model.Embedding;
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
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.SUMMARY;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.annotation;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.generic;

@DisplayName("Automatic query rules")
class AutomaticQueryRulesTest {

    private static final String ADDRESS = "com.acme.Address";
    private static final TypeDescriptor LONG_TYPE = TypeDescriptor.of("java.lang.Long");
    private static final TypeDescriptor STRING_TYPE = TypeDescriptor.of("java.lang.String");
    private static final TypeDescriptor INT_TYPE = TypeDescriptor.of("java.lang.Integer");
    private static final TypeSignature LONG = TypeSignature.of(LONG_TYPE);
    private static final TypeSignature BIG_DECIMAL = TypeSignature.of(TypeDescriptor.of("java.math.BigDecimal"));
    private static final TypeSignature INTEGER = TypeSignature.of(INT_TYPE);
    private static final TypeSignature LIST_PERSON = generic("java.util.List", PERSON);
    private static final String CONSTRAINT = "jakarta.data.constraint.";
    private static final AnnotationDeclaration FIND = annotation(OperationAnnotation.FIND);
    private static final AnnotationDeclaration DELETE = annotation(OperationAnnotation.DELETE);

    private static final Map<String, EntityDeclaration> ENTITIES = Map.of(
            PERSON_NAME, entity(PERSON_NAME, true, new AttributeDeclaration("code", "_id", LONG_TYPE, true, "_id", "", null),
                    attribute("name", STRING_TYPE), attribute("age", INT_TYPE), attribute("address", ADDRESS)),
            ADDRESS, entity(ADDRESS, false, attribute("city", STRING_TYPE)));

    private static AttributeDeclaration attribute(String property, TypeDescriptor type) {
        return new AttributeDeclaration(property, property, type, false, "", "", null);
    }

    private static AttributeDeclaration attribute(String property, String embeddable) {
        return new AttributeDeclaration(property, property, TypeDescriptor.of(embeddable), false, "", "", null, new Embedding(embeddable, false));
    }

    private static EntityDeclaration entity(String name, boolean entity, AttributeDeclaration... attributes) {
        return new EntityDeclaration(name, name.substring(name.lastIndexOf('.') + 1), "a class", entity, false, !entity, false, false,
                false, false, List.of(attributes), List.of(), List.of());
    }

    private static AnnotationDeclaration with(String name, String value) {
        return new AnnotationDeclaration(name, Map.of("value", value));
    }

    private static RepositoryParameter by(String name, TypeSignature type, String attribute) {
        return new RepositoryParameter(name, type, List.of(with(JakartaConstraints.BY, attribute)));
    }

    private static RepositoryParameter plain(String name, TypeSignature type) {
        return new RepositoryParameter(name, type, List.of());
    }

    private static RepositoryParameter is(String name, TypeSignature type, String constraint) {
        return new RepositoryParameter(name, type, List.of(with(JakartaConstraints.IS, CONSTRAINT + constraint + ".class")));
    }

    private static TypeSignature constraint(String simpleName, TypeSignature... arguments) {
        return generic(CONSTRAINT + simpleName, arguments);
    }

    private static RepositoryMethod find(TypeSignature returnType, RepositoryParameter... parameters) {
        return new RepositoryMethod("find", returnType, List.of(parameters), List.of(FIND), MethodKind.ABSTRACT, REPOSITORY_NAME);
    }

    private static RepositoryMethod remove(RepositoryParameter... parameters) {
        return new RepositoryMethod("remove", TypeSignature.primitive("long"), List.of(parameters), List.of(DELETE), MethodKind.ABSTRACT,
                REPOSITORY_NAME);
    }

    private static RepositoryDeclaration repository(RepositoryMethod method) {
        return RepositoryFixtures.declared(List.of(RepositoryFixtures.builtIn("CrudRepository", PERSON, LONG)), List.of(), ENTITIES, method);
    }

    private static List<String> ids(RepositoryMethod method) {
        return ids(repository(method), ValidationMode.ERROR);
    }

    private static List<String> ids(RepositoryDeclaration declaration, ValidationMode mode) {
        return RepositoryEngines.of(mode).repository().validate(declaration).violations().stream().map(ValidationViolation::ruleId).toList();
    }

    private static List<String> automatic(RepositoryMethod method) {
        return ids(method).stream().filter(id -> id.startsWith("AUT-")).toList();
    }

    @Test
    @DisplayName("Should accept valid bindings, identifier, paths, unfiltered finds and deletions")
    void shouldAcceptValid() {
        assertThat(automatic(find(LIST_PERSON, by("n", STRING, "name")))).isEmpty();
        assertThat(automatic(find(LIST_PERSON, plain("name", STRING)))).isEmpty();
        assertThat(automatic(find(PERSON, by("id", LONG, JakartaConstraints.BY_ID)))).isEmpty();
        assertThat(automatic(find(PERSON, by("id", LONG, "code")))).isEmpty();
        assertThat(automatic(find(LIST_PERSON, by("c", STRING, "address.city")))).isEmpty();
        assertThat(automatic(find(LIST_PERSON, by("a", INTEGER, "age"), plain("limit", TypeSignature.of(TypeDescriptor.of(LifecycleSignature.LIMIT)))))).isEmpty();
        assertThat(automatic(find(LIST_PERSON))).isEmpty();
        assertThat(automatic(find(TypeSignature.of(TypeDescriptor.of("java.lang.String")), by("n", STRING, "name")))).isEmpty();
        assertThat(automatic(remove(by("n", STRING, "name")))).isEmpty();
        assertThat(automatic(remove())).isEmpty();
    }

    @Test
    @DisplayName("Should report AUT-001 for placeholder parameter names, but not for @By or special parameters")
    void shouldReportUnresolvableBinding() {
        assertThat(automatic(find(LIST_PERSON, plain("arg0", STRING)))).containsExactly("AUT-001");
        assertThat(automatic(remove(plain("arg1", STRING)))).containsExactly("AUT-001");
        assertThat(automatic(find(LIST_PERSON, by("arg0", STRING, "name")))).isEmpty();
        assertThat(automatic(find(LIST_PERSON, plain("arg0", TypeSignature.of(TypeDescriptor.of(LifecycleSignature.PAGE_REQUEST)))))).isEmpty();
        var violation = RepositoryEngines.of(ValidationMode.ERROR).repository()
                .validate(repository(find(LIST_PERSON, plain("arg0", STRING)))).violations().get(0);
        assertThat(violation.recommendation()).contains("@By").contains("-parameters");
    }

    @Test
    @DisplayName("Should report AUT-002 for unknown attributes and paths, in finds and deletions")
    void shouldReportUnknownAttribute() {
        assertThat(automatic(find(LIST_PERSON, by("p", BIG_DECIMAL, "price")))).containsExactly("AUT-002");
        assertThat(automatic(find(LIST_PERSON, by("p", STRING, "address.zip")))).containsExactly("AUT-002");
        assertThat(automatic(remove(plain("price", BIG_DECIMAL)))).containsExactly("AUT-002");
    }

    @Test
    @DisplayName("Should report AUT-003 for incompatible parameter types, in finds and deletions")
    void shouldReportIncompatibleParameter() {
        assertThat(automatic(find(LIST_PERSON, by("n", LONG, "name")))).containsExactly("AUT-003");
        assertThat(automatic(find(PERSON, by("id", STRING, JakartaConstraints.BY_ID)))).containsExactly("AUT-003");
        assertThat(automatic(remove(by("n", LONG, "name")))).containsExactly("AUT-003");
    }

    @Test
    @DisplayName("Should defer when the entity or the attribute cannot be resolved")
    void shouldDeferUnresolved() {
        var custom = RepositoryFixtures.declared(List.of(), List.of(), ENTITIES, find(SUMMARY, by("p", BIG_DECIMAL, "price")));
        assertThat(ids(custom, ValidationMode.ERROR)).doesNotContain("AUT-002", "AUT-003");
        var unknownEntity = RepositoryFixtures.declared(List.of(), List.of(), Map.of(), find(SUMMARY, by("p", BIG_DECIMAL, "price")));
        assertThat(ids(unknownEntity, ValidationMode.ERROR)).doesNotContain("AUT-002", "AUT-003");
    }

    @Test
    @DisplayName("Should report AUT-004 for @By on special parameters and on non-condition operations")
    void shouldReportUnsupportedBy() {
        var limit = TypeSignature.of(TypeDescriptor.of(LifecycleSignature.LIMIT));
        assertThat(automatic(find(LIST_PERSON, by("l", limit, "name")))).containsExactly("AUT-004");
        var insert = new RepositoryMethod("insert", PERSON, List.of(by("p", PERSON, "name")), List.of(annotation(OperationAnnotation.INSERT)),
                MethodKind.ABSTRACT, REPOSITORY_NAME);
        assertThat(ids(insert)).contains("AUT-004");
        var lifecycleDelete = new RepositoryMethod("remove", TypeSignature.primitive("void"), List.of(by("p", PERSON, "name")), List.of(DELETE),
                MethodKind.ABSTRACT, REPOSITORY_NAME);
        assertThat(ids(lifecycleDelete)).contains("AUT-004");
        var derived = new RepositoryMethod("findByName", LIST_PERSON, List.of(by("p", STRING, "name")), List.of(), MethodKind.ABSTRACT, REPOSITORY_NAME);
        assertThat(ids(derived)).doesNotContain("AUT-004");
    }

    @Test
    @DisplayName("Should report AUT-005 for results that cannot be a query result")
    void shouldReportResultShape() {
        assertThat(automatic(find(TypeSignature.primitive("void"), by("n", STRING, "name")))).containsExactly("AUT-005");
        assertThat(automatic(find(TypeSignature.of(TypeDescriptor.of("java.lang.Void")), by("n", STRING, "name")))).containsExactly("AUT-005");
        assertThat(automatic(find(SUMMARY, by("n", STRING, "name")))).isEmpty();
        assertThat(automatic(find(generic("java.util.Optional", PERSON), by("n", STRING, "name")))).isEmpty();
        assertThat(automatic(remove())).isEmpty();
    }

    @Test
    @DisplayName("Should validate @Is constraints against the attribute")
    void shouldValidateIs() {
        assertThat(automatic(find(LIST_PERSON, is("age", INTEGER, "GreaterThan")))).isEmpty();
        assertThat(automatic(find(LIST_PERSON, is("name", STRING, "Like")))).isEmpty();
        assertThat(automatic(find(LIST_PERSON, is("name", TypeSignature.parameterized(new TypeDescriptor("java.util.List",
                java.util.Set.of("java.util.List", "java.util.Collection", "java.lang.Iterable")), List.of(STRING)), "In")))).isEmpty();
        assertThat(automatic(find(LIST_PERSON, is("name", STRING, "Null")))).containsExactly("AUT-006");
        assertThat(automatic(find(LIST_PERSON, is("age", STRING, "Like")))).containsExactly("AUT-006");
        assertThat(automatic(find(LIST_PERSON, is("name", LONG, "GreaterThan")))).containsExactly("AUT-006");
        assertThat(automatic(remove(is("age", STRING, "Like")))).containsExactly("AUT-006");
    }

    @Test
    @DisplayName("Should validate typed constraint parameters and their generic arguments")
    void shouldValidateTypedConstraints() {
        assertThat(automatic(find(LIST_PERSON, plain("age", constraint("GreaterThan", INTEGER))))).isEmpty();
        assertThat(automatic(find(LIST_PERSON, plain("age", constraint("Between", INTEGER))))).isEmpty();
        assertThat(automatic(find(LIST_PERSON, plain("name", constraint("In", STRING))))).isEmpty();
        assertThat(automatic(find(LIST_PERSON, plain("name", TypeSignature.of(TypeDescriptor.of(CONSTRAINT + "Like")))))).isEmpty();
        assertThat(automatic(find(LIST_PERSON, plain("age", TypeSignature.of(TypeDescriptor.of(CONSTRAINT + "GreaterThan")))))).isEmpty();
        assertThat(automatic(find(LIST_PERSON, plain("age", constraint("GreaterThan", STRING))))).containsExactly("AUT-007");
        assertThat(automatic(find(LIST_PERSON, plain("name", constraint("In", LONG))))).containsExactly("AUT-007");
        assertThat(automatic(find(LIST_PERSON, plain("age", TypeSignature.of(TypeDescriptor.of(CONSTRAINT + "Like")))))).containsExactly("AUT-007");
        assertThat(automatic(find(LIST_PERSON, plain("name", TypeSignature.of(TypeDescriptor.of(CONSTRAINT + "NotNull")))))).containsExactly("AUT-007");
    }

    @Test
    @DisplayName("Should report @Is on a constraint parameter and exclude special parameters from attributes")
    void shouldHandleSpecialParameters() {
        assertThat(automatic(find(LIST_PERSON, is("name", constraint("EqualTo", STRING), "EqualTo")))).containsExactly("AUT-006");
        var restriction = plain("restriction", generic(LifecycleSignature.RESTRICTION, PERSON));
        var order = plain("order", generic(LifecycleSignature.ORDER, PERSON));
        assertThat(automatic(find(LIST_PERSON, restriction, order, plain("arg0", TypeSignature.of(TypeDescriptor.of(LifecycleSignature.LIMIT)))))).isEmpty();
        var foreign = plain("restriction", generic(LifecycleSignature.RESTRICTION, TypeSignature.of(TypeDescriptor.of("com.acme.Order"))));
        assertThat(automatic(find(LIST_PERSON, foreign))).containsExactly("AUT-007");
    }

    @Test
    @DisplayName("Should respect validation modes and foreign providers")
    void shouldRespectModes() {
        var invalid = repository(find(LIST_PERSON, by("p", BIG_DECIMAL, "price")));
        assertThat(ids(invalid, ValidationMode.OFF)).isEmpty();
        assertThat(ids(invalid, ValidationMode.WARN)).contains("AUT-002");
        var foreign = RepositoryFixtures.repository("org.springframework", true, List.of(), Map.of(PERSON_NAME, List.of()),
                find(LIST_PERSON, by("p", BIG_DECIMAL, "price")));
        assertThat(ids(foreign, ValidationMode.ERROR)).isEmpty();
    }
}
