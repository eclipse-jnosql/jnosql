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
import org.eclipse.jnosql.mapping.validator.engine.MappingEngines;
import org.eclipse.jnosql.mapping.validator.engine.QueryEngines;
import org.eclipse.jnosql.mapping.validator.engine.RepositoryEngines;
import org.eclipse.jnosql.mapping.validator.engine.ValidationRule;
import org.eclipse.jnosql.mapping.validator.invocation.MethodContracts;
import org.eclipse.jnosql.mapping.validator.invocation.QueryInvocation;
import org.eclipse.jnosql.mapping.validator.invocation.QueryInvocationRules;
import org.eclipse.jnosql.mapping.validator.model.ConverterCatalog;
import org.eclipse.jnosql.mapping.validator.model.ConverterDeclaration;
import org.eclipse.jnosql.mapping.validator.model.EmbeddingContext;
import org.eclipse.jnosql.mapping.validator.model.EntityDeclaration;
import org.eclipse.jnosql.mapping.validator.model.InheritanceCatalog;
import org.eclipse.jnosql.mapping.validator.model.InheritanceNode;

import javax.annotation.processing.AbstractProcessor;
import javax.annotation.processing.ProcessingEnvironment;
import javax.annotation.processing.RoundEnvironment;
import javax.annotation.processing.SupportedAnnotationTypes;
import javax.annotation.processing.SupportedOptions;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.Element;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.TypeKind;
import javax.tools.Diagnostic;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Validates Jakarta NoSQL persistence declarations and the Jakarta Data repositories while the application is compiled.
 * <p>
 * The processor is independent of reflection mapping and of JNoSQL Lite, only observes the compilation
 * (it never claims the annotations, so other processors still receive them) and reports through the compiler
 * {@code Messager}. The mode is read from the compiler option {@code -Ajnosql.mapping.validation.mode}
 * ({@code ERROR} by default, {@code WARN} or {@code OFF}); an unsupported value is a compiler error.
 * Internal implementation; not part of the supported API.
 */
@SupportedAnnotationTypes({"jakarta.nosql.Entity", "jakarta.nosql.MappedSuperclass", "jakarta.nosql.Convert",
        "jakarta.nosql.Converter", "jakarta.nosql.Inheritance", "jakarta.nosql.Embeddable", "jakarta.nosql.DiscriminatorValue",
        "jakarta.nosql.DiscriminatorColumn", "jakarta.data.repository.Repository"})
@SupportedOptions(ValidationMode.PROPERTY)
public final class PersistenceValidationProcessor extends AbstractProcessor {

    private static final String REPOSITORY = "jakarta.data.repository.Repository";

    private final List<ValidationRule<QueryInvocation>> invocationRules;
    private MappingEngines engines;
    private InheritanceNodeReader nodeReader;
    private DiagnosticReporter reporter;
    private EntityDeclarationReader entityReader;
    private ConverterReader converterReader;
    private RepositoryValidation repositoryValidation;
    private Annotations annotations;
    private final Map<String, ConverterDeclaration> autoApplied = new TreeMap<>();
    private final Map<String, TypeElement> converterElements = new TreeMap<>();
    private final Map<String, InheritanceNode> nodes = new TreeMap<>();
    private final Map<String, EntityDeclaration> declarations = new TreeMap<>();
    private final Map<String, TypeElement> typeElements = new TreeMap<>();
    private final Set<String> deferred = new TreeSet<>();

    /**
     * Creates the processor the compiler discovers, with the standard query invocation rules.
     */
    public PersistenceValidationProcessor() {
        this(QueryInvocationRules.rules());
    }

