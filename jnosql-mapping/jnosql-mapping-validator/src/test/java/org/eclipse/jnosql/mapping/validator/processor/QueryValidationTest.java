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
