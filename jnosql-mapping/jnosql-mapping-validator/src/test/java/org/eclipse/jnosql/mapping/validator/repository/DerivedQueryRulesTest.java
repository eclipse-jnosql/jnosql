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
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.annotation;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.generic;
import static org.eclipse.jnosql.mapping.validator.repository.RepositoryFixtures.operation;

@DisplayName("Derived query rules")
class DerivedQueryRulesTest {

    private static final String ADDRESS = "com.acme.Address";
    private static final TypeDescriptor LONG_TYPE = TypeDescriptor.of("java.lang.Long");
    private static final TypeDescriptor STRING_TYPE = TypeDescriptor.of("java.lang.String");
    private static final TypeDescriptor INT_TYPE = TypeDescriptor.of("java.lang.Integer");
    private static final TypeDescriptor BOOLEAN_TYPE = TypeDescriptor.of("java.lang.Boolean");
    private static final TypeSignature LONG = TypeSignature.of(LONG_TYPE);
    private static final TypeSignature INT = TypeSignature.primitive("int");
    private static final TypeSignature DECIMAL = TypeSignature.of(TypeDescriptor.of("java.math.BigDecimal"));
    private static final TypeSignature BOOLEAN = TypeSignature.of(BOOLEAN_TYPE);
    private static final TypeSignature VOID = TypeSignature.primitive("void");
    private static final TypeSignature PRIMITIVE_LONG = TypeSignature.primitive("long");
    private static final TypeSignature PRIMITIVE_BOOLEAN = TypeSignature.primitive("boolean");
    private static final TypeSignature PEOPLE = generic("java.util.List", PERSON);
    private static final TypeSignature LIMIT = TypeSignature.of(TypeDescriptor.of(LifecycleSignature.LIMIT));
    private static final TypeSignature ORDER = generic(LifecycleSignature.ORDER, PERSON);
    private static final TypeSignature NAMES = TypeSignature.parameterized(new TypeDescriptor("java.util.List",
            Set.of("java.util.List", "java.util.Collection", "java.lang.Iterable")), List.of(STRING));

    private static final Map<String, EntityDeclaration> ENTITIES = Map.of(
            PERSON_NAME, entity(PERSON_NAME, true, new AttributeDeclaration("code", "_id", LONG_TYPE, true, "_id", "", null),
                    attribute("name", STRING_TYPE), attribute("age", INT_TYPE), attribute("active", BOOLEAN_TYPE),
                    new AttributeDeclaration("address", "address", TypeDescriptor.of(ADDRESS), false, "", "", null, new Embedding(ADDRESS, true))),
            ADDRESS, entity(ADDRESS, false, attribute("city", STRING_TYPE)));

    private static AttributeDeclaration attribute(String property, TypeDescriptor type) {
        return new AttributeDeclaration(property, property, type, false, "", "", null);
    }

    private static EntityDeclaration entity(String name, boolean entity, AttributeDeclaration... attributes) {
        return new EntityDeclaration(name, name.substring(name.lastIndexOf('.') + 1), "a class", entity, false, !entity, false, false,
                false, false, List.of(attributes), List.of(), List.of());
    }

