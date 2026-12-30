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

import jakarta.nosql.Entity;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.annotation.processing.AbstractProcessor;
import javax.annotation.processing.RoundEnvironment;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.TypeElement;
import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.ToolProvider;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.net.URI;
import java.nio.file.Files;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Persistence validation integration across categories and the compiler")
class PersistenceValidationIntegrationTest {

    private static final String MODEL = """
            @MappedSuperclass abstract class Audited<T> { @Column T owner; @Column String created; }
            @Embeddable record Country(@Column String code) { }
            @Embeddable(Embeddable.EmbeddableType.GROUPING) record Address(@Column String city,
                    @Column Country country) { }
            @Entity record Customer(@Id String id, @Column Address billing, @Column Address shipping,
                    @Column List<Country> visited) { }
            @Entity @Inheritance abstract class Payment extends Audited<String> { @Id String id; }
            @Entity class CardPayment extends Payment { @Column String number; }
            @Entity @DiscriminatorValue("gift") class GiftPayment extends Payment { }
            """;

    @Test
    @DisplayName("Should compile a complete valid model without any diagnostic")
    void shouldAcceptCompleteValidModel() throws Exception {
        var outcome = ProcessorCompilation.compile(null, MODEL);

        assertThat(outcome.success()).isTrue();
        assertThat(outcome.errors()).isEmpty();
        assertThat(outcome.warnings()).isEmpty();
    }

    @Test
    @DisplayName("Should give each violation to one owning category without duplicates")
    void shouldAssignEachViolationToOneOwner() throws Exception {
        var outcome = ProcessorCompilation.compile(null, """
                @Entity class TwoIds { @Id String id; @Id String other; @Column String name; }
                @Entity class Names { @Id String id; @Column("n") String a; @Column("n") String b; }
                @Embeddable class Flat { @Column("name") String label; }
                @Entity class Mixed { @Id String id; @Column String name; @Column Flat flat; }
                @Embeddable class Loop { @Column Loop next; @Column String value; }
                @Entity @Inheritance abstract class Base { @Id String id; @Column("dtype") String kind; }
                @Entity @DiscriminatorValue("x") class A extends Base { }
                @Entity @DiscriminatorValue("x") class B extends Base { }
                """);

        assertThat(outcome.errorsOf("ID-002")).hasSize(1);
        assertThat(outcome.errorsOf("ATR-001")).hasSize(1).singleElement().asString().contains("Names");
        assertThat(outcome.errorsOf("EMB-007")).hasSize(1);
        assertThat(outcome.errorsOf("EMB-009")).hasSize(1);
        assertThat(outcome.errorsOf("INH-002")).hasSize(1);
        assertThat(outcome.errorsOf("INH-003")).hasSize(1);
        assertThat(outcome.jnosqlErrors()).hasSize(6).doesNotHaveDuplicates();
    }

    @Test
    @DisplayName("Should keep processor state separate between compilations")
    void shouldNotShareStateBetweenCompilations() throws Exception {
        String code = "@Entity class TwoIds { @Id String id; @Id String other; }";

        assertThat(ProcessorCompilation.compile(null, code).jnosqlErrors()).hasSize(1);
        assertThat(ProcessorCompilation.compile(null, code).jnosqlErrors()).hasSize(1);
    }

    @Test
    @DisplayName("Should be discovered through the service registration when annotation processing is enabled")
    void shouldBeDiscoveredFromTheClasspath() throws Exception {
        DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
        String classpath = location(Entity.class) + File.pathSeparator
                + location(PersistenceValidationProcessor.class);
        var generated = Files.createTempDirectory("jnosql-discovery");
        JavaFileObject source = new SimpleJavaFileObject(URI.create("string:///app/Bad.java"),
                JavaFileObject.Kind.SOURCE) {
            @Override
            public CharSequence getCharContent(boolean ignoreEncodingErrors) {
                return "package app; import jakarta.nosql.*; @Entity class Bad { @Id String a; @Id String b; }";
            }
        };

        boolean success = ToolProvider.getSystemJavaCompiler().getTask(null, null, diagnostics,
                List.of("-proc:full", "-Ajnosql.mapping.validation.mode=ERROR", "-classpath", classpath, "-d", generated.toString(),
                        "-s", generated.toString()), null,
                List.of(source)).call();

        assertThat(success).isFalse();
        assertThat(diagnostics.getDiagnostics()).filteredOn(item -> item.getKind() == Diagnostic.Kind.ERROR)
                .anyMatch(item -> item.getMessage(null).contains("[JNoSQL ID-002]"));
        Files.deleteIfExists(generated);
    }

    @Test
    @DisplayName("Should require the attribute type to be accepted by the converter input")
    void shouldRequireConverterToAcceptTheAttributeType() throws Exception {
        String converters = """
                class IntConverter implements AttributeConverter<Integer, String> {
                    public String convertToDatabaseColumn(Integer value) { return null; }
                    public Integer convertToEntityAttribute(String value) { return null; }
                }
                @MappedSuperclass abstract class Base<T> { @Convert(IntConverter.class) @Column T value; }
                """;
        var incompatible = ProcessorCompilation.compile(null, converters + """
                @Entity class Wide { @Id String id; @Convert(IntConverter.class) @Column Number amount; }
                @Entity class Money extends Base<java.math.BigDecimal> { @Id String id; }
                """);
        var compatible = ProcessorCompilation.compile(null, converters + """
                @Entity class Narrow { @Id String id; @Convert(IntConverter.class) @Column int amount; }
                @Entity class Count extends Base<Integer> { @Id String id; }
                """);

        assertThat(incompatible.errorsOf("CNV-002")).hasSize(2);
        assertThat(compatible.jnosqlErrors()).isEmpty();
    }

    @Test
    @DisplayName("Should report INH-001 for a discriminator annotation on a type without a mapping role")
    void shouldCollectDiscriminatorAnnotationsOnPlainTypes() throws Exception {
        var outcome = ProcessorCompilation.compile(null, """
                @DiscriminatorValue("x") class Plain { }
                """);

        assertThat(outcome.errorsOf("INH-001")).singleElement().asString().contains("Plain");
    }

    @Test
    @DisplayName("Should validate an entity again when a type it uses is generated in a later round")
    void shouldRevisitDeferredDeclarations() throws Exception {
        String entity = """
                @Entity class Customer { @Id String id; @Column Address address; @Column("city") String town; }
                """;
        var generated = ProcessorCompilation.compile(null, entity, new SourceGenerator("app.Address", """
                package app;
                import jakarta.nosql.*;
                @Embeddable public class Address { @Column String city; }
                """));

        assertThat(generated.errorsOf("EMB-007")).singleElement().asString().contains("address.city and town");
    }

    private static final class SourceGenerator extends AbstractProcessor {

        private final String name;
        private final String code;
        private boolean generated;

        SourceGenerator(String name, String code) {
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
                try (Writer writer = processingEnv.getFiler().createSourceFile(name).openWriter()) {
                    writer.write(code);
                } catch (IOException exception) {
                    throw new UncheckedIOException(exception);
                }
            }
            return false;
        }
    }

    private static String location(Class<?> type) throws Exception {
        return new File(type.getProtectionDomain().getCodeSource().getLocation().toURI()).getPath();
    }
}
