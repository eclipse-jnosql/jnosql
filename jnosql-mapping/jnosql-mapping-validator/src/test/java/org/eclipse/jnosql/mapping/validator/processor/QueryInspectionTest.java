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
import org.eclipse.jnosql.mapping.validator.diagnostic.ValidationViolation;
import org.eclipse.jnosql.mapping.validator.engine.ValidationRule;
import org.eclipse.jnosql.mapping.validator.invocation.MethodContract.Role;
import org.eclipse.jnosql.mapping.validator.invocation.QueryInvocation;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.annotation.processing.AbstractProcessor;
import javax.annotation.processing.Processor;
import javax.annotation.processing.RoundEnvironment;
import javax.annotation.processing.SupportedAnnotationTypes;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.Element;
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
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("QueryInspection")
class QueryInspectionTest {

    private static final String HEADER = "package app; import jakarta.nosql.*; import java.math.BigDecimal; "
            + "import org.eclipse.jnosql.mapping.keyvalue.KeyValueTemplate; "
            + "import org.eclipse.jnosql.mapping.document.DocumentTemplate; "
            + "import org.eclipse.jnosql.mapping.vector.VectorTemplate; "
            + "import org.eclipse.jnosql.mapping.timeseries.TimeSeriesTemplate;\n";

    // The mapping modules depend on this one, so their template and fluent types are declared with the same names and signatures.
    // Jakarta NoSQL 1.0.1 has no query text in Template: SemiStructuredTemplate declares it, and app.Template stands for it.
    private static final List<Source> STUBS = List.of(
            new Source("app.Template", "package app; public interface Template"
                    + " extends org.eclipse.jnosql.mapping.semistructured.SemiStructuredTemplate { }"),
            new Source("org.eclipse.jnosql.mapping.keyvalue.KeyValueTemplate", "package org.eclipse.jnosql.mapping.keyvalue;"
                    + " public interface KeyValueTemplate extends jakarta.nosql.Template { }"),
            new Source("org.eclipse.jnosql.mapping.semistructured.SemiStructuredTemplate",
                    "package org.eclipse.jnosql.mapping.semistructured; public interface SemiStructuredTemplate"
                            + " extends jakarta.nosql.Template { <T> java.util.stream.Stream<T> select(String statement);"
                            + " <T> java.util.stream.Stream<T> query(String query);"
                            + " <T> java.util.stream.Stream<T> query(String query, String entity); }"),
            new Source("org.eclipse.jnosql.mapping.document.DocumentTemplate", "package org.eclipse.jnosql.mapping.document;"
                    + " public interface DocumentTemplate extends org.eclipse.jnosql.mapping.semistructured.SemiStructuredTemplate { }"),
            new Source("org.eclipse.jnosql.mapping.vector.VectorTemplate", "package org.eclipse.jnosql.mapping.vector;"
                    + " public interface VectorTemplate extends org.eclipse.jnosql.mapping.semistructured.SemiStructuredTemplate {"
                    + " <T> VectorSearch.MapperFrom<T> search(Class<T> entityClass); }"),
            new Source("org.eclipse.jnosql.mapping.vector.VectorSearch", "package org.eclipse.jnosql.mapping.vector;"
                    + " public interface VectorSearch {"
                    + " interface MapperFrom<T> { MapperVector<T> vector(float[] vector); }"
                    + " interface MapperVector<T> { MapperNameCondition<T> where(String name); MapperThreshold<T> threshold(float value);"
                    + " MapperLimit<T> limit(int limit); }"
                    + " interface MapperNameCondition<T> { MapperWhere<T> eq(Object value); MapperWhere<T> gte(Object value); }"
                    + " interface MapperWhere<T> { MapperNameCondition<T> and(String name); MapperNameCondition<T> or(String name);"
                    + " MapperThreshold<T> threshold(float value); MapperLimit<T> limit(int limit); }"
                    + " interface MapperThreshold<T> { MapperLimit<T> limit(int limit); }"
                    + " interface MapperLimit<T> { java.util.List<T> result(); } }"),
            new Source("org.eclipse.jnosql.mapping.timeseries.TimeSeriesTemplate", "package org.eclipse.jnosql.mapping.timeseries;"
                    + " public interface TimeSeriesTemplate extends org.eclipse.jnosql.mapping.semistructured.SemiStructuredTemplate {"
                    + " @Override <T> TimeSeriesQuery.From select(Class<T> type); }"),
            new Source("org.eclipse.jnosql.mapping.timeseries.TimeSeriesQuery", "package org.eclipse.jnosql.mapping.timeseries;"
                    + " public interface TimeSeriesQuery {"
                    + " interface Chronological { <T> java.util.List<T> latest(int count); <T> java.util.List<T> earliest(int count); }"
                    + " interface Interval extends Chronological { Where since(java.time.temporal.Temporal start);"
                    + " Where last(java.time.Duration duration); }"
                    + " interface From extends jakarta.nosql.QueryMapper.MapperFrom, Interval {"
                    + " @Override NameCondition where(String name); @Override Order orderBy(String name); }"
                    + " interface Where extends jakarta.nosql.QueryMapper.MapperWhere, Interval {"
                    + " @Override NameCondition and(String name); @Override NameCondition or(String name);"
                    + " @Override Order orderBy(String name); }"
                    + " interface NameCondition extends jakarta.nosql.QueryMapper.MapperNameCondition {"
                    + " @Override <T> Where eq(T value); @Override <T> Where gte(T value); }"
                    + " interface Order extends jakarta.nosql.QueryMapper.MapperOrder {"
                    + " @Override NameOrder asc(); @Override NameOrder desc(); }"
                    + " interface NameOrder extends jakarta.nosql.QueryMapper.MapperNameOrder, Chronological {"
                    + " @Override Order orderBy(String name); } }"));

