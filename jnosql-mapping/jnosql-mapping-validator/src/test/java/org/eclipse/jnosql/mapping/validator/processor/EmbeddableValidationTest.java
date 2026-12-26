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

@DisplayName("Embeddable validation (EMB) through the annotation processor")
class EmbeddableValidationTest {

    @Test
    @DisplayName("Should accept valid embeddables, repeated and shared use, collections and generics")
    void shouldAcceptValidEmbeddables() throws Exception {
        var outcome = ProcessorCompilation.compile(null, """
                @Embeddable record Country(@Column String code) { }
                @Embeddable record Address(@Column String city, @Column Country country) { }
                @Embeddable class Mutable { @Column String value; }
                @Embeddable class Box<T> { @Column T content; }
                @Embeddable(Embeddable.EmbeddableType.GROUPING) record Group(@Column String city) { }
                @Entity record Customer(@Id String id, @Column Group billing, @Column Group shipping,
                                        @Column Mutable mutable, @Column List<Address> history) { }
                @Entity record Supplier(@Id String id, @Column Address address, @Column Mutable[] values) { }
                @Entity class Generic { @Id String id; @Column Box<String> box; }
                """);

        assertThat(outcome.jnosqlErrors()).isEmpty();
    }

    @Test
    @DisplayName("Should report EMB-001 once for an entity that is also an embeddable")
    void shouldReportConflictingRoles() throws Exception {
        var outcome = ProcessorCompilation.compile(null, """
                @Entity @Embeddable class Address { @Id String id; @Column String city; }
                """);

        assertThat(outcome.errorsOf("EMB-001")).singleElement().asString()
                .contains("Type Address declares both the entity and the embeddable roles.");
        assertThat(outcome.jnosqlErrors()).hasSize(1);
    }

    @Test
    @DisplayName("Should report EMB-003 for local, inherited and record identifiers, without ID diagnostics")
    void shouldReportEmbeddableIdentifiers() throws Exception {
        var outcome = ProcessorCompilation.compile(null, """
                @Embeddable record Address(@Id String id, @Column String city) { }
                @Embeddable class Local { @Id String id; @Column String city; }
                @MappedSuperclass class Base { @Id String id; }
                @Embeddable class Inherited extends Base { @Column String city; }
                """);

        assertThat(outcome.errorsOf("EMB-003")).hasSize(3);
        assertThat(outcome.errorsOf("EMB-003")).anyMatch(message -> message.contains("Embeddable Address declares an"
                + " identifier"));
        assertThat(outcome.jnosqlErrors()).hasSize(3);
    }

    @Test
    @DisplayName("Should report EMB-004 for an embeddable without persistent attributes")
    void shouldReportEmptyEmbeddable() throws Exception {
        var outcome = ProcessorCompilation.compile(null, """
                @Embeddable class Empty { String ignored; }
                """);

        assertThat(outcome.errorsOf("EMB-004")).singleElement().asString().contains("Embeddable Empty");
    }

    @Test
    @DisplayName("Should reuse the constructor and converter rules for embeddables")
    void shouldReuseSharedRules() throws Exception {
        var outcome = ProcessorCompilation.compile(null, """
                @Embeddable class NoConstructor { @Column String a; NoConstructor(String a) { } }
                @Embeddable class Two { @Column String a;
                    @Inject Two(@Column("a") String a) { } @Inject Two(@Column("a") String a, int b) { } }
                """);

        assertThat(outcome.errorsOf("CTR-001")).hasSize(1);
        assertThat(outcome.errorsOf("EMB-010")).isEmpty();
    }

    @Test
    @DisplayName("Should report EMB-007 for a flat path that collides with a direct attribute")
    void shouldReportFlatCollisions() throws Exception {
        var outcome = ProcessorCompilation.compile(null, """
                @Embeddable record Address(@Column String city) { }
                @Entity record Customer(@Id String id, @Column Address address, @Column("city") String town) { }
                """);

        assertThat(outcome.errorsOf("EMB-007")).singleElement().asString()
                .contains("Customer declares two persistent paths resolving to city: address.city and town.")
                .contains("Rename one mapped attribute or choose a supported non-conflicting embedding strategy.");
        assertThat(outcome.errorsOf("ATR-001")).isEmpty();
    }

