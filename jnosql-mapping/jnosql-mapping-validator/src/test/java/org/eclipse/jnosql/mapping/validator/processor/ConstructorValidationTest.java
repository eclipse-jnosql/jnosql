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

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Constructor validation (CTR) through the annotation processor")
class ConstructorValidationTest {

    @Test
    @DisplayName("Should accept supported constructors, overloads, records and every visibility")
    void shouldAcceptSupportedConstructors() throws Exception {
        var outcome = ProcessorCompilation.compile(null, """
                @Entity class Overloaded { @Id String id; @Column String name;
                    Overloaded() { } Overloaded(String name) { this.name = name; } }
                @Entity class Both { @Id String id; @Column String name;
                    Both() { } Both(@Id String id, @Column("name") String name) { } }
                @Entity class Immutable { @Id private final String id; @Column private final String name;
                    Immutable(@Id String id, @Column("name") String name) { this.id = id; this.name = name; }
                    Immutable(String id) { this(id, null); } }
                @Entity class Hidden { @Id String id; private Hidden() { } }
                @Entity class PackagePrivate { @Id String id; @Column String name;
                    PackagePrivate(@Id String id, @Column("name") String name) { } }
                @Entity record Canonical(@Id String id, @Column String name) { }
                @Entity record Compact(@Id String id, @Column String name) {
                    Compact { Objects.requireNonNull(id); } }
                @Entity record Renamed(@Id String id, @Column("label") String name) { }
                @Entity abstract class Root { @Id String id; Root(String id) { } }
                @MappedSuperclass abstract class Base { @Id String id; @Column String created; Base(String id) { } }
                @Entity class Child extends Base { @Column String name;
                    Child(@Id String id, @Column("created") String created, @Column("name") String name) {
                        super(id); } }
                @Entity class Outer { @Id String id; static class Nested { } }
                """);

        assertThat(outcome.errors()).isEmpty();
        assertThat(outcome.warnings()).isEmpty();
    }

    @Test
    @DisplayName("Should report CTR-001 when no constructor is no-argument or annotated")
    void shouldReportMissingConstructor() throws Exception {
        var outcome = ProcessorCompilation.compile(null, """
                @Entity class Product { @Id private String id;
                    Product(String id) { this.id = id; }
                    Product(String id, String name) { this.id = id; } }
                @Entity record Plain(@Id String id) { Plain(String id, String extra) { this(id); } }
                @Entity record Unmapped(String id, String name) { }
                """);

        assertThat(outcome.errorsOf("CTR-001")).hasSize(2)
                .anyMatch(message -> message.contains("Entity Product declares no usable persistence constructor:"
                        + " Product(String), Product(String, String)."))
                .anyMatch(message -> message.contains("Entity Unmapped"));
    }

    @Test
    @DisplayName("Should report CTR-002 naming the competing constructors")
    void shouldReportMultipleAnnotatedConstructors() throws Exception {
        var outcome = ProcessorCompilation.compile(null, """
                @Entity class Product { @Id private final String id; @Column private final String name;
                    Product(@Id String id) { this.id = id; this.name = null; }
                    Product(@Id String id, @Column String name) { this.id = id; this.name = name; } }
                """);

        assertThat(outcome.success()).isFalse();
        assertThat(outcome.errorsOf("CTR-002")).singleElement().asString()
                .contains("Entity Product declares multiple annotated persistence constructors:"
                        + " Product(String), Product(String, String). "
                        + "Retain one unambiguous persistence constructor.");
    }

    @Test
    @DisplayName("Should report CTR-003 only for a class constructor that mixes mapped and unmapped parameters")
    void shouldReportMixedParameters() throws Exception {
        var outcome = ProcessorCompilation.compile(null, """
                @Entity class Mixed { @Id String id; @Column String name;
                    Mixed(@Id String id, @Column("name") String name, Object clock) { } }
                @Entity record Rec(@Id String id, String note) { }
                """);

        assertThat(outcome.errorsOf("CTR-003")).singleElement().asString()
                .contains("Entity Mixed persistence constructor Mixed(String, String, Object) mixes mapped"
                        + " and unmapped parameters: clock.");
        assertThat(outcome.errorsOf("CTR-004")).isEmpty();
    }

