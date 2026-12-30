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

import javax.annotation.processing.AbstractProcessor;
import javax.annotation.processing.RoundEnvironment;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.TypeElement;
import javax.tools.JavaFileObject;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Inheritance validation (INH) through the annotation processor")
class InheritanceValidationTest {

    private static final String PAYMENT = """
            @Entity @Inheritance abstract class Payment { @Id String id; @Column String amount; }
            """;

    @Test
    @DisplayName("Should accept valid hierarchies, defaults, inherited attributes and unrelated reuse of values")
    void shouldAcceptValidHierarchies() throws Exception {
        var outcome = ProcessorCompilation.compile(null, PAYMENT + """
                @Entity class CardPayment extends Payment { @Column String number; }
                @Entity class GiftCardPayment extends Payment { }
                @Entity @DiscriminatorValue("cash") class CashPayment extends Payment { }
                @MappedSuperclass abstract class Audited<T> { @Column T owner; @Column String created; }
                @Entity class Invoice extends Audited<String> { @Id String id; }
                @Entity @Inheritance abstract class Notification { @Id String id; }
                @Entity @DiscriminatorValue("cash") class Sms extends Notification { }
                @Entity @DiscriminatorColumn("kind") @DiscriminatorValue("x") class Plain { @Id String id; }
                @Entity class Orphan extends Missing { @Id String id; }
                """);

        assertThat(outcome.jnosqlErrors()).isEmpty();
    }

    @Test
    @DisplayName("Should report INH-002 for explicit duplicates naming the hierarchy, types and value")
    void shouldReportExplicitDuplicates() throws Exception {
        var outcome = ProcessorCompilation.compile(null, PAYMENT + """
                @Entity @DiscriminatorValue("card") class CardPayment extends Payment { }
                @Entity @DiscriminatorValue("card") class GiftCardPayment extends Payment { }
                """);

        assertThat(outcome.success()).isFalse();
        assertThat(outcome.errorsOf("INH-002")).singleElement().asString()
                .contains("CardPayment and GiftCardPayment declare the same effective discriminator value 'card'"
                        + " within the Payment hierarchy. Assign unique discriminator values.");
    }

    @Test
    @DisplayName("Should report INH-002 when an explicit value equals a default value")
    void shouldReportExplicitAgainstDefault() throws Exception {
        var outcome = ProcessorCompilation.compile(null, PAYMENT + """
                @Entity @DiscriminatorValue("GiftCard") class CardPayment extends Payment { }
                @Entity class GiftCard extends Payment { }
                """);

        assertThat(outcome.errorsOf("INH-002")).singleElement().asString().contains("'GiftCard'");
    }

    @Test
    @DisplayName("Should report INH-002 when two defaults share a simple name, using qualified names")
    void shouldReportDefaultAgainstDefault() throws Exception {
        var outcome = ProcessorCompilation.compile(null, PAYMENT + """
                class A { @Entity static class Card extends Payment { } }
                class B { @Entity static class Card extends Payment { } }
                """);

        assertThat(outcome.errorsOf("INH-002")).singleElement().asString()
                .contains("app.A.Card and app.B.Card declare the same effective discriminator value 'Card'");
    }

    @Test
    @DisplayName("Should ignore abstract types when comparing discriminator values")
    void shouldIgnoreAbstractTypes() throws Exception {
        var outcome = ProcessorCompilation.compile(null, PAYMENT + """
                @Entity abstract class Card extends Payment { }
                class Holder { @Entity static class Card extends Payment { } }
                """);

        assertThat(outcome.errorsOf("INH-002")).isEmpty();
    }

    @Test
    @DisplayName("Should report INH-003 for default and explicit discriminator column collisions once")
    void shouldReportColumnCollisions() throws Exception {
        var outcome = ProcessorCompilation.compile(null, """
                @Entity @Inheritance abstract class Payment { @Id String id; }
                @Entity class Card extends Payment { @Column("dtype") String kind; }
                @Entity @Inheritance @DiscriminatorColumn("kind") abstract class Notification {
                    @Id String id; @Column("kind") String category; }
                @Entity class Sms extends Notification { }
                @Entity class Email extends Notification { }
                """);

        assertThat(outcome.errorsOf("INH-003")).hasSize(2)
                .anyMatch(message -> message.contains("The discriminator column 'dtype' configured for the"
                        + " Payment hierarchy conflicts with the persistent attribute kind of Card."))
                .anyMatch(message -> message.contains("'kind'") && message.contains("category"));
        assertThat(outcome.errorsOf("ATR-001")).isEmpty();
    }