    @Test
    @DisplayName("Should report EMB-007 for nested, inherited and repeated flat embeddables")
    void shouldReportNestedFlatCollisions() throws Exception {
        var outcome = ProcessorCompilation.compile(null, """
                @Embeddable class Country { @Column String code; }
                @Embeddable class Address { @Column String city; @Column Country country; }
                @MappedSuperclass class Base { @Column("code") String base; }
                @Entity class Nested extends Base { @Id String id; @Column Address address; }
                @Entity class Twice { @Id String id; @Column Country first; @Column Country second; }
                """);

        assertThat(outcome.errorsOf("EMB-007")).hasSize(2);
        assertThat(outcome.errorsOf("EMB-007")).anyMatch(message -> message.contains("Twice declares two"));
    }

    @Test
    @DisplayName("Should report EMB-008 for grouping collisions and accept distinct groups")
    void shouldReportGroupingCollisions() throws Exception {
        var outcome = ProcessorCompilation.compile(null, """
                @Embeddable(Embeddable.EmbeddableType.GROUPING) class Group { @Column String city; @Column Inner inner; }
                @Embeddable class Inner { @Column("city") String town; }
                @Embeddable class Flat { @Column String billing; }
                @Entity class Within { @Id String id; @Column Group address; }
                @Entity class Named { @Id String id; @Column Group billing; @Column Flat flat; }
                """);

        assertThat(outcome.errorsOf("EMB-008")).hasSize(3);
        assertThat(outcome.errorsOf("EMB-008")).anyMatch(message -> message.contains("within the address group"));
        assertThat(outcome.errorsOf("ATR-001")).isEmpty();
    }

    @Test
    @DisplayName("Should report EMB-009 for direct and indirect flat recursion only")
    void shouldReportRecursion() throws Exception {
        var outcome = ProcessorCompilation.compile(null, """
                @Embeddable class Direct { @Column String a; @Column Direct next; }
                @Embeddable class First { @Column String a; @Column Second second; }
                @Embeddable class Second { @Column String b; @Column First first; }
                @Embeddable(Embeddable.EmbeddableType.GROUPING) class Tree { @Column String a; @Column Tree child; }
                @Entity class Holder { @Id String id; @Column Direct direct; @Column First first; @Column Tree tree; }
                """);

        assertThat(outcome.errorsOf("EMB-009")).hasSize(2);
        assertThat(outcome.errorsOf("EMB-009")).anyMatch(message -> message.contains("First.second -> Second.first -> First"));
    }

    @Test
    @DisplayName("Should report INH-003 for a flat embedded path that uses the discriminator column")
    void shouldReportDiscriminatorCollisionWithEmbeddedPath() throws Exception {
        var outcome = ProcessorCompilation.compile(null, """
                @Embeddable class Meta { @Column("dtype") String kind; }
                @Entity @Inheritance abstract class Payment { @Id String id; @Column Meta meta; }
                @Entity class Card extends Payment { }
                """);

        assertThat(outcome.errorsOf("INH-003")).singleElement().asString().contains("meta.kind");
    }

    @Test
    @DisplayName("Should defer unresolved embeddables without reporting")
    void shouldDeferUnresolved() throws Exception {
        var outcome = ProcessorCompilation.compile(null, """
                @Entity class Customer { @Id String id; @Column Missing address; }
                """);

        assertThat(outcome.errorsOf("EMB-007")).isEmpty();
        assertThat(outcome.errorsOf("EMB-009")).isEmpty();
    }

    @Test
    @DisplayName("Should honour the ERROR, WARN and OFF modes")
    void shouldHonourModes() throws Exception {
        String code = """
                @Embeddable class Address { @Id String id; @Column String city; }
                """;

        assertThat(ProcessorCompilation.compile("ERROR", code).errorsOf("EMB-003")).hasSize(1);
        var warn = ProcessorCompilation.compile("WARN", code);
        assertThat(warn.jnosqlErrors()).isEmpty();
        assertThat(warn.warnings()).anyMatch(message -> message.contains("EMB-003"));
        var off = ProcessorCompilation.compile("OFF", code);
        assertThat(off.errors()).isEmpty();
        assertThat(off.warnings()).isEmpty();
    }
}
