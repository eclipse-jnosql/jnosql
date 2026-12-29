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

import org.eclipse.jnosql.mapping.validator.invocation.QueryInvocationRules;
import org.eclipse.jnosql.mapping.validator.processor.QueryInspectionTest.Outcome;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.tools.Diagnostic;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Compile-time template and fluent query validation")
class QueryValidationTest {

    private static final String MODEL = """
            @Embeddable class Address { @Column String city; }
            @MappedSuperclass class Audited { @Column String createdBy; }
            @Entity class Product extends Audited {
                @Id String id; @Column String name; @Column BigDecimal price; @Column int stock; @Column Address address;
            }
            @Entity record Label(@Id String id, @Column String text) { }
            @Entity class Article { @Id String id; @Column String author; @Column int year; @Column String title; }
            @Entity class SensorReading { @Id String id; @Column String sensor; @Column double value; @Column java.time.Instant time; }
            class Other { Other query(String text) { return this; } Other where(String name) { return this; } }
            """;

    private static Outcome compile(String mode, String code) throws Exception {
        return QueryInspectionTest.compile(mode, QueryInvocationRules.rules(), null, MODEL + code);
    }

    private static Outcome compile(String code) throws Exception {
        return compile(null, code);
    }

    @Test
    @DisplayName("Should accept valid queries through every template specialization")
    void shouldAcceptValidQueries() throws Exception {
        Outcome outcome = compile("""
                class Service {
                    static final String PREFIX = "FROM Product WHERE ";
                    static final String QUERY = PREFIX + "price > :minimum";
                    Template template; KeyValueTemplate keyValue; DocumentTemplate document;
                    VectorTemplate vector; TimeSeriesTemplate series;
                    void run() {
                        template.query("FROM Product WHERE price > :minimum");
                        keyValue.query(QUERY); document.query(QUERY); vector.query(QUERY); series.query(QUERY);
                        document.typedQuery("FROM Product WHERE address.city = 'Lisbon' AND createdBy = :user", Product.class);
                        template.query(\"\"\"
                                FROM Product
                                WHERE name = :name
                                \"\"\");
                        template.query("FROM Label WHERE text = :text");
                    }
                }
                """);

        assertThat(outcome.messages(Diagnostic.Kind.ERROR)).isEmpty();
        assertThat(outcome.success()).isTrue();
    }

    @Test
    @DisplayName("Should reject a query that is not valid Jakarta Query")
    void shouldRejectInvalidSyntax() throws Exception {
        Outcome outcome = compile("class Service { Template template; void run() { template.query(\"FROM Product WHERE price >\"); } }");

        assertThat(outcome.success()).isFalse();
        assertThat(outcome.messages(Diagnostic.Kind.ERROR)).singleElement().satisfies(message -> assertThat(message)
                .contains("[JNoSQL QRY-001]", "not valid Jakarta Query"));
    }

    @Test
    @DisplayName("Should reject unknown attributes in every specialization and name the entity")
    void shouldRejectUnknownAttributes() throws Exception {
        Outcome outcome = compile("""
                class Service {
                    KeyValueTemplate keyValue; DocumentTemplate document; VectorTemplate vector; TimeSeriesTemplate series;
                    void run() {
                        keyValue.query("FROM Product WHERE nonexistentAttribute = :value");
                        document.query("FROM Product WHERE address.country = :value");
                        vector.query("FROM Product WHERE missing = 1");
                        series.query("FROM Product WHERE name = :name AND absent = 2");
                    }
                }
                """);

        assertThat(outcome.success()).isFalse();
        assertThat(outcome.messages(Diagnostic.Kind.ERROR)).hasSize(4)
                .allSatisfy(message -> assertThat(message).contains("[JNoSQL QRY-003]", "not a persistent attribute of Product"))
                .anySatisfy(message -> assertThat(message).contains("'nonexistentAttribute'"))
                .anySatisfy(message -> assertThat(message).contains("'address.country'"));
    }

    @Test
    @DisplayName("Should reject a literal that does not match the attribute type")
    void shouldRejectIncompatibleOperands() throws Exception {
        Outcome outcome = compile("class Service { Template template; void run() { template.query(\"FROM Product WHERE stock LIKE '1%'\"); } }");

        assertThat(outcome.success()).isFalse();
        assertThat(outcome.messages(Diagnostic.Kind.ERROR)).singleElement().satisfies(message -> assertThat(message)
                .contains("[JNoSQL QRY-006]", "stock"));
    }