    PersistenceValidationProcessor(List<ValidationRule<QueryInvocation>> invocationRules) {
        this.invocationRules = List.copyOf(invocationRules);
    }
    @Override
    public synchronized void init(ProcessingEnvironment environment) {
        super.init(environment);
        try {
            ValidationMode mode = ValidationMode.resolve(environment.getOptions().get(ValidationMode.PROPERTY));
            if (mode.isEnabled()) {
                this.engines = MappingEngines.of(mode);
                this.reporter = new DiagnosticReporter(environment.getMessager(), mode);
                this.annotations = new Annotations(environment.getElementUtils());
                TypeDescriptors descriptors = new TypeDescriptors(environment.getTypeUtils());
                this.nodeReader = new InheritanceNodeReader(environment.getTypeUtils(), annotations);
                this.converterReader = new ConverterReader(environment.getTypeUtils(), annotations, descriptors);
                this.entityReader = new EntityDeclarationReader(environment.getTypeUtils(), annotations,
                        descriptors, converterReader);
                this.repositoryValidation = new RepositoryValidation(environment.getElementUtils(), RepositoryEngines.of(mode),
                        new RepositoryDeclarationReader(environment.getElementUtils(), descriptors,
                                new DeclaredAnnotations(environment.getTypeUtils()), entityReader), reporter);
                if (!invocationRules.isEmpty()) {
                    QueryInspection.register(environment, MethodContracts.standard(),
                            new EntityContexts(environment.getElementUtils(), entityReader, declarations::values),
                            QueryEngines.of(mode, invocationRules), reporter);
                }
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
    public boolean process(Set<? extends TypeElement> supported, RoundEnvironment round) {
        if (engines == null) {
            return false;
        }
        Set<TypeElement> entities = new TreeSet<>(Comparator.comparing(type -> type.getQualifiedName().toString()));
        Map<String, TypeElement> converters = new TreeMap<>();
        List<TypeElement> repositories = new ArrayList<>();
        for (TypeElement annotation : supported) {
            String name = annotation.getQualifiedName().toString();
            for (Element element : round.getElementsAnnotatedWith(annotation)) {
                if (REPOSITORY.equals(name) && element instanceof TypeElement type) {
                    repositories.add(type);
                } else {
                    collect(name, element, entities, converters);
                }
            }
        }
        deferred.stream().map(name -> processingEnv.getElementUtils().getTypeElement(name))
                .filter(java.util.Objects::nonNull).forEach(entities::add);
        entities.forEach(this::validateEntity);
        converters.forEach((name, type) -> validateConverter(type));
        validateCatalog();
        validateEmbeddings();
        validateHierarchies();
        repositoryValidation.validate(repositories);
        return false;
    }

    private void collect(String annotation, Element element, Set<TypeElement> entities,
                         Map<String, TypeElement> converters) {
        if (element instanceof TypeElement type && (Annotations.ENTITY.equals(annotation)
                || Annotations.MAPPED_SUPERCLASS.equals(annotation)
                || Annotations.INHERITANCE.equals(annotation) || Annotations.EMBEDDABLE.equals(annotation)
                || Annotations.DISCRIMINATOR_VALUE.equals(annotation)
                || Annotations.DISCRIMINATOR_COLUMN.equals(annotation))) {
            entities.add(type);
        } else if (element instanceof TypeElement type && Annotations.CONVERTER.equals(annotation)) {
            converters.put(type.getQualifiedName().toString(), type);
        } else if (Annotations.CONVERT.equals(annotation)) {
            annotations.type(element, Annotations.CONVERT).filter(mirror -> mirror.getKind() == TypeKind.DECLARED)
                    .map(mirror -> (TypeElement) processingEnv.getTypeUtils().asElement(mirror))
                    .ifPresent(type -> converters.put(type.getQualifiedName().toString(), type));
        }
    }

    private void validateEntity(TypeElement type) {
        EntityDeclaration declaration = entityReader.read(type);
        declarations.put(declaration.qualifiedName(), declaration);
        if (entityReader.hasUnresolvedFieldTypes(type)) {
            deferred.add(declaration.qualifiedName());
        } else {
            deferred.remove(declaration.qualifiedName());
        }
        register(type);
        nodeReader.superclass(type).ifPresent(this::register);
        reporter.report(type, engines.entity().validate(declaration).violations());
        discoverEmbeddables(type);
    }

    private void discoverEmbeddables(TypeElement type) {
        entityReader.embeddedTypes(type).forEach(embeddable -> {
            String name = embeddable.getQualifiedName().toString();
            if (!declarations.containsKey(name)) {
                declarations.put(name, entityReader.read(embeddable));
                register(embeddable);
                discoverEmbeddables(embeddable);
            }
        });
    }

    private void validateEmbeddings() {
        List<EntityDeclaration> known = new ArrayList<>(declarations.values());
        known.stream().filter(EntityDeclaration::hasAttributeMapping)
                .forEach(owner -> engines.embedding().validate(new EmbeddingContext(owner, known)).violations()
                        .forEach(violation -> reporter.report(typeElements.get(violation.subject()),
                                List.of(violation))));
    }

    private void register(TypeElement type) {
        String name = type.getQualifiedName().toString();
        typeElements.put(name, type);
        nodes.put(name, nodeReader.read(type));
    }

    private void validateHierarchies() {
        InheritanceCatalog catalog = new InheritanceCatalog(new ArrayList<>(nodes.values()),
                new ArrayList<>(declarations.values()));
        engines.inheritance().validate(catalog).violations()
                .forEach(violation -> reporter.report(typeElements.get(violation.subject()), List.of(violation)));
    }

    private void validateConverter(TypeElement type) {
        ConverterDeclaration declaration = converterReader.read(type);
        converterElements.put(declaration.qualifiedName(), type);
        if (declaration.autoApply()) {
            autoApplied.put(declaration.qualifiedName(), declaration);
        }
        reporter.report(type, engines.converter().validate(declaration).violations());
    }

    private void validateCatalog() {
        if (autoApplied.size() < 2) {
            return;
        }
        engines.catalog().validate(new ConverterCatalog(new ArrayList<>(autoApplied.values()))).violations()
                .forEach(violation -> reporter.report(converterElements.get(violation.subject()), List.of(violation)));
    }
}
