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

import org.eclipse.jnosql.mapping.validator.config.ValidationConfigurationException;
import org.eclipse.jnosql.mapping.validator.config.ValidationMode;
import org.eclipse.jnosql.mapping.validator.engine.ValidationEngine;
import org.eclipse.jnosql.mapping.validator.engine.ValidationResult;
import org.eclipse.jnosql.mapping.validator.engine.ValidationRule;
import org.eclipse.jnosql.mapping.validator.entity.EntityValidationRules;
import org.eclipse.jnosql.mapping.validator.identifier.IdentifierValidationRules;
import org.eclipse.jnosql.mapping.validator.model.EntityDeclaration;

import javax.annotation.processing.AbstractProcessor;
import javax.annotation.processing.ProcessingEnvironment;
import javax.annotation.processing.RoundEnvironment;
import javax.annotation.processing.SupportedAnnotationTypes;
import javax.annotation.processing.SupportedOptions;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.TypeElement;
import javax.tools.Diagnostic;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * Validates Jakarta NoSQL persistence declarations while the application is compiled.
 * <p>
 * The processor is independent of reflection mapping and of JNoSQL Lite, only observes the compilation
 * (it never claims the annotations, so other processors still receive them) and reports through the compiler
 * {@code Messager}. The mode is read from the compiler option {@code -Ajnosql.mapping.validation.mode}
 * ({@code ERROR} by default, {@code WARN} or {@code OFF}); an unsupported value is a compiler error.
 * Internal implementation; not part of the supported API.
 */
@SupportedAnnotationTypes({"jakarta.nosql.Entity", "jakarta.nosql.MappedSuperclass"})
@SupportedOptions(ValidationMode.PROPERTY)
public final class PersistenceValidationProcessor extends AbstractProcessor {

    private ValidationEngine<EntityDeclaration> engine;
    private DiagnosticReporter reporter;
    private EntityDeclarationReader reader;

    @Override
    public synchronized void init(ProcessingEnvironment environment) {
        super.init(environment);
        try {
            ValidationMode mode = ValidationMode.resolve(environment.getOptions().get(ValidationMode.PROPERTY));
            if (mode.isEnabled()) {
                this.engine = ValidationEngine.of(mode, rules());
                this.reporter = new DiagnosticReporter(environment.getMessager(), mode);
                this.reader = new EntityDeclarationReader(environment.getTypeUtils());
            }
        } catch (ValidationConfigurationException exception) {
            environment.getMessager().printMessage(Diagnostic.Kind.ERROR,
                    "[JNoSQL] " + exception.getMessage() + " Pass it as -A" + ValidationMode.PROPERTY + "=<mode>.");
        }
    }

    @Override
    public SourceVersion getSupportedSourceVersion() {
        return SourceVersion.latestSupported();
    }

    @Override
    public boolean process(Set<? extends TypeElement> annotations, RoundEnvironment round) {
        if (engine == null) {
            return false;
        }
        Set<TypeElement> types = new TreeSet<>(Comparator.comparing(type -> type.getQualifiedName().toString()));
        annotations.forEach(annotation -> round.getElementsAnnotatedWith(annotation).stream()
                .filter(TypeElement.class::isInstance).map(TypeElement.class::cast).forEach(types::add));
        for (TypeElement type : types) {
            ValidationResult result = engine.validate(reader.read(type));
            reporter.report(type, result.violations());
        }
        return false;
    }

    private static List<ValidationRule<EntityDeclaration>> rules() {
        List<ValidationRule<EntityDeclaration>> rules = new ArrayList<>(EntityValidationRules.rules());
        rules.addAll(IdentifierValidationRules.rules());
        return List.copyOf(rules);
    }
}
