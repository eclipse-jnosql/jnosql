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
package org.eclipse.jnosql.mapping.validator.runtime;

import org.eclipse.jnosql.mapping.validator.config.ValidationMode;
import org.eclipse.jnosql.mapping.validator.diagnostic.ValidationViolation;
import org.eclipse.jnosql.mapping.validator.engine.MappingEngines;
import org.eclipse.jnosql.mapping.validator.engine.RepositoryEngines;
import org.eclipse.jnosql.mapping.validator.model.ConverterCatalog;
import org.eclipse.jnosql.mapping.validator.model.ConverterDeclaration;
import org.eclipse.jnosql.mapping.validator.model.EmbeddingContext;
import org.eclipse.jnosql.mapping.validator.model.EntityDeclaration;
import org.eclipse.jnosql.mapping.validator.model.InheritanceCatalog;
import org.eclipse.jnosql.mapping.validator.model.InheritanceNode;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Validates the persistence mappings of loaded classes with the rules the annotation processor uses, without
 * depending on a mapping implementation or on annotation processing. The caller owns the reporting policy: this
 * type only returns the violations, ordered and without duplicates.
 * Internal implementation; not part of the supported API.
 */
public final class RuntimeMappingValidator {

    private final ValidationMode mode;
    private final MappingEngines engines;
    private final RepositoryEngines repositoryEngines;
    private final ClassDeclarationReader reader = new ClassDeclarationReader();
    private final RepositoryClassReader repositoryReader = new RepositoryClassReader();

    private RuntimeMappingValidator(ValidationMode mode) {
        this.mode = mode;
        this.engines = mode.isEnabled() ? MappingEngines.of(mode) : null;
        this.repositoryEngines = mode.isEnabled() ? RepositoryEngines.of(mode) : null;
    }

    /**
     * Creates a validator for a mode. The rules are composed once, so reuse the instance.
     *
     * @param mode the validation mode
     * @return the validator
     * @throws NullPointerException when {@code mode} is {@code null}
     */
    public static RuntimeMappingValidator of(ValidationMode mode) {
        return new RuntimeMappingValidator(Objects.requireNonNull(mode, "mode is required"));
    }

    /**
     * Validates the mapped classes, together with the embeddables, converters and mapped superclasses they use.
     * With {@link ValidationMode#OFF} nothing is read from the classes.
     *
     * @param classes the entity, embeddable and mapped superclass types to validate
     * @return the violations, ordered and without duplicates; empty when the mapping is valid
     * @throws NullPointerException when {@code classes} is {@code null}
     */
    public List<ValidationViolation> validate(Collection<Class<?>> classes) {
        Objects.requireNonNull(classes, "classes is required");
        if (!mode.isEnabled()) {
            return List.of();
        }
        Map<String, EntityDeclaration> declarations = new TreeMap<>();
        Map<String, InheritanceNode> nodes = new TreeMap<>();
        Map<String, ConverterDeclaration> converters = new TreeMap<>();
        Set<ValidationViolation> violations = new TreeSet<>();
        classes.forEach(type -> read(type, declarations, nodes, converters));
        declarations.values().forEach(declaration -> violations.addAll(engines.entity().validate(declaration).violations()));
        converters.values().forEach(converter -> violations.addAll(engines.converter().validate(converter).violations()));
        List<ConverterDeclaration> autoApplied = converters.values().stream().filter(ConverterDeclaration::autoApply).toList();
        if (autoApplied.size() > 1) {
            violations.addAll(engines.catalog().validate(new ConverterCatalog(autoApplied)).violations());
        }
        List<EntityDeclaration> known = new ArrayList<>(declarations.values());
        known.stream().filter(EntityDeclaration::hasAttributeMapping)
                .forEach(owner -> violations.addAll(engines.embedding().validate(new EmbeddingContext(owner, known)).violations()));
        violations.addAll(engines.inheritance().validate(new InheritanceCatalog(new ArrayList<>(nodes.values()), known))
                .violations());
        return List.copyOf(violations);
    }

    /**
     * Validates the repository interfaces with the rules the annotation processor uses. With
     * {@link ValidationMode#OFF} nothing is read from the repositories.
     *
     * @param repositories the repository interfaces to validate
     * @return the violations, ordered and without duplicates; empty when the repositories are valid
     * @throws NullPointerException when {@code repositories} is {@code null}
     */
    public List<ValidationViolation> validateRepositories(Collection<Class<?>> repositories) {
        Objects.requireNonNull(repositories, "repositories is required");
        if (!mode.isEnabled()) {
            return List.of();
        }
        Set<ValidationViolation> violations = new TreeSet<>();
        repositories.forEach(repository -> violations.addAll(repositoryEngines.repository()
                .validate(repositoryReader.read(repository)).violations()));
        return List.copyOf(violations);
    }

    private void read(Class<?> type, Map<String, EntityDeclaration> declarations, Map<String, InheritanceNode> nodes,
                      Map<String, ConverterDeclaration> converters) {
        EntityDeclaration declaration = reader.read(type);
        if (declarations.putIfAbsent(declaration.qualifiedName(), declaration) != null) {
            return;
        }
        nodes.put(declaration.qualifiedName(), reader.node(type));
        reader.superclass(type).ifPresent(parent -> read(parent, declarations, nodes, converters));
        reader.embeddedTypes(type).forEach(embeddable -> read(embeddable, declarations, nodes, converters));
        reader.converterTypes(type).forEach(converter -> {
            ConverterDeclaration found = reader.converter(converter);
            converters.putIfAbsent(found.qualifiedName(), found);
        });
    }
}
