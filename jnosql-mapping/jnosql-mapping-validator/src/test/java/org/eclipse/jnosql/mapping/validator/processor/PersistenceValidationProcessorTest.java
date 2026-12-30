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

import javax.annotation.processing.Processor;
import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.ToolProvider;
import java.io.File;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.ServiceLoader;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("PersistenceValidationProcessor")
class PersistenceValidationProcessorTest {

    private record Outcome(boolean success, List<String> errors, List<String> warnings) {
    }

    private static final class Source extends SimpleJavaFileObject {
        private final String code;

        Source(String code) {
            super(URI.create("string:///app/Declarations.java"), Kind.SOURCE);
            this.code = "package app; import jakarta.nosql.*; import java.util.*; " + code;
        }

        @Override
        public CharSequence getCharContent(boolean ignoreEncodingErrors) {
            return code;
        }
    }

    private static Outcome compile(String mode, String code) throws Exception {
        DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
        String classpath = new File(Entity.class.getProtectionDomain().getCodeSource().getLocation().toURI())
                .getPath();
        List<String> options = new ArrayList<>(List.of("-proc:only", "-classpath", classpath));
        ProcessorCompilation.addMode(options, mode);
        JavaCompiler.CompilationTask task = ToolProvider.getSystemJavaCompiler()
                .getTask(null, null, diagnostics, options, null, List.of(new Source(code)));
        task.setProcessors(List.of(new PersistenceValidationProcessor()));
        boolean success = task.call();
        return new Outcome(success, messages(diagnostics, Diagnostic.Kind.ERROR),
                messages(diagnostics, Diagnostic.Kind.WARNING));
    }

    private static List<String> messages(DiagnosticCollector<JavaFileObject> diagnostics, Diagnostic.Kind kind) {
        return diagnostics.getDiagnostics().stream().filter(item -> item.getKind() == kind)
                .map(item -> item.getMessage(null)).toList();
    }

    @Test
    @DisplayName("Should be registered as a standard annotation processor")
    void shouldBeRegisteredThroughServiceLoader() {
        assertThat(ServiceLoader.load(Processor.class)).anyMatch(PersistenceValidationProcessor.class::isInstance);
    }

    @Test
    @DisplayName("Should accept valid declarations without any diagnostic")
    void shouldAcceptValidDeclarations() throws Exception {
        Outcome outcome = compile(null, """
                @MappedSuperclass class Base { @Id String id; }
                @Entity class Inheriting extends Base { }
                @Entity record IdOnly(@Id String id) { }
                @Entity record Mapped(@Id String id, @Column String name) { }
                @Entity abstract class Root { @Id String id; }
                @Entity class Nested { @Id String id; static class Inner { } }
                @Entity class Bound { @Id private final String id; Bound(@Id String id) { this.id = id; } }
                @Entity record Uuid(@Id UUID id) { }
                @Entity record Primitive(@Id long id) { }
                @Embeddable record Address(@Column String street) { }
                class Unrelated { String name; }
                """);

        assertThat(outcome.success()).isTrue();
        assertThat(outcome.errors()).isEmpty();
        assertThat(outcome.warnings()).isEmpty();
    }

    @Test
    @DisplayName("Should report ENT-001 as an error when ERROR is requested explicitly")
    void shouldReportEntityWithoutAttributes() throws Exception {
        Outcome outcome = compile("ERROR", "@Entity class Product { String name; }");

        assertThat(outcome.success()).isFalse();
        assertThat(outcome.errors()).singleElement().asString()
                .contains("[JNoSQL ENT-001] Entity Product does not declare or inherit any persistent attributes."
                        + " Annotate persistent properties with supported Jakarta NoSQL mapping annotations.");
    }

    @Test
    @DisplayName("Should warn and compile successfully by default when a declaration is invalid")
    void shouldWarnByDefault() throws Exception {
        Outcome outcome = compile(ProcessorCompilation.UNSET, "@Entity class Product { String name; }");

        assertThat(outcome.success()).isTrue();
        assertThat(outcome.errors()).isEmpty();
        assertThat(outcome.warnings()).singleElement().asString().contains("[JNoSQL ENT-001]");
    }