    @Test
    @DisplayName("Should report CTR-004 for unknown, incompatible, duplicate and unnamed parameter bindings")
    void shouldReportInvalidBindings() throws Exception {
        var outcome = ProcessorCompilation.compile(null, """
                @Entity class Unknown { @Id String id; @Column String name;
                    Unknown(@Id String id, @Column("title") String title) { } }
                @Entity class Incompatible { @Id String id; @Column String name;
                    Incompatible(@Id String id, @Column("name") Long name) { } }
                @Entity class Duplicate { @Id String id; @Column String name;
                    Duplicate(@Id String id, @Column("name") String first, @Column("name") String second) { } }
                @Entity class Unnamed { @Id String id; @Column String name;
                    Unnamed(@Id String id, @Column String name) { } }
                """);

        assertThat(outcome.errorsOf("CTR-004")).hasSize(5)
                .anyMatch(message -> message.contains("Entity Unknown constructor parameter title binds the"
                        + " persistent name title, which no persistent attribute declares."))
                .anyMatch(message -> message.contains("Entity Incompatible constructor parameter name of type Long"
                        + " is incompatible with the persistent attribute name of type String."))
                .anyMatch(message -> message.contains("Entity Unnamed constructor parameter name does not state"));
        assertThat(outcome.errors().stream().filter(message -> message.contains("Duplicate")
                && message.contains("more than once"))).hasSize(2);
    }

    @Test
    @DisplayName("Should report identifier binding violations as ID-004 and never as CTR-004")
    void shouldNotDuplicateIdentifierDiagnostics() throws Exception {
        var outcome = ProcessorCompilation.compile(null, """
                @Entity class Typed { @Id String id; @Column String name;
                    Typed(@Id Long id, @Column("name") String name) { } }
                """);

        assertThat(outcome.errorsOf("ID-004")).hasSize(1);
        assertThat(outcome.errorsOf("CTR-004")).isEmpty();
    }

    @Test
    @DisplayName("Should accept compatible parameter types, including subtypes, wrappers and generics")
    void shouldAcceptCompatibleBindings() throws Exception {
        var outcome = ProcessorCompilation.compile(null, """
                @Entity class Compatible { @Id String id; @Column Number amount; @Column int count;
                    @Column List<String> tags;
                    Compatible(@Id String id, @Column("amount") Integer amount, @Column("count") Integer count,
                               @Column("tags") ArrayList<String> tags) { } }
                """);

        assertThat(outcome.errors()).isEmpty();
    }

    @Test
    @DisplayName("Should report CTR-005 for a non-static inner entity only")
    void shouldReportInnerEntity() throws Exception {
        var outcome = ProcessorCompilation.compile(null, """
                class Holder { @Entity class Inner { @Id String id; } @Entity static class Fine { @Id String id; } }
                """);

        assertThat(outcome.errorsOf("CTR-005")).singleElement().asString()
                .contains("Entity Inner is a non-static inner class");
    }

    @Test
    @DisplayName("Should defer instead of failing when a parameter type is unresolved")
    void shouldDeferUnresolvedTypes() throws Exception {
        var outcome = ProcessorCompilation.compile(null, """
                @Entity class Pending { @Id String id; @Column Missing name;
                    Pending(@Id String id, @Column("name") Other name) { } }
                """);

        assertThat(outcome.jnosqlErrors()).isEmpty();
    }

    @Test
    @DisplayName("Should apply the validation mode to constructor diagnostics")
    void shouldApplyModes() throws Exception {
        String declaration = """
                @Entity class Product { @Id String id; Product(String id) { } }
                """;

        var warn = ProcessorCompilation.compile("WARN", declaration);
        var off = ProcessorCompilation.compile("OFF", declaration);

        assertThat(warn.success()).isTrue();
        assertThat(warn.warnings()).singleElement().asString().contains("[JNoSQL CTR-001]");
        assertThat(off.success()).isTrue();
        assertThat(off.warnings()).isEmpty();
    }
}