    private static final class Source extends SimpleJavaFileObject {
        private final String code;

        Source(String name, String code) {
            super(URI.create("string:///" + name.replace('.', '/') + ".java"), Kind.SOURCE);
            this.code = code;
        }

        @Override
        public CharSequence getCharContent(boolean ignoreEncodingErrors) {
            return code;
        }
    }

    private static final class Recorder implements ValidationRule<QueryInvocation> {
        private final List<QueryInvocation> seen = new ArrayList<>();

        @Override
        public List<ValidationViolation> validate(QueryInvocation invocation) {
            seen.add(invocation);
            return invocation.argument().value().filter(text -> text.contains("BAD")).stream()
                    .map(text -> ValidationViolation.of("TST-001", invocation.subject(), "The query " + text + " is bad.", "Fix it."))
                    .toList();
        }

        List<String> describe(Role role) {
            return seen.stream().filter(invocation -> invocation.role() == role)
                    .map(invocation -> invocation.argument().value().orElse("?") + "@"
                            + invocation.entity().value().map(context -> context.entity().simpleName()).orElse("?")).toList();
        }
    }

    @SupportedAnnotationTypes("app.Marker")
    private static final class MarkerProcessor extends AbstractProcessor {
        private final List<String> annotated = new ArrayList<>();
        private boolean generated;

        @Override
        public SourceVersion getSupportedSourceVersion() {
            return SourceVersion.latestSupported();
        }

        @Override
        public boolean process(Set<? extends TypeElement> annotations, RoundEnvironment round) {
            annotations.forEach(annotation -> round.getElementsAnnotatedWith(annotation).stream().map(Element::getSimpleName)
                    .forEach(name -> annotated.add(name.toString())));
            if (!generated && !annotated.isEmpty()) {
                generated = true;
                try (Writer writer = processingEnv.getFiler().createSourceFile("app.Generated").openWriter()) {
                    writer.write("package app; class Generated { }");
                } catch (IOException exception) {
                    throw new UncheckedIOException(exception);
                }
            }
            return true;
        }
    }

    record Outcome(boolean success, List<Diagnostic<? extends JavaFileObject>> diagnostics) {

        List<String> messages(Diagnostic.Kind kind) {
            return diagnostics.stream().filter(item -> item.getKind() == kind).map(item -> item.getMessage(null)).toList();
        }
    }

    private static Outcome compile(String mode, Recorder recorder, Processor other, String code) throws Exception {
        return compile(mode, List.of(recorder), other, code);
    }