    @Test
    @DisplayName("Should report INH-001 only for configuration the contract prohibits")
    void shouldReportConflictingConfiguration() throws Exception {
        var outcome = ProcessorCompilation.compile(null, """
                @MappedSuperclass @Inheritance class NotEntity { @Column String name; }
                @Entity @Inheritance @DiscriminatorColumn("kind") abstract class Root { @Id String id; }
                @Entity @DiscriminatorColumn("other") class Sub extends Root { }
                @Entity @DiscriminatorColumn("kind") class SameColumn extends Root { }
                @Entity @DiscriminatorColumn class Defaults extends Root { }
                @Entity @Inheritance @DiscriminatorValue("x") abstract class Abstract { @Id String id; }
                """);

        assertThat(outcome.errorsOf("INH-001")).hasSize(4)
                .anyMatch(message -> message.contains("Type NotEntity declares an inheritance hierarchy but is not"
                        + " an entity."))
                .anyMatch(message -> message.contains("Type Sub declares the discriminator column 'other'"))
                .anyMatch(message -> message.contains("Type Defaults declares the discriminator column 'dtype'"))
                .anyMatch(message -> message.contains("Type Abstract declares a discriminator value but is not"
                        + " a concrete entity."));
    }

    @Test
    @DisplayName("Should validate only the visible members and report a collision once its subtype is generated")
    void shouldHandlePartialVisibilityAcrossRounds() throws Exception {
        String visible = PAYMENT + "@Entity @DiscriminatorValue(\"card\") class CardPayment extends Payment { }";
        var partial = ProcessorCompilation.compile(null, visible);
        var generated = ProcessorCompilation.compile(null, visible, new Generator("app.GiftCardPayment", """
                package app;
                import jakarta.nosql.*;
                @Entity @DiscriminatorValue("card") public class GiftCardPayment extends Payment { }
                """));

        assertThat(partial.jnosqlErrors()).isEmpty();
        assertThat(generated.errorsOf("INH-002")).singleElement().asString()
                .contains("CardPayment and GiftCardPayment");
    }

    @Test
    @DisplayName("Should apply the validation mode to inheritance diagnostics")
    void shouldApplyModes() throws Exception {
        String declaration = PAYMENT + """
                @Entity @DiscriminatorValue("a") class One extends Payment { }
                @Entity @DiscriminatorValue("a") class Two extends Payment { }
                """;

        var warn = ProcessorCompilation.compile("WARN", declaration);
        var off = ProcessorCompilation.compile("OFF", declaration);

        assertThat(warn.success()).isTrue();
        assertThat(warn.warnings()).singleElement().asString().contains("[JNoSQL INH-002]");
        assertThat(off.success()).isTrue();
        assertThat(off.warnings()).isEmpty();
    }

    private static final class Generator extends AbstractProcessor {

        private final String name;
        private final String code;
        private boolean generated;

        Generator(String name, String code) {
            this.name = name;
            this.code = code;
        }

        @Override
        public Set<String> getSupportedAnnotationTypes() {
            return Set.of("*");
        }

        @Override
        public SourceVersion getSupportedSourceVersion() {
            return SourceVersion.latestSupported();
        }

        @Override
        public boolean process(Set<? extends TypeElement> annotations, RoundEnvironment round) {
            if (!generated) {
                generated = true;
                try {
                    JavaFileObject file = processingEnv.getFiler().createSourceFile(name);
                    try (Writer writer = file.openWriter()) {
                        writer.write(code);
                    }
                } catch (IOException exception) {
                    throw new UncheckedIOException(exception);
                }
            }
            return false;
        }
    }
}
