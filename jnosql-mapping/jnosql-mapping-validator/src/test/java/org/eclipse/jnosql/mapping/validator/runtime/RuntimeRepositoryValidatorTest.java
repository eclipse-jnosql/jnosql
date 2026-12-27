/*
 *  Copyright (c) 2026 Contributors to the Eclipse Foundation
 *   All rights reserved. This program and the accompanying materials
 *   are made available under the terms of the Eclipse Public License v1.0
 *   and Apache License v2.0 which accompanies this distribution.
 *   The Eclipse Public License is available at http://www.eclipse.org/legal/epl-v10.html
 *   and the Apache License v2.0 is available at http://www.opensource.org/licenses/apache2.0.php.
 *
 *   You may elect to redistribute this code under either of these licenses.
 *
 *   Contributors:
 *
 *   Otavio Santana
 */
package org.eclipse.jnosql.mapping.validator.runtime;

import jakarta.data.page.Page;
import jakarta.data.page.PageRequest;
import jakarta.data.repository.BasicRepository;
import jakarta.data.repository.CrudRepository;
import jakarta.data.repository.Find;
import jakarta.data.repository.First;
import jakarta.data.repository.OrderBy;
import jakarta.data.repository.Param;
import jakarta.data.repository.Query;
import jakarta.data.repository.Repository;
import jakarta.data.repository.Select;
import jakarta.nosql.Column;
import jakarta.nosql.Entity;
import jakarta.nosql.Id;
import org.eclipse.jnosql.mapping.validator.config.ValidationMode;
import org.eclipse.jnosql.mapping.validator.diagnostic.ValidationViolation;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Runtime repository validation")
class RuntimeRepositoryValidatorTest {

    private final RuntimeMappingValidator validator = RuntimeMappingValidator.of(ValidationMode.ERROR);

    @Test
    @DisplayName("Should accept valid repositories: built-in, custom, generic and annotated")
    void shouldAcceptValidRepositories() {
        List<ValidationViolation> violations = validator.validateRepositories(List.of(ValidPeople.class, ValidGeneric.class,
                ValidAnnotated.class, ForeignPeople.class, NotARepository.class));

        assertThat(violations).isEmpty();
    }

    @Test
    @DisplayName("Should keep inherited methods that are only overloaded by a child")
    void shouldNotHideOverloadedInheritedMethods() {
        List<ValidationViolation> violations = validator.validateRepositories(List.of(Overloading.class));

        assertThat(violations).extracting(ValidationViolation::ruleId).contains("MOD-001");
    }

    @Test
    @DisplayName("Should validate attributes of an entity named by a class-valued @Find")
    void shouldValidateClassValuedFind() {
        List<ValidationViolation> violations = validator.validateRepositories(List.of(ClassValued.class));

        assertThat(violations).extracting(ValidationViolation::ruleId).contains("MOD-001");
    }

    @Test
    @DisplayName("Should report modifier, derived and annotated query rules")
    void shouldReportInvalidRepositories() {
        List<ValidationViolation> violations = validator.validateRepositories(List.of(InvalidPeople.class));

        assertThat(violations).extracting(ValidationViolation::ruleId).contains("MOD-001", "MOD-003", "MTH-002", "QRY-003");
        assertThat(violations).isSorted().doesNotHaveDuplicates();
        assertThat(violations).allSatisfy(violation -> assertThat(violation.message()).startsWith("[JNoSQL "));
    }

    @Test
    @DisplayName("Should report the same diagnostics in WARN mode and none in OFF mode")
    void shouldHonorModes() {
        assertThat(RuntimeMappingValidator.of(ValidationMode.WARN).validateRepositories(List.of(InvalidPeople.class)))
                .extracting(ValidationViolation::ruleId).contains("MOD-001");
        assertThat(RuntimeMappingValidator.of(ValidationMode.OFF).validateRepositories(List.of(InvalidPeople.class))).isEmpty();
    }

    @Test
    @DisplayName("Should not read repositories when validation is off")
    void shouldNotReadWhenOff() {
        assertThat(RuntimeMappingValidator.of(ValidationMode.OFF).validateRepositories(java.util.Arrays.asList((Class<?>) null))).isEmpty();
    }

    @Test
    @DisplayName("Should be deterministic")
    void shouldBeDeterministic() {
        assertThat(validator.validateRepositories(List.of(InvalidPeople.class, ValidPeople.class)))
                .isEqualTo(validator.validateRepositories(List.of(ValidPeople.class, InvalidPeople.class, InvalidPeople.class)));
    }

    @Entity
    public static class Person {
        @Id
        String id;
        @Column
        String name;
        @Column
        int age;
    }

    @Repository
    interface ValidPeople extends CrudRepository<Person, String> {
        @Find
        @OrderBy("name")
        @OrderBy("id")
        List<Person> ordered();

        @Find
        @First(10)
        List<Person> firstTen();

        @Find
        @Select("name")
        List<String> names();

        @Find
        Page<Person> page(PageRequest request);

        List<Person> findByNameOrderByAgeDesc(String name);
    }

    interface Common<T, K> extends BasicRepository<T, K> {
        @Find
        List<T> all();
    }

    interface HiddenBase extends BasicRepository<Person, String> {
        @Find
        @OrderBy("missing")
        List<Person> lookup(String name);
    }

    @Repository
    interface ClassValued {
        @Find(Person.class)
        @OrderBy("unknown")
        List<Person> ordered();
    }

    @Repository
    interface Overloading extends HiddenBase {
        @Find
        List<Person> lookup(int age);
    }

    @Repository
    interface ValidGeneric extends Common<Person, String> {
    }

    @Repository
    interface ValidAnnotated extends BasicRepository<Person, String> {
        @Query("WHERE name = :name")
        List<Person> byName(@Param("name") String name);
    }

    @Repository(provider = "Hibernate")
    interface ForeignPeople extends CrudRepository<Person, String> {
        @Find
        @OrderBy("unknown")
        List<Person> ordered();
    }

    interface NotARepository {
        @OrderBy("unknown")
        List<Person> ordered();
    }

    @Repository
    interface InvalidPeople extends CrudRepository<Person, String> {
        @Find
        @OrderBy("unknown")
        List<Person> ordered();

        @Find
        @First(0)
        List<Person> invalidLimit();

        List<Person> findByMissing(String value);

        @Query("WHERE missing = :value")
        List<Person> annotated(@Param("value") String value);
    }
}