    private static RepositoryMethod method(String name, TypeSignature returnType, TypeSignature... parameters) {
        return operation(name, returnType, List.of(parameters));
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

    private static List<String> derived(RepositoryMethod method) {
        return ids(method).stream().filter(id -> id.startsWith("MTH-")).toList();
    }

    @Test
    @DisplayName("Should accept every supported derived action and operator")
    void shouldAcceptValid() {
        assertThat(derived(method("findByName", PEOPLE, STRING))).isEmpty();
        assertThat(derived(method("findByAgeBetween", PEOPLE, INT, INT))).isEmpty();
        assertThat(derived(method("findByNameOrderByAgeAsc", PEOPLE, STRING))).isEmpty();
        assertThat(derived(method("findByNameOrderByAgeDescNameAsc", PEOPLE, STRING))).isEmpty();
        assertThat(derived(method("findFirst3ByName", PEOPLE, STRING))).isEmpty();
        assertThat(derived(method("findFirstByName", PERSON, STRING))).isEmpty();
        assertThat(derived(method("findByNameAndAgeGreaterThan", PEOPLE, STRING, INT))).isEmpty();
        assertThat(derived(method("findByNameOrAgeLessThanEqual", PEOPLE, STRING, INT))).isEmpty();
        assertThat(derived(method("findByNameIn", PEOPLE, NAMES))).isEmpty();
        assertThat(derived(method("findByNameLike", PEOPLE, STRING))).isEmpty();
        assertThat(derived(method("findByNameStartsWith", PEOPLE, STRING))).isEmpty();
        assertThat(derived(method("findByNameIgnoreCase", PEOPLE, STRING))).isEmpty();
        assertThat(derived(method("findByNameNot", PEOPLE, STRING))).isEmpty();
        assertThat(derived(method("findByNameNull", PEOPLE))).isEmpty();
        assertThat(derived(method("findByActiveTrue", PEOPLE))).isEmpty();
        assertThat(derived(method("findByAddress_City", PEOPLE, STRING))).isEmpty();
        assertThat(derived(method("findByAddressCity", PEOPLE, STRING))).isEmpty();
        assertThat(derived(method("findAll", PEOPLE))).isEmpty();
        assertThat(derived(method("countAll", PRIMITIVE_LONG))).isEmpty();
        assertThat(derived(method("countByName", PRIMITIVE_LONG, STRING))).isEmpty();
        assertThat(derived(method("existsByName", PRIMITIVE_BOOLEAN, STRING))).isEmpty();
        assertThat(derived(method("deleteByName", VOID, STRING))).isEmpty();
        assertThat(derived(method("deleteBy", VOID))).isEmpty();
    }

    @Test
    @DisplayName("Should report MTH-001 for invalid syntax without derivative diagnostics")
    void shouldReportSyntax() {
        assertThat(derived(method("findByNameOrderBy", PEOPLE, STRING, STRING))).containsExactly("MTH-001");
        assertThat(derived(method("findAllByName", PEOPLE))).containsExactly("MTH-001");
        assertThat(derived(method("deleteByNameOrderByAge", VOID, LONG))).containsExactly("MTH-001");
        assertThat(derived(method("countFirstBy", PRIMITIVE_LONG))).containsExactly("MTH-001");
    }

    @Test
    @DisplayName("Should report MTH-002 for unknown attributes and paths")
    void shouldReportUnknownAttribute() {
        assertThat(derived(method("findByPrice", PEOPLE, DECIMAL))).containsExactly("MTH-002");
        assertThat(derived(method("findByAddress_Zip", PEOPLE, STRING))).containsExactly("MTH-002");
        assertThat(derived(method("deleteByPrice", VOID, DECIMAL))).containsExactly("MTH-002");
    }

    @Test
    @DisplayName("Should report MTH-003 for unknown static ordering attributes")
    void shouldReportUnknownOrder() {
        assertThat(derived(method("findByNameOrderByPriceAsc", PEOPLE, STRING))).containsExactly("MTH-003");
    }

    @Test
    @DisplayName("Should report MTH-004 from the operand requirements of each operator")
    void shouldReportParameterCount() {
        assertThat(derived(method("findByName", PEOPLE))).containsExactly("MTH-004");
        assertThat(derived(method("findByAgeBetween", PEOPLE, INT))).containsExactly("MTH-004");
        assertThat(derived(method("findByName", PEOPLE, STRING, STRING))).containsExactly("MTH-004");
        assertThat(derived(method("findByNameNull", PEOPLE, STRING))).containsExactly("MTH-004");
        assertThat(derived(method("findByActiveTrue", PEOPLE, BOOLEAN))).containsExactly("MTH-004");
        assertThat(derived(method("findByNameAndAge", PEOPLE, STRING))).containsExactly("MTH-004");
    }

    @Test
    @DisplayName("Should not count special parameters as operands")
    void shouldExcludeSpecialParameters() {
        assertThat(derived(method("findByName", PEOPLE, STRING, LIMIT, ORDER))).isEmpty();
        assertThat(derived(method("findByName", PEOPLE, STRING, TypeSignature.of(TypeDescriptor.of(LifecycleSignature.PAGE_REQUEST))))).isEmpty();
        assertThat(derived(method("findByName", PEOPLE, STRING, TypeSignature.of(TypeDescriptor.of(LifecycleSignature.SORT)).arrayOf()))).isEmpty();
    }

    @Test
    @DisplayName("Should report MTH-005 for incompatible operand types and operators")
    void shouldReportOperandType() {
        assertThat(derived(method("findByName", PEOPLE, LONG))).containsExactly("MTH-005");
        assertThat(derived(method("findByAgeBetween", PEOPLE, INT, STRING))).containsExactly("MTH-005");
        assertThat(derived(method("findByAgeLike", PEOPLE, STRING))).containsExactly("MTH-005");
        assertThat(derived(method("findByAgeIgnoreCase", PEOPLE, INT))).containsExactly("MTH-005");
        assertThat(derived(method("findByNameIn", PEOPLE, STRING))).containsExactly("MTH-005");
        assertThat(derived(method("deleteByName", VOID, LONG))).containsExactly("MTH-005");
    }

    @Test
    @DisplayName("Should defer type checks when the attribute is unknown or the entity is unresolved")
    void shouldDefer() {
        assertThat(derived(method("findByPrice", PEOPLE, DECIMAL))).doesNotContain("MTH-005");
        var unresolved = RepositoryFixtures.declared(List.of(), List.of(), ENTITIES, method("findByName", RepositoryFixtures.SUMMARY, LONG));
        assertThat(ids(unresolved, ValidationMode.ERROR)).doesNotContain("MTH-002", "MTH-005");
    }

    @Test
    @DisplayName("Should report MTH-006 for unsupported actions, return types and limit combinations")
    void shouldReportOperation() {
        assertThat(derived(method("findByName", VOID, STRING))).containsExactly("MTH-006");
        assertThat(derived(method("countByName", PRIMITIVE_BOOLEAN, STRING))).containsExactly("MTH-006");
        assertThat(derived(method("existsByName", PRIMITIVE_LONG, STRING))).containsExactly("MTH-006");
        assertThat(derived(method("deleteByName", PRIMITIVE_LONG, STRING))).containsExactly("MTH-006");
        assertThat(derived(method("countByName", PRIMITIVE_LONG, STRING, LIMIT))).containsExactly("MTH-006");
        assertThat(derived(method("deleteByName", VOID, STRING, ORDER))).containsExactly("MTH-006");
        assertThat(derived(method("findFirst3ByName", PEOPLE, STRING, LIMIT))).containsExactly("MTH-006");
    }

    @Test
    @DisplayName("Should ignore annotated, implemented, built-in and provider methods")
    void shouldIgnoreOtherMethods() {
        var annotated = new RepositoryMethod("findByPrice", PEOPLE, List.of(), List.of(annotation(OperationAnnotation.QUERY)), MethodKind.ABSTRACT,
                REPOSITORY_NAME);
        assertThat(derived(annotated)).isEmpty();
        var find = new RepositoryMethod("findByPrice", PEOPLE, List.of(), List.of(annotation(OperationAnnotation.FIND)), MethodKind.ABSTRACT,
                REPOSITORY_NAME);
        assertThat(derived(find)).isEmpty();
        var implemented = new RepositoryMethod("findByPrice", PEOPLE, List.of(), List.of(), MethodKind.DEFAULT, REPOSITORY_NAME);
        assertThat(derived(implemented)).isEmpty();
        var provider = new RepositoryMethod("findByPrice", PEOPLE, List.of(), List.of(new AnnotationDeclaration("org.acme.Cypher", Map.of(), true)),
                MethodKind.ABSTRACT, REPOSITORY_NAME);
        assertThat(derived(provider)).isEmpty();
        assertThat(derived(new RepositoryMethod("findById", PEOPLE, List.of(), List.of(), MethodKind.ABSTRACT, "jakarta.data.repository.CrudRepository"))).isEmpty();
    }

    @Test
    @DisplayName("Should respect validation modes and foreign providers")
    void shouldRespectModes() {
        var invalid = repository(method("findByPrice", PEOPLE, DECIMAL));
        assertThat(ids(invalid, ValidationMode.OFF)).isEmpty();
        assertThat(ids(invalid, ValidationMode.WARN)).contains("MTH-002");
        var foreign = RepositoryFixtures.repository("org.springframework", true, List.of(), Map.of(PERSON_NAME, List.of()),
                method("findByPrice", PEOPLE, DECIMAL));
        assertThat(ids(foreign, ValidationMode.ERROR)).isEmpty();
    }


}
