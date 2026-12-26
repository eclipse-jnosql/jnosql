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

import org.eclipse.jnosql.mapping.validator.attribute.AttributeValidationRules;
import org.eclipse.jnosql.mapping.validator.config.ValidationConfigurationException;
import org.eclipse.jnosql.mapping.validator.config.ValidationMode;
import org.eclipse.jnosql.mapping.validator.constructor.ConstructorValidationRules;
import org.eclipse.jnosql.mapping.validator.converter.ConverterValidationRules;
import org.eclipse.jnosql.mapping.validator.engine.ValidationEngine;
import org.eclipse.jnosql.mapping.validator.engine.ValidationRule;
import org.eclipse.jnosql.mapping.validator.embeddable.EmbeddableValidationRules;
import org.eclipse.jnosql.mapping.validator.entity.EntityValidationRules;
import org.eclipse.jnosql.mapping.validator.identifier.IdentifierValidationRules;
import org.eclipse.jnosql.mapping.validator.inheritance.InheritanceValidationRules;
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
 * Validates Jakarta NoSQL persistence declarations while the application is compiled.
 * <p>
 * The processor is independent of reflection mapping and of JNoSQL Lite, only observes the compilation
 * (it never claims the annotations, so other processors still receive them) and reports through the compiler
 * {@code Messager}. The mode is read from the compiler option {@code -Ajnosql.mapping.validation.mode}
 * ({@code ERROR} by default, {@code WARN} or {@code OFF}); an unsupported value is a compiler error.
 * Internal implementation; not part of the supported API.
 */
@SupportedAnnotationTypes({"jakarta.nosql.Entity", "jakarta.nosql.MappedSuperclass", "jakarta.nosql.Convert",
        "jakarta.nosql.Converter", "jakarta.nosql.Inheritance", "jakarta.nosql.Embeddable", "jakarta.nosql.DiscriminatorValue",
        "jakarta.nosql.DiscriminatorColumn"})
@SupportedOptions(ValidationMode.PROPERTY)
public final class PersistenceValidationProcessor extends AbstractProcessor {

    private ValidationEngine<EntityDeclaration> entityEngine;
    private ValidationEngine<ConverterDeclaration> converterEngine;
    private ValidationEngine<ConverterCatalog> catalogEngine;
    private ValidationEngine<InheritanceCatalog> inheritanceEngine;
    private ValidationEngine<EmbeddingContext> embeddingEngine;
    private InheritanceNodeReader nodeReader;
    private DiagnosticReporter reporter;
    private EntityDeclarationReader entityReader;
    private ConverterReader converterReader;
    private Annotations annotations;
    private final Map<String, ConverterDeclaration> autoApplied = new TreeMap<>();
    private final Map<String, TypeElement> converterElements = new TreeMap<>();
    private final Map<String, InheritanceNode> nodes = new TreeMap<>();
    private final Map<String, EntityDeclaration> declarations = new TreeMap<>();
    private final Map<String, TypeElement> typeElements = new TreeMap<>();
    private final Set<String> deferred = new TreeSet<>();

    @Override
    public synchronized void init(ProcessingEnvironment environment) {
        super.init(environment);
        try {
            ValidationMode mode = ValidationMode.resolve(environment.getOptions().get(ValidationMode.PROPERTY));
            if (mode.isEnabled()) {
                this.entityEngine = ValidationEngine.of(mode, entityRules());
                this.converterEngine = ValidationEngine.of(mode, ConverterValidationRules.declarationRules());
                this.catalogEngine = ValidationEngine.of(mode, ConverterValidationRules.catalogRules());
                this.inheritanceEngine = ValidationEngine.of(mode, InheritanceValidationRules.rules());
                this.embeddingEngine = ValidationEngine.of(mode, EmbeddableValidationRules.contextRules());
                this.reporter = new DiagnosticReporter(environment.getMessager(), mode);
                this.annotations = new Annotations(environment.getElementUtils());
                TypeDescriptors descriptors = new TypeDescriptors(environment.getTypeUtils());
                this.nodeReader = new InheritanceNodeReader(environment.getTypeUtils(), annotations);
                this.converterReader = new ConverterReader(environment.getTypeUtils(), annotations, descriptors);
                this.entityReader = new EntityDeclarationReader(environment.getTypeUtils(), annotations,
                        descriptors, converterReader);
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
        if (entityEngine == null) {
            return false;
        }
        Set<TypeElement> entities = new TreeSet<>(Comparator.comparing(type -> type.getQualifiedName().toString()));
        Map<String, TypeElement> converters = new TreeMap<>();
        for (TypeElement annotation : supported) {
            String name = annotation.getQualifiedName().toString();
            for (Element element : round.getElementsAnnotatedWith(annotation)) {
                collect(name, element, entities, converters);
            }
        }
        deferred.stream().map(name -> processingEnv.getElementUtils().getTypeElement(name))
                .filter(java.util.Objects::nonNull).forEach(entities::add);
        entities.forEach(this::validateEntity);
        converters.forEach((name, type) -> validateConverter(type));
        validateCatalog();
        validateEmbeddings();
        validateHierarchies();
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
        reporter.report(type, entityEngine.validate(declaration).violations());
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
                .forEach(owner -> embeddingEngine.validate(new EmbeddingContext(owner, known)).violations()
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
        inheritanceEngine.validate(catalog).violations()
                .forEach(violation -> reporter.report(typeElements.get(violation.subject()), List.of(violation)));
    }

    private void validateConverter(TypeElement type) {
        ConverterDeclaration declaration = converterReader.read(type);
        converterElements.put(declaration.qualifiedName(), type);
        if (declaration.autoApply()) {
            autoApplied.put(declaration.qualifiedName(), declaration);
        }
        reporter.report(type, converterEngine.validate(declaration).violations());
    }

    private void validateCatalog() {
        if (autoApplied.size() < 2) {
            return;
        }
        catalogEngine.validate(new ConverterCatalog(new ArrayList<>(autoApplied.values()))).violations()
                .forEach(violation -> reporter.report(converterElements.get(violation.subject()), List.of(violation)));
    }

    private static List<ValidationRule<EntityDeclaration>> entityRules() {
        List<ValidationRule<EntityDeclaration>> rules = new ArrayList<>(EntityValidationRules.rules());
        rules.addAll(IdentifierValidationRules.rules());
        rules.addAll(ConstructorValidationRules.rules());
        rules.addAll(AttributeValidationRules.rules());
        rules.addAll(ConverterValidationRules.usageRules());
        rules.addAll(EmbeddableValidationRules.declarationRules());
        return List.copyOf(rules);
    }
}