    static Outcome compile(String mode, List<ValidationRule<QueryInvocation>> rules, Processor other, String code) throws Exception {
        DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
        Path classes = Files.createTempDirectory("jnosql-inspection");
        try {
            List<String> options = new ArrayList<>(List.of("-classpath", new File(Entity.class.getProtectionDomain()
                    .getCodeSource().getLocation().toURI()).getPath(), "-d", classes.toString()));
            ProcessorCompilation.addMode(options, mode);
            List<JavaFileObject> sources = new ArrayList<>(STUBS);
            sources.add(new Source("app.App", HEADER + code));
            var task = ToolProvider.getSystemJavaCompiler().getTask(null, null, diagnostics, options, null, sources);
            List<Processor> processors = new ArrayList<>();
            if (other != null) {
                processors.add(other);
            }
            processors.add(new PersistenceValidationProcessor(rules));
            task.setProcessors(processors);
            return new Outcome(task.call(), diagnostics.getDiagnostics());
        } finally {
            try (Stream<Path> files = Files.walk(classes)) {
                files.sorted(Comparator.reverseOrder()).map(Path::toFile).forEach(File::delete);
            }
        }
    }

    @Test
    @DisplayName("Should recognise the Template query contract through every specialization, in classes without annotations")
    void shouldRecogniseTemplateQueryContract() throws Exception {
        Recorder recorder = new Recorder();

        Outcome outcome = compile(null, recorder, null, """
                class Service {
                    Template template; DocumentTemplate document;
                    VectorTemplate vector; TimeSeriesTemplate series;
                    void run() {
                        template.query("A"); document.query("C");
                        vector.query("D"); series.query("E");
                    }
                }
                """);

        assertThat(outcome.success()).isTrue();
        assertThat(recorder.describe(Role.QUERY_TEXT)).containsExactly("A@?", "C@?", "D@?", "E@?");
    }

    @Test
    @DisplayName("Should ignore methods that only share a name or an overload with the contracts")
    void shouldIgnoreUnrelatedMethods() throws Exception {
        Recorder recorder = new Recorder();

        compile(null, recorder, null, """
                class Search {
                    String query(String text) { return text; }
                    Object select(Class<?> type) { return type; }
                    Search where(String name) { return this; }
                    void run(DocumentTemplate document) {
                        query("X"); new Search().query("Y"); select(String.class).toString(); where("name").where("other");
                        document.select("a statement, not an entity class");
                    }
                }
                """);

        assertThat(recorder.seen).isEmpty();
    }

    @Test
    @DisplayName("Should recognise a method that implements or inherits the contract")
    void shouldRecogniseOverridesAndInheritance() throws Exception {
        Recorder recorder = new Recorder();

        compile(null, recorder, null, """
                abstract class Custom implements Template { @Override public <T> java.util.stream.Stream<T> query(String text) { return null; } }
                abstract class Derived extends Custom { }
                class Use { void run(Custom custom, Derived derived) { custom.query("OWN"); derived.query("INHERITED"); } }
                """);

        assertThat(recorder.describe(Role.QUERY_TEXT)).containsExactly("OWN@?", "INHERITED@?");
    }

    @Test
    @DisplayName("Should resolve literals, text blocks and constants, and leave everything else unresolved")
    void shouldResolveStaticValues() throws Exception {
        Recorder recorder = new Recorder();

        Outcome outcome = compile(null, recorder, null, """
                class Values {
                    static final String PREFIX = "FROM ";
                    static final String ENTITY = PREFIX + "Product";
                    void run(Template template, String dynamic) {
                        final String local = "local";
                        template.query("literal");
                        template.query(\"\"\"
                                block\"\"\");
                        template.query(ENTITY);
                        template.query(PREFIX + "Order");
                        template.query(("paren"));
                        template.query(local);
                        template.query(dynamic);
                        template.query(dynamic + "BAD");
                        template.query(String.valueOf(1));
                    }
                }
                """);

        assertThat(outcome.success()).isTrue();
        assertThat(recorder.describe(Role.QUERY_TEXT)).containsExactly("literal@?", "block@?", "FROM Product@?", "FROM Order@?",
                "paren@?", "local@?", "?@?", "?@?", "?@?");
    }