    @Test
    @DisplayName("Should skip dynamic queries, unresolved entities and unrelated query methods")
    void shouldSkipWhatIsNotStaticallyKnown() throws Exception {
        Outcome outcome = compile("""
                class Service {
                    Template template; Other other;
                    void run(String dynamic) {
                        template.query(dynamic);
                        template.query("FROM Product WHERE " + dynamic);
                        template.query("FROM Unknown WHERE anything = 1");
                        other.query("FROM Product WHERE nonexistentAttribute = 1");
                    }
                }
                """);

        assertThat(outcome.messages(Diagnostic.Kind.ERROR)).isEmpty();
        assertThat(outcome.success()).isTrue();
    }

    @Test
    @DisplayName("Should validate the attributes of direct fluent chains, with or without a terminal operation")
    void shouldValidateFluentAttributes() throws Exception {
        Outcome outcome = compile("""
                class Service {
                    static final String PRICE = "price";
                    static final String MISSING = "missing";
                    Template template; DocumentTemplate document;
                    void run() {
                        template.select(Product.class).where("price").gt(100).and("stock").gt(0).result();
                        template.select(Product.class).where("address.city").eq("x").or("createdBy").eq("y");
                        document.select(Label.class).where("text").eq("x");
                        template.select(Product.class).where(PRICE).gt(1);
                        template.select(Product.class).where("name").eq("n").and("bad1").eq(1).or("bad2").eq(2);
                        template.select(Product.class).where(MISSING).eq(1);
                        template.select(Product.class).where("id").eq("1").orderBy("bad3").asc();
                        template.select(Product.class).orderBy("bad4").asc();
                    }
                }
                """);

        assertThat(outcome.success()).isFalse();
        assertThat(outcome.messages(Diagnostic.Kind.ERROR)).hasSize(5)
                .allSatisfy(message -> assertThat(message).contains("[JNoSQL QRY-003]", "not a persistent attribute of Product"))
                .anySatisfy(message -> assertThat(message).contains("'bad1'"))
                .anySatisfy(message -> assertThat(message).contains("'bad2'"))
                .anySatisfy(message -> assertThat(message).contains("'missing'"))
                .anySatisfy(message -> assertThat(message).contains("'bad3'"))
                .anySatisfy(message -> assertThat(message).contains("'bad4'"));
    }

    @Test
    @DisplayName("Should skip fluent attributes whose name or entity is not statically known")
    void shouldSkipUnresolvedFluentContext() throws Exception {
        Outcome outcome = compile("""
                class Service {
                    Template template; Other other;
                    void run(String name, Class<Product> type) {
                        template.select(Product.class).where(name).eq(1);
                        template.select(type).where("missing").eq(1);
                        var from = template.select(Product.class);
                        from.where("missing").eq(1);
                        other.where("missing").where("missing");
                    }
                }
                """);

        assertThat(outcome.messages(Diagnostic.Kind.ERROR)).isEmpty();
        assertThat(outcome.success()).isTrue();
    }

    @Test
    @DisplayName("Should validate vector and time-series chains with the shared attribute rule, ignoring non-attribute arguments")
    void shouldValidateSpecializedFluentAttributes() throws Exception {
        Outcome outcome = compile("""
                class Service {
                    static final String AUTHOR = "author";
                    VectorTemplate vector; TimeSeriesTemplate series; Other other;
                    void run(float[] embedding, String dynamic) {
                        vector.search(Article.class).vector(embedding).where("author").eq("Otavio").and("year").gte(2024).threshold(0.5f).limit(5).result();
                        vector.search(Article.class).vector(embedding).where(AUTHOR).eq("x").or("title").eq("y");
                        vector.search(Article.class).vector(embedding).where("vector").eq("x").and("vbad2").eq(1).or("vbad3").eq(2);
                        vector.search(Article.class).vector(embedding).where(dynamic).eq(1);
                        series.select(SensorReading.class).where("sensor").eq("sensor-1").last(java.time.Duration.ofHours(24)).latest(10);
                        series.select(SensorReading.class).where("sensor").eq("s").and("value").gte(1).since(java.time.Instant.EPOCH).earliest(3);
                        series.select(SensorReading.class).where("sbad1").eq("s").and("sbad2").eq(1).last(java.time.Duration.ofDays(1)).latest(1);
                        series.select(SensorReading.class).orderBy("sbad3").asc().orderBy("time").desc().latest(2);
                        series.select(SensorReading.class).where("sensor").eq("s").orderBy("sbad4").desc();
                        series.select(SensorReading.class).last(java.time.Duration.ZERO).and("sbad5");
                        other.where("missing").where("missing");
                    }
                }
                """);

        assertThat(outcome.success()).isFalse();
        assertThat(outcome.messages(Diagnostic.Kind.ERROR)).hasSize(8)
                .allSatisfy(message -> assertThat(message).contains("[JNoSQL QRY-003]"))
                .anySatisfy(message -> assertThat(message).contains("'sbad5'", "SensorReading"))
                .anySatisfy(message -> assertThat(message).contains("'vector'", "Article"))
                .anySatisfy(message -> assertThat(message).contains("'vbad2'", "Article"))
                .anySatisfy(message -> assertThat(message).contains("'vbad3'", "Article"))
                .anySatisfy(message -> assertThat(message).contains("'sbad1'", "SensorReading"))
                .anySatisfy(message -> assertThat(message).contains("'sbad2'", "SensorReading"))
                .anySatisfy(message -> assertThat(message).contains("'sbad3'", "SensorReading"))
                .anySatisfy(message -> assertThat(message).contains("'sbad4'", "SensorReading"));
    }

