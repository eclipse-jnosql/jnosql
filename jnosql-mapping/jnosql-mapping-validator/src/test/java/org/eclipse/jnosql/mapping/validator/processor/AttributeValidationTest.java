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

@DisplayName("Attribute validation (ATR) through the annotation processor")
class AttributeValidationTest {

    @Test
    @DisplayName("Should report ATR-001 for explicit collisions, including records")
    void shouldReportExplicitCollision() throws Exception {
        var outcome = ProcessorCompilation.compile(null, """
                @Entity record Product(@Id String id, @Column("label") String name,
                    @Column("label") String description) { }
                """);

        assertThat(outcome.errorsOf("ATR-001")).singleElement().asString()
                .contains("Entity Product declares multiple persistent properties mapped to label:"
                        + " description and name. Assign distinct persistent names.");
    }

    @Test
    @DisplayName("Should report ATR-001 for explicit versus default and inherited collisions")
    void shouldReportDefaultAndInheritedCollisions() throws Exception {
        var outcome = ProcessorCompilation.compile(null, """
                @Entity class Defaults { @Id String id; @Column String name; @Column("name") String title; }
                @MappedSuperclass class Base { @Column("code") String code; }
                @Entity class Child extends Base { @Id String id; @Column("code") String other; }
                """);

        assertThat(outcome.errorsOf("ATR-001")).hasSize(2);
    }

    @Test
    @DisplayName("Should accept distinct names, unmapped fields, collections, arrays and converters")
    void shouldAcceptValidAttributes() throws Exception {
        var outcome = ProcessorCompilation.compile(null, """
                @Entity class Valid { @Id("id") @Column("id") String id; @Column String name;
                    @Column("label") String description; String ignored; transient String cache;
                    @Column List<String> tags; @Column int[] numbers; @Column Map<String, Long> counters;
                    @Column Set<Missing> unresolved; final String constant = "x"; }
                @Entity record Immutable(@Id String id, @Column String name) { }
                """);

        assertThat(outcome.jnosqlErrors()).isEmpty();
    }

    @Test
    @DisplayName("Should report ATR-002 only for an identifier and column naming different properties")
    void shouldReportConflictingAnnotations() throws Exception {
        var outcome = ProcessorCompilation.compile(null, """
                @Entity class Conflict { @Id("a") @Column("b") String id; }
                @Entity class Same { @Id("a") @Column("a") String id; }
                @Entity class Plain { @Id @Column String id; }
                """);

        assertThat(outcome.errorsOf("ATR-002")).singleElement().asString().contains("Conflict");
    }

    @Test
    @DisplayName("Should report ATR-003 for a mapped static field and ignore unmapped ones")
    void shouldReportStaticMember() throws Exception {
        var outcome = ProcessorCompilation.compile(null, """
                @Entity class Holder { @Id String id; @Column static String shared; static String unmapped; }
                """);

        assertThat(outcome.errorsOf("ATR-003")).singleElement().asString().contains("shared");
    }

    @Test
    @DisplayName("Should apply the validation mode to attribute diagnostics")
    void shouldApplyModes() throws Exception {
        String declaration = "@Entity class P { @Id String id; @Column(\"x\") String a; @Column(\"x\") String b; }";

        assertThat(ProcessorCompilation.compile("WARN", declaration).warnings()).hasSize(1);
        assertThat(ProcessorCompilation.compile("OFF", declaration).warnings()).isEmpty();
        assertThat(ProcessorCompilation.compile("ERROR", declaration).errorsOf("ATR-001")).hasSize(1);
    }
}