    @Test
    @DisplayName("Should associate attribute names with the entity a direct fluent chain establishes")
    void shouldResolveFluentEntityContext() throws Exception {
        Recorder recorder = new Recorder();

        Outcome outcome = compile(null, recorder, null, """
                @Entity class Product { @Id String id; @Column String name; @Column BigDecimal price; }
                @Entity class Article { @Id String id; @Column String title; }
                @Entity class Sensor { @Id String id; @Column double value; }
                class Chains {
                    void run(Template template, VectorTemplate vector, TimeSeriesTemplate series, float[] embedding) {
                        template.select(Product.class).where("name").eq("x").and("price").gt(1).orderBy("name");
                        vector.search(Article.class).vector(embedding).where("title").eq("x").or("subtitle").eq("y");
                        series.select(Sensor.class).where("value").eq(1.0);
                        var detached = template.select(Product.class);
                        detached.where("lost");
                    }
                }
                """);

        assertThat(outcome.success()).isTrue();
        assertThat(recorder.describe(Role.ATTRIBUTE_NAME)).containsExactlyInAnyOrder("name@Product", "price@Product", "name@Product",
                "title@Article", "subtitle@Article", "value@Sensor", "lost@?");
        assertThat(recorder.describe(Role.ENTITY_ENTRY)).containsExactlyInAnyOrder("?@Product", "?@Article", "?@Sensor", "?@Product");
        assertThat(recorder.seen).filteredOn(invocation -> invocation.role() == Role.ATTRIBUTE_NAME)
                .filteredOn(invocation -> invocation.entity().value().isPresent())
                .allMatch(invocation -> invocation.entity().value().orElseThrow().entity().isEntity());
    }

    @Test
    @DisplayName("Should fail the compilation in ERROR mode and attach the diagnostic to the offending argument")
    void shouldReportErrorAtTheArgument() throws Exception {
        Outcome outcome = compile(null, new Recorder(), null, """
                class Service {
                    void run(Template template) {
                        template.query("BAD");
                    }
                }
                """);

        assertThat(outcome.success()).isFalse();
        assertThat(outcome.diagnostics()).filteredOn(item -> item.getKind() == Diagnostic.Kind.ERROR).singleElement()
                .satisfies(item -> {
                    assertThat(item.getMessage(null)).contains("[JNoSQL TST-001] The query BAD is bad. Fix it.");
                    assertThat(item.getLineNumber()).isEqualTo(4);
                    assertThat(item.getColumnNumber()).isEqualTo("        template.query(\"BAD\");".indexOf('"') + 1);
                });
    }

    @Test
    @DisplayName("Should only warn in WARN mode and skip the inspection in OFF mode")
    void shouldHonourModes() throws Exception {
        String code = "class Service { void run(Template template) { template.query(\"BAD\"); } }";
        Recorder off = new Recorder();

        Outcome warn = compile("WARN", new Recorder(), null, code);
        Outcome disabled = compile("OFF", off, null, code);

        assertThat(warn.success()).isTrue();
        assertThat(warn.messages(Diagnostic.Kind.WARNING)).filteredOn(message -> message.contains("[JNoSQL TST-001]")).hasSize(1);
        assertThat(disabled.success()).isTrue();
        assertThat(off.seen).isEmpty();
        assertThat(disabled.messages(Diagnostic.Kind.WARNING)).noneMatch(message -> message.contains("[JNoSQL"));
    }

    @Test
    @DisplayName("Should inspect once and keep other processors and the declaration validation working across rounds")
    void shouldCoexistWithOtherProcessors() throws Exception {
        Recorder recorder = new Recorder();
        MarkerProcessor marker = new MarkerProcessor();

        Outcome outcome = compile(null, recorder, marker, """
                @interface Marker { }
                @Marker @Entity class Plain { @Id String id; }
                class Service { void run(Template template) { template.query("BAD"); template.query("BAD"); } }
                """);

        assertThat(marker.annotated).containsExactly("Plain");
        assertThat(recorder.describe(Role.QUERY_TEXT)).containsExactly("BAD@?", "BAD@?");
        assertThat(outcome.messages(Diagnostic.Kind.ERROR)).filteredOn(message -> message.contains("[JNoSQL TST-001]")).hasSize(2);
    }

    @Test
    @DisplayName("Should report declaration errors without inspecting the invocations the compiler does not analyze")
    void shouldReportDeclarationErrorsFirst() throws Exception {
        Recorder recorder = new Recorder();

        Outcome outcome = compile(null, recorder, null, """
                @Entity class Plain { String name; }
                class Service { void run(Template template) { template.query("BAD"); } }
                """);

        assertThat(outcome.messages(Diagnostic.Kind.ERROR)).filteredOn(message -> message.contains("[JNoSQL ENT-001]")).hasSize(1);
        assertThat(recorder.seen).isEmpty();
    }
}
