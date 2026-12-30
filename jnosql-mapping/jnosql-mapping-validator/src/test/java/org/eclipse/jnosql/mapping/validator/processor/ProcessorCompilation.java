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

import javax.annotation.processing.Processor;
import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.ToolProvider;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.io.IOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/**
 * Compiles in-memory sources with the validation processor, and optionally other processors, without writing or
 * loading any class. Test support, not a test.
 */
final class ProcessorCompilation {

    record Outcome(boolean success, List<String> errors, List<String> warnings) {

        List<String> errorsOf(String ruleId) {
            return errors.stream().filter(message -> message.contains("[JNoSQL " + ruleId + "]")).toList();
        }

        List<String> jnosqlErrors() {
            return errors.stream().filter(message -> message.contains("[JNoSQL")).toList();
        }
    }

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

    private static final String PREFIX = "package app; import jakarta.nosql.*; import jakarta.data.repository.*; import jakarta.data.page.*; "
            + "import jakarta.data.*; import java.util.*; import java.math.*; ";

    /**
     * Requests no mode option, so the processor applies its default mode.
     */
    static final String UNSET = "<unset>";

    private ProcessorCompilation() {
    }

    /**
     * Adds the mode option. A {@code null} mode requests {@code ERROR} explicitly; {@link #UNSET} adds nothing.
     */
    static void addMode(List<String> options, String mode) {
        if (!UNSET.equals(mode)) {
            options.add("-Ajnosql.mapping.validation.mode=" + (mode == null ? "ERROR" : mode));
        }
    }

    static Outcome compile(String mode, String code, Processor... others) throws Exception {
        return compile(mode, code, null, others);
    }

    /**
     * Compiles the code of another module first, without validation, and validates the code that references it with
     * the classes of that module on the classpath only, as an application would see a dependency.
     */
    static Outcome compileAgainst(String mode, String dependencyType, String dependency, String code) throws Exception {
        Path classes = Files.createTempDirectory("jnosql-dependency");
        try {
            DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
            boolean compiled = ToolProvider.getSystemJavaCompiler().getTask(null, null, diagnostics,
                    List.of("-proc:none", "-classpath", classpath(null), "-d", classes.toString()), null,
                    List.of(new Source("dependency." + dependencyType, PREFIX.replace("package app;", "package dependency;") + dependency))).call();
            if (!compiled) {
                throw new IllegalStateException("The dependency does not compile: " + messages(diagnostics, Diagnostic.Kind.ERROR));
            }
            return compile(mode, code, classes);
        } finally {
            deleteRecursively(classes);
        }
    }

    private static String classpath(Path extra) throws Exception {
        List<String> entries = new ArrayList<>();
        entries.add(new File(Entity.class.getProtectionDomain().getCodeSource().getLocation().toURI()).getPath());
        entries.add(new File(jakarta.data.repository.Repository.class.getProtectionDomain().getCodeSource().getLocation().toURI()).getPath());
        if (extra != null) {
            entries.add(extra.toString());
        }
        return String.join(File.pathSeparator, entries);
    }

    private static Outcome compile(String mode, String code, Path dependency, Processor... others) throws Exception {
        DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
        String classpath = classpath(dependency);
        Path generated = Files.createTempDirectory("jnosql-validator");
        List<String> options = new ArrayList<>(List.of("-proc:only", "-classpath", classpath, "-s",
                generated.toString()));
        addMode(options, mode);
        String source = PREFIX + code;
        JavaCompiler.CompilationTask task = ToolProvider.getSystemJavaCompiler().getTask(null, null, diagnostics,
                options, null, List.of(new Source("app.Declarations", source)));
        List<Processor> processors = new ArrayList<>(List.of(others));
        processors.add(new PersistenceValidationProcessor());
        task.setProcessors(processors);
        boolean success = task.call();
        deleteRecursively(generated);
        return new Outcome(success, messages(diagnostics, Diagnostic.Kind.ERROR),
                messages(diagnostics, Diagnostic.Kind.WARNING));
    }

    private static void deleteRecursively(Path directory) throws IOException {
        try (Stream<Path> files = Files.walk(directory)) {
            files.sorted(Comparator.reverseOrder()).map(Path::toFile).forEach(File::delete);
        }
    }

    private static List<String> messages(DiagnosticCollector<JavaFileObject> diagnostics, Diagnostic.Kind kind) {
        return diagnostics.getDiagnostics().stream().filter(item -> item.getKind() == kind)
                .map(item -> item.getMessage(null)).toList();
    }
}
