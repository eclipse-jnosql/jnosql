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
package org.eclipse.jnosql.mapping.validator.processor;

import jakarta.data.repository.CrudRepository;
import jakarta.data.repository.Find;
import jakarta.data.repository.First;
import jakarta.data.repository.OrderBy;
import jakarta.data.repository.Query;
import jakarta.data.repository.Repository;
import jakarta.data.repository.Param;
import jakarta.nosql.Column;
import jakarta.nosql.Entity;
import jakarta.nosql.Id;
import org.eclipse.jnosql.mapping.validator.config.ValidationMode;
import org.eclipse.jnosql.mapping.validator.diagnostic.ValidationViolation;
import org.eclipse.jnosql.mapping.validator.processor.ProcessorCompilation.Outcome;
import org.eclipse.jnosql.mapping.validator.runtime.RuntimeMappingValidator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.annotation.processing.AbstractProcessor;
import javax.annotation.processing.RoundEnvironment;
import javax.annotation.processing.SupportedAnnotationTypes;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.TypeElement;
import java.io.IOException;
import java.io.Writer;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Repository validation by the annotation processor")
class RepositoryProcessorTest {

    private static final String PERSON = "@Entity class Person { @Id String id; @Column String name; @Column int age; }";

    private static final String VALID = PERSON + """
            interface Common<T, K> extends BasicRepository<T, K> {
                @Find List<T> all();
            }
            @Repository interface People extends CrudRepository<Person, String> {
                @Find @OrderBy("name") @OrderBy("id") List<Person> ordered();
                @Find @First(10) List<Person> firstTen();
                @Find @Select("name") List<String> names();
                @Find Page<Person> page(PageRequest request);
                List<Person> findByNameOrderByAgeDesc(String name);
                @jakarta.data.repository.Query("WHERE name = :name") List<Person> byName(@Param("name") String name);
            }
            @Repository interface Generic extends Common<Person, String> { }
            """;

    private static final String INVALID = PERSON + """
            @Repository interface People extends CrudRepository<Person, String> {
                @Find @OrderBy("unknown") List<Person> ordered();
                @Find @First(0) List<Person> invalidLimit();
                List<Person> findByMissing(String value);
            }
            """;

    private static final List<String> SHARED = List.of("MOD-001", "MOD-003", "MTH-002");

    @Test
    @DisplayName("Should accept valid repositories, including inherited and generic methods")
    void shouldAcceptValid() throws Exception {
        Outcome outcome = ProcessorCompilation.compile(null, VALID);

        assertThat(outcome.jnosqlErrors()).isEmpty();
        assertThat(outcome.success()).isTrue();
    }

    @Test
    @DisplayName("Should reject invalid repositories by default and report each diagnostic once")
    void shouldRejectInvalid() throws Exception {
        Outcome outcome = ProcessorCompilation.compile(null, INVALID);

        assertThat(outcome.success()).isFalse();
        assertThat(SHARED).allSatisfy(id -> assertThat(outcome.errorsOf(id)).hasSize(1));
        assertThat(outcome.errors()).doesNotHaveDuplicates();
    }

    @Test
    @DisplayName("Should validate attributes of an entity named by a class-valued @Find")
    void shouldValidateClassValuedFind() throws Exception {
        Outcome outcome = ProcessorCompilation.compile(null, PERSON + """
                @Repository interface Custom {
                    @Find(Person.class) @OrderBy("unknown") List<Person> ordered();
                }
                """);

        assertThat(outcome.errorsOf("MOD-001")).hasSize(1);
    }

    @Test
    @DisplayName("Should report repository-level violations at the repository")
    void shouldReportRepositoryLevelViolations() throws Exception {
        Outcome outcome = ProcessorCompilation.compile(null, PERSON + """
                @Repository interface Broken extends CrudRepository<Person, String> {
                    @Find @OrderBy List<Person> blank();
                }
                """);

        assertThat(outcome.errors()).isNotEmpty();
    }