    @Test
    @DisplayName("Should keep the entity through parentheses, inherited implementations, typed queries and decimal constants")
    void shouldResolveEntityContextRobustly() throws Exception {
        Outcome outcome = compile("""
                abstract class Base { public Query query(String text) { return null; } }
                abstract class Custom extends Base implements Template { }
                class Service {
                    static final String DECIMAL = "FROM Product WHERE dbad = " + 1.5;
                    Template template; DocumentTemplate document;
                    void run(Custom custom) {
                        (template.select(Product.class)).where("pbad1").eq(1);
                        (template.select(Product.class).where("name").eq("x")).and("pbad2").eq(1);
                        template.select((Product.class)).where("pbad3").eq(1);
                        custom.query("FROM Product WHERE ibad = 1");
                        template.query(DECIMAL);
                        document.typedQuery("WHERE tbad = 1", Product.class);
                        document.typedQuery("WHERE price > 1", Product.class);
                        document.typedQuery("WHERE anything = 1", Object.class);
                        template.select(Product.class).where("name.xbad").eq(1);
                        template.select(Product.class).where("address.city").eq("x").and("address.cbad").eq(1);
                    }
                }
                """);

        assertThat(outcome.success()).isFalse();
        assertThat(outcome.messages(Diagnostic.Kind.ERROR)).hasSize(8)
                .anySatisfy(message -> assertThat(message).contains("'pbad1'"))
                .anySatisfy(message -> assertThat(message).contains("'pbad2'"))
                .anySatisfy(message -> assertThat(message).contains("'pbad3'"))
                .anySatisfy(message -> assertThat(message).contains("'ibad'"))
                .anySatisfy(message -> assertThat(message).contains("'dbad'"))
                .anySatisfy(message -> assertThat(message).contains("'tbad'"))
                .anySatisfy(message -> assertThat(message).contains("'name.xbad'"))
                .anySatisfy(message -> assertThat(message).contains("'address.cbad'"));
    }

    @Test
    @DisplayName("Should resolve the logical entity name and validate each declaration of the entity names")
    void shouldResolveLogicalEntityNames() throws Exception {
        Outcome outcome = compile("""
                @Entity class Plain { @Id String id; @Column String alpha; }
                @Entity("inventory") class Stocked { @Id String id; @Column String beta; }
                @Entity(name = "CatalogItem") class Listed { @Id String id; @Column String gamma; }
                @Entity(value = "warehouse", name = "Goods") class Shelved { @Id String id; @Column String delta; }
                class Service {
                    Template template; DocumentTemplate document;
                    void run() {
                        template.query("FROM Plain WHERE alpha = 1 AND bad1 = 1");
                        template.query("FROM Stocked WHERE beta = 1 AND bad2 = 1");
                        template.query("FROM CatalogItem WHERE gamma = 1 AND bad3 = 1");
                        document.typedQuery("FROM Goods WHERE delta = 1 AND bad4 = 1", Shelved.class);
                        template.query("FROM Stocked WHERE beta = 1");
                        template.query("FROM CatalogItem WHERE gamma = 1");
                        template.query("FROM Goods WHERE delta = 1");
                        template.select(Listed.class).where("gamma").eq(1).and("bad5").eq(1);
                    }
                }
                """);

        assertThat(outcome.success()).isFalse();
        assertThat(outcome.messages(Diagnostic.Kind.ERROR)).hasSize(5)
                .anySatisfy(message -> assertThat(message).contains("'bad1'", "Plain"))
                .anySatisfy(message -> assertThat(message).contains("'bad2'", "Stocked"))
                .anySatisfy(message -> assertThat(message).contains("'bad3'", "Listed"))
                .anySatisfy(message -> assertThat(message).contains("'bad4'", "Shelved"))
                .anySatisfy(message -> assertThat(message).contains("'bad5'", "Listed"));
    }