    @Test
    @DisplayName("Should report ENT-002 once for conflicting entity and mapped superclass roles")
    void shouldReportConflictingRoles() throws Exception {
        Outcome outcome = compile("ERROR", "@Entity @MappedSuperclass class Product { @Id String id; }");

        assertThat(outcome.errors()).singleElement().asString().contains("[JNoSQL ENT-002]");
    }

    @Test
    @DisplayName("Should downgrade ENT-002 to a warning in WARN mode and ignore it in OFF mode")
    void shouldHonourModesForConflictingRoles() throws Exception {
        String declaration = "@Entity @MappedSuperclass class Product { @Id String id; }";

        Outcome warn = compile("WARN", declaration);
        Outcome off = compile("OFF", declaration);

        assertThat(warn.success()).isTrue();
        assertThat(warn.warnings()).singleElement().asString().contains("[JNoSQL ENT-002]");
        assertThat(off.success()).isTrue();
        assertThat(off.warnings()).isEmpty();
    }

    @Test
    @DisplayName("Should report ENT-003 for an interface entity")
    void shouldReportUnsupportedKind() throws Exception {
        Outcome outcome = compile("ERROR", "@Entity interface Contract { }");

        assertThat(outcome.errors()).singleElement().asString().contains("[JNoSQL ENT-003] Entity Contract");
    }

    @Test
    @DisplayName("Should report ID-002 naming both identifiers, including inherited ones")
    void shouldReportMultipleIdentifiers() throws Exception {
        Outcome outcome = compile("ERROR", """
                @MappedSuperclass class Base { @Id String id; }
                @Entity class Product extends Base { @Id("ext") String externalId; }
                @Entity record Pair(@Id("a") String first, @Id("b") String second) { }
                """);

        assertThat(outcome.errors()).hasSize(2)
                .anyMatch(message -> message.contains("[JNoSQL ID-002] Entity Product declares multiple logical"
                        + " identifiers: externalId and id. Retain a single effective identifier."))
                .anyMatch(message -> message.contains("Entity Pair") && message.contains("first and second"));
    }

    @Test
    @DisplayName("Should report ID-003 for a collection identifier without a converter")
    void shouldReportCollectionIdentifier() throws Exception {
        Outcome outcome = compile("ERROR", "@Entity record Bag(@Id List<String> id) { }");

        assertThat(outcome.errors()).singleElement().asString().contains("[JNoSQL ID-003]", "List");
    }

    @Test
    @DisplayName("Should report ID-004 for an incompatible or different-property constructor identifier")
    void shouldReportConstructorBinding() throws Exception {
        Outcome outcome = compile("ERROR", """
                @Entity class Typed { @Id String id; Typed(@Id Long id) { } }
                @Entity class Named { @Id String id; Named(@Id("other") String id) { } }
                """);

        assertThat(outcome.errors()).hasSize(2)
                .anyMatch(message -> message.contains("[JNoSQL ID-004] Entity Typed")
                        && message.contains("incompatible identifier parameter of type Long"))
                .anyMatch(message -> message.contains("[JNoSQL ID-004] Entity Named")
                        && message.contains("different property"));
    }

    @Test
    @DisplayName("Should report warnings instead of errors in WARN mode")
    void shouldWarnInWarnMode() throws Exception {
        Outcome outcome = compile("warn", "@Entity class Product { String name; }");

        assertThat(outcome.success()).isTrue();
        assertThat(outcome.errors()).isEmpty();
        assertThat(outcome.warnings()).singleElement().asString().contains("[JNoSQL ENT-001]");
    }

    @Test
    @DisplayName("Should skip validation in OFF mode")
    void shouldSkipInOffMode() throws Exception {
        Outcome outcome = compile("OFF", "@Entity class Product { String name; }");

        assertThat(outcome.success()).isTrue();
        assertThat(outcome.errors()).isEmpty();
        assertThat(outcome.warnings()).isEmpty();
    }

    @Test
    @DisplayName("Should fail with an actionable error for an invalid mode")
    void shouldRejectInvalidMode() throws Exception {
        Outcome outcome = compile("STRICT", "@Entity record Product(@Id String id) { }");

        assertThat(outcome.success()).isFalse();
        assertThat(outcome.errors()).singleElement().asString()
                .contains("STRICT", "jnosql.mapping.validation.mode", "ERROR, WARN, OFF");
    }
}