    @Test
    @DisplayName("Should only warn in WARN mode and report nothing in OFF mode")
    void shouldHonorModes() throws Exception {
        Outcome warn = ProcessorCompilation.compile("WARN", INVALID);
        Outcome off = ProcessorCompilation.compile("OFF", INVALID);

        assertThat(warn.success()).isTrue();
        assertThat(warn.warnings()).anyMatch(message -> message.contains("[JNoSQL MOD-001]"));
        assertThat(off.success()).isTrue();
        assertThat(off.warnings()).noneMatch(message -> message.contains("[JNoSQL"));
    }

    @Test
    @DisplayName("Should not judge repositories of other providers or without a JNoSQL entity")
    void shouldIsolateForeignProviders() throws Exception {
        Outcome outcome = ProcessorCompilation.compile(null, """
                class Plain { String name; }
                @Repository(provider = "Hibernate") interface Foreign extends CrudRepository<Plain, String> {
                    @Find @OrderBy("unknown") List<Plain> ordered();
                }
                @Repository interface Persistence extends CrudRepository<Plain, String> {
                    @Find @OrderBy("unknown") List<Plain> ordered();
                }
                """);

        assertThat(outcome.jnosqlErrors()).isEmpty();
    }

    @Test
    @DisplayName("Should validate repositories against entities compiled in another module")
    void shouldReadEntitiesFromAnotherModule() throws Exception {
        Outcome outcome = ProcessorCompilation.compileAgainst(null, "Person",
                "@Entity public class Person { @Id public String id; @Column public String name; }",
                "@Repository interface People extends CrudRepository<dependency.Person, String> { "
                        + "@Find @OrderBy(\"unknown\") List<dependency.Person> ordered(); }");

        assertThat(outcome.errorsOf("MOD-001")).hasSize(1);
    }

    @Test
    @DisplayName("Should defer a repository whose entity is generated in a later round and report once")
    void shouldDeferUnresolvedTypes() throws Exception {
        Outcome outcome = ProcessorCompilation.compile(null, """
                @Repository interface Generating extends CrudRepository<Generated, String> {
                    @Find @OrderBy("missing") List<Generated> all();
                }
                """, new EntityGenerator());

        assertThat(outcome.errorsOf("MOD-001")).hasSize(1);
    }

    @SupportedAnnotationTypes("*")
    private static final class EntityGenerator extends AbstractProcessor {

        private boolean generated;

        @Override
        public SourceVersion getSupportedSourceVersion() {
            return SourceVersion.latestSupported();
        }

        @Override
        public boolean process(Set<? extends TypeElement> annotations, RoundEnvironment round) {
            if (!generated) {
                generated = true;
                try (Writer writer = processingEnv.getFiler().createSourceFile("app.Generated").openWriter()) {
                    writer.write("package app; @jakarta.nosql.Entity public class Generated { "
                            + "@jakarta.nosql.Id public String id; @jakarta.nosql.Column public String name; }");
                } catch (IOException exception) {
                    throw new IllegalStateException(exception);
                }
            }
            return false;
        }
    }

    @Test
    @DisplayName("Should report the same diagnostics at compile time and at startup")
    void shouldBeConsistentWithStartup() throws Exception {
        Set<String> compiled = ProcessorCompilation.compile(null, INVALID).jnosqlErrors().stream()
                .map(RepositoryProcessorTest::withoutLocation).collect(Collectors.toSet());
        Set<String> started = RuntimeMappingValidator.of(ValidationMode.ERROR).validateRepositories(List.of(Invalid.class)).stream()
                .map(ValidationViolation::message).collect(Collectors.toSet());

        assertThat(compiled).isNotEmpty().containsExactlyInAnyOrderElementsOf(started);
    }

    private static String withoutLocation(String message) {
        return message.substring(message.indexOf("[JNoSQL"));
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
    interface Invalid extends CrudRepository<Person, String> {
        @Find
        @OrderBy("unknown")
        List<Person> ordered();

        @Find
        @First(0)
        List<Person> invalidLimit();

        List<Person> findByMissing(String value);
    }
}
