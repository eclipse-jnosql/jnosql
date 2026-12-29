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

import org.eclipse.jnosql.mapping.validator.processor.ProcessorCompilation.Outcome;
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

    private static String named(String annotation, String from, String attribute) {
        return "@Entity" + annotation + " class Product { @Id String id; @Column java.math.BigDecimal price; }"
                + "@Repository interface Products extends CrudRepository<Product, String> {"
                + " @jakarta.data.repository.Query(\"" + from + " WHERE " + attribute + " > :minimum\")"
                + " List<Product> find(java.math.BigDecimal minimum); }";
    }

    @Test
    @DisplayName("Should resolve a query entity by its logical name for every @Entity configuration")
    void shouldResolveLogicalNames() throws Exception {
        for (String[] declaration : new String[][]{{"", "Product"}, {"(\"inventory\")", "Product"},
                {"(name = \"CatalogItem\")", "CatalogItem"}, {"(value = \"inventory\", name = \"CatalogItem\")", "CatalogItem"}}) {
            Outcome valid = ProcessorCompilation.compile(null, named(declaration[0], "FROM " + declaration[1], "price"));
            Outcome invalid = ProcessorCompilation.compile(null, named(declaration[0], "FROM " + declaration[1], "missing"));

            assertThat(valid.jnosqlErrors()).as(declaration[0]).isEmpty();
            assertThat(invalid.errorsOf("QRY-003")).as(declaration[0]).hasSize(1);
        }
    }

    @Test
    @DisplayName("Should keep inferring the entity and accept the physical name as a runtime alias")
    void shouldInferAndAcceptPhysicalNames() throws Exception {
        String declaration = "(value = \"inventory\", name = \"CatalogItem\")";

        assertThat(ProcessorCompilation.compile(null, named(declaration, "", "price")).jnosqlErrors()).isEmpty();
        assertThat(ProcessorCompilation.compile(null, named(declaration, "", "missing")).errorsOf("QRY-003")).hasSize(1);
        assertThat(ProcessorCompilation.compile(null, named(declaration, "FROM inventory", "price")).jnosqlErrors()).isEmpty();
    }

    @Test
    @DisplayName("Should prefer a logical name over an unrelated class and skip ambiguous names")
    void shouldPreferLogicalAndSkipAmbiguous() throws Exception {
        String code = "@Entity(name = \"Other\") class Product { @Id String id; @Column int price; }"
                + "@Entity(\"others\") class Other { @Id String id; @Column int stock; }"
                + "@Entity(name = \"Twin\") class A { @Id String id; @Column int a; }"
                + "@Entity(name = \"Twin\") class B { @Id String id; @Column int b; }"
                + "@Repository interface Products extends CrudRepository<Product, String> {"
                + " @jakarta.data.repository.Query(\"FROM Other WHERE price > 1\") List<Product> logical();"
                + " @jakarta.data.repository.Query(\"FROM Other WHERE stock > 1\") List<Product> collides();"
                + " @jakarta.data.repository.Query(\"FROM Twin WHERE nothing > 1\") List<Product> ambiguous();"
                + " @jakarta.data.repository.Find List<A> firstTwin(); @jakarta.data.repository.Find List<B> secondTwin(); }";

        Outcome outcome = ProcessorCompilation.compile(null, code);

        assertThat(outcome.errorsOf("QRY-003")).hasSize(1).allMatch(message -> message.contains("stock"));
        assertThat(outcome.errorsOf("QRY-002")).hasSize(1).allMatch(message -> message.contains("Twin"));
        assertThat(outcome.jnosqlErrors()).hasSize(2);
    }

    @Test
    @DisplayName("Should skip attributes when logical and physical names disagree, and still report syntax")
    void shouldSkipConflictingNames() throws Exception {
        String code = "@Entity(value = \"inventory\", name = \"CatalogItem\") class Stock { @Id String id; @Column int price; }"
                + "@Entity(value = \"CatalogItem\", name = \"WarehouseItem\") class Depot { @Id String id; @Column int capacity; }"
                + "@Repository interface Stocks extends CrudRepository<Stock, String> {"
                + " @jakarta.data.repository.Query(\"FROM WarehouseItem WHERE capacity > 1\") List<Depot> known();"
                + " @jakarta.data.repository.Query(\"FROM CatalogItem WHERE missing > 1\") List<Stock> conflict();"
                + " @jakarta.data.repository.Query(\"FROM catalogitem WHERE missing > 1\") List<Stock> insensitive();"
                + " @jakarta.data.repository.Query(\"FROM WarehouseItem WHERE missing > 1\") List<Stock> logical();"
                + " @jakarta.data.repository.Query(\"FROM inventory WHERE missing > 1\") List<Stock> physical();"
                + " @jakarta.data.repository.Query(\"FROM CatalogItem WHERE\") List<Stock> broken(); }";

        Outcome outcome = ProcessorCompilation.compile(null, code);

        assertThat(outcome.errorsOf("QRY-003")).hasSize(3);
        assertThat(outcome.errorsOf("QRY-001")).hasSize(1);
        assertThat(outcome.jnosqlErrors()).hasSize(4).noneMatch(message -> message.contains("QRY-002") || message.contains("QRY-006"));
    }

    @Test
    @DisplayName("Should report nothing for a conflicting name, in every mode")
    void shouldNotReportConflictingNames() throws Exception {
        String code = "@Entity(value = \"inventory\", name = \"CatalogItem\") class Stock { @Id String id; @Column int price; }"
                + "@Entity(value = \"CatalogItem\", name = \"WarehouseItem\") class Depot { @Id String id; @Column int capacity; }"
                + "@Repository interface Stocks extends CrudRepository<Stock, String> {"
                + " @jakarta.data.repository.Query(\"FROM CatalogItem WHERE missing > 'text'\") List<Stock> conflict();"
                + " @jakarta.data.repository.Query(\"FROM WarehouseItem WHERE capacity > 1\") List<Depot> known(); }";

        for (String mode : new String[]{null, "WARN", "OFF"}) {
            Outcome outcome = ProcessorCompilation.compile(mode, code);

            assertThat(outcome.success()).as(String.valueOf(mode)).isTrue();
            assertThat(outcome.jnosqlErrors()).as(String.valueOf(mode)).isEmpty();
            assertThat(outcome.warnings()).as(String.valueOf(mode)).noneMatch(message -> message.contains("[JNoSQL"));
        }
    }

    @Test
    @DisplayName("Should honor modes for a logical entity name")
    void shouldHonorModesForLogicalNames() throws Exception {
        String code = named("(name = \"CatalogItem\")", "FROM CatalogItem", "missing");

        assertThat(ProcessorCompilation.compile("WARN", code).warnings()).anyMatch(message -> message.contains("[JNoSQL QRY-003]"));
        assertThat(ProcessorCompilation.compile("OFF", code).warnings()).noneMatch(message -> message.contains("[JNoSQL"));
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
    @DisplayName("Should keep inherited methods that a child only overloads")
    void shouldNotHideOverloadedInheritedMethods() throws Exception {
        Outcome outcome = ProcessorCompilation.compile(null, PERSON + """
                interface Base extends BasicRepository<Person, String> {
                    @Find @OrderBy("missing") List<Person> lookup(String name);
                }
                @Repository interface Overloading extends Base {
                    @Find List<Person> lookup(int age);
                }
                """);

        assertThat(outcome.errorsOf("MOD-001")).hasSize(1);
    }
}