    @Test
    @DisplayName("Should leave a name unresolved when its logical and physical lookups disagree, and accept the runtime physical lookup")
    void shouldPreferLogicalNamesOverCollisions() throws Exception {
        Outcome outcome = compile("""
                @Entity(name = "Box") class Parcel { @Id String id; @Column String weight; }
                @Entity(name = "Crate") class Box { @Id String id; @Column String volume; }
                @Entity("shelf") class Rack { @Id String id; @Column String slots; }
                class Goods { }
                class Service {
                    Template template;
                    void run() {
                        template.query("FROM Box WHERE weight = 1");
                        template.query("FROM Crate WHERE volume = 1");
                        template.query("FROM Box WHERE volume = 1");
                        template.query("FROM shelf WHERE slots = 1");
                        template.query("FROM SHELF WHERE slotz = 1");
                        template.query("FROM Goods WHERE anything = 1");
                    }
                }
                """);

        assertThat(outcome.success()).isFalse();
        assertThat(outcome.messages(Diagnostic.Kind.ERROR)).hasSize(1)
                .anySatisfy(message -> assertThat(message).contains("'slotz'", "Rack"));
    }

    @Test
    @DisplayName("Should validate against a name only when logical and physical lookups agree, and still report syntax")
    void shouldSkipConflictingLogicalAndPhysicalNames() throws Exception {
        Outcome outcome = compile("""
                @Entity(value = "inventory", name = "CatalogItem") class Stock { @Id String id; @Column String price; }
                @Entity(value = "CatalogItem", name = "WarehouseItem") class Depot { @Id String id; @Column String capacity; }
                class Service {
                    Template template;
                    void run() {
                        template.query("FROM CatalogItem WHERE missing = 1");
                        template.typedQuery("FROM CatalogItem WHERE missing = 1", Stock.class);
                        template.query("FROM catalogitem WHERE missing = 1");
                        template.query("FROM WarehouseItem WHERE capacity = 1");
                        template.query("FROM WarehouseItem WHERE missing = 1");
                        template.query("FROM inventory WHERE missing = 1");
                        template.query("FROM CatalogItem WHERE");
                    }
                }
                """);

        assertThat(outcome.messages(Diagnostic.Kind.ERROR)).hasSize(4)
                .anySatisfy(message -> assertThat(message).contains("'missing'", "Stock"))
                .anySatisfy(message -> assertThat(message).contains("'missing'", "Depot"))
                .anySatisfy(message -> assertThat(message).contains("QRY-001"));
    }

    @Test
    @DisplayName("Should leave an ambiguous logical name unresolved and apply the names of inheritance subclasses")
    void shouldSkipAmbiguousNamesAndHandleInheritance() throws Exception {
        Outcome outcome = compile("""
                @Entity(name = "Twin") class First { @Id String id; @Column String one; }
                @Entity(name = "Twin") class Second { @Id String id; @Column String two; }
                @Entity @jakarta.nosql.Inheritance class Animal { @Id String id; @Column String legs; }
                @Entity("kennel") @jakarta.nosql.DiscriminatorValue("D") class Dog extends Animal { @Column String breed; }
                class Service {
                    Template template;
                    void run() {
                        template.query("FROM Twin WHERE anything = 1");
                        template.query("FROM Dog WHERE legs = 1 AND breed = 'x'");
                        template.query("FROM Dog WHERE wings = 1");
                        template.query("FROM kennel WHERE wings = 1");
                    }
                }
                """);

        assertThat(outcome.success()).isFalse();
        assertThat(outcome.messages(Diagnostic.Kind.ERROR)).singleElement()
                .satisfies(message -> assertThat(message).contains("'wings'", "Dog"));
    }

    @Test
    @DisplayName("Should report with WARN without failing and report nothing with OFF")
    void shouldHonourModes() throws Exception {
        String code = "class Service { Template template; void run() { template.query(\"FROM Product WHERE missing = 1\");"
                + " template.select(Product.class).where(\"absent\").eq(1); } }";

        Outcome warned = compile("WARN", code);
        Outcome disabled = compile("OFF", code);

        assertThat(warned.success()).isTrue();
        assertThat(warned.messages(Diagnostic.Kind.WARNING)).filteredOn(message -> message.contains("[JNoSQL QRY-003]")).hasSize(2);
        assertThat(disabled.success()).isTrue();
        assertThat(disabled.diagnostics()).noneMatch(item -> item.getMessage(null).contains("[JNoSQL"));
    }

    @Test
    @DisplayName("Should keep reporting entity validation errors next to the query validation")
    void shouldKeepEntityValidation() throws Exception {
        Outcome outcome = compile("@Entity class Broken { String name; }\n"
                + "class Service { Template template; void run() { template.query(\"FROM Product WHERE missing = 1\"); } }");

        assertThat(outcome.messages(Diagnostic.Kind.ERROR)).anySatisfy(message -> assertThat(message).contains("[JNoSQL ENT-001]"));
    }
}
