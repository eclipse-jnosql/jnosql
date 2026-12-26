/*
 *  Copyright (c) 2022 Contributors to the Eclipse Foundation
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
package org.eclipse.jnosql.mapping.reflection;


import jakarta.annotation.PostConstruct;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Inject;
import jakarta.nosql.Entity;
import org.eclipse.jnosql.mapping.metadata.ClassConverter;
import org.eclipse.jnosql.mapping.metadata.ClassInformationNotFoundException;
import org.eclipse.jnosql.mapping.metadata.EntitiesMetadata;
import org.eclipse.jnosql.mapping.metadata.EntityMetadata;
import org.eclipse.jnosql.mapping.metadata.GroupEntityMetadata;
import org.eclipse.jnosql.mapping.metadata.InheritanceMetadata;
import org.eclipse.jnosql.mapping.metadata.ProjectionMetadata;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.logging.Logger;
import java.util.stream.Collectors;

/**
 * The default implementation of {@link EntityMetadata}.
 * It's storage the class information in a {@link ConcurrentHashMap}
 */
@ApplicationScoped
public class DefaultEntitiesMetadata implements EntitiesMetadata {

    private static final Logger LOGGER = Logger.getLogger(DefaultEntitiesMetadata.class.getName());
    private final Map<String, EntityMetadata> mappings;

    private final  Map<Class<?>, EntityMetadata> classes;

    private final  Map<String, EntityMetadata> findBySimpleName;

    private final  Map<String, EntityMetadata> findByClassName;

    private final Map<Class<?>, ProjectionMetadata> projections;

    private final  Map<String, EntityMetadata> findByMappingName;

    private final ClassConverter converter;

    @Inject
    private GroupEntityMetadata extension;

    private EntityValidator validator;

    /**
     * Creates the default entity metadata registry.
     */
    protected DefaultEntitiesMetadata() {
        this.mappings = new ConcurrentHashMap<>();
        this.classes = new ConcurrentHashMap<>();
        this.findBySimpleName = new ConcurrentHashMap<>();
        this.findByClassName = new ConcurrentHashMap<>();
        this.converter = new ReflectionClassConverter();
        this.projections = new ConcurrentHashMap<>();
        this.findByMappingName = new ConcurrentHashMap<>();
    }

    DefaultEntitiesMetadata(GroupEntityMetadata extension, EntityValidator validator) {
        this();
        this.extension = extension;
        this.validator = validator;
    }

    /**
     * Initializes discovered entity metadata.
     */
    @PostConstruct
    void init() {
        LOGGER.fine(() -> "Init DefaultEntitiesMetadata");
        if (validator == null) {
            validator = EntityValidator.fromConfiguration();
        }
        validator.validate(this::discoveredEntities);
        classes.putAll(extension.classes());
        extension.classes().values().forEach(e -> findByMappingName.put(e.mappingName(), e));
        classes.values().forEach(r -> findByClassName.put(r.className(), r));
        extension.mappings().forEach((k, v) -> mappings.put(k.toUpperCase(Locale.US), v));
        mappings.values().forEach(r -> {
            findBySimpleName.put(r.simpleName(), r);
            findByClassName.put(r.className(), r);
        });
        projections.putAll(extension.projections());
        LOGGER.fine(() -> "DefaultEntitiesMetadata initialized with " + mappings.size() + " entities.");
    }

    private Collection<EntityMetadata> discoveredEntities() {
        Set<EntityMetadata> entities = new LinkedHashSet<>(extension.classes().values());
        entities.addAll(extension.mappings().values());
        return entities;
    }

    EntityMetadata load(Class<?> type) {
        EntityMetadata metadata = converter.apply(type);
        validator.validate(metadata);
        if (metadata.hasEntityName()) {
            mappings.put(metadata.name().toUpperCase(Locale.US), metadata);
        }
        this.findBySimpleName.put(type.getSimpleName(), metadata);
        this.findByClassName.put(type.getName(), metadata);
        this.findByMappingName.put(metadata.mappingName(), metadata);
        return metadata;
    }

    @Override
    public EntityMetadata get(Class<?> entity) {
        return classes.computeIfAbsent(entity, this::load);
    }

    @Override
    public Map<String, InheritanceMetadata> findByParentGroupByDiscriminatorValue(Class<?> parent) {
        Objects.requireNonNull(parent, "parent is required");
        return this.classes.values().stream()
                .flatMap(c -> c.inheritance().stream())
                .filter(p -> p.isParent(parent))
                .collect(Collectors.toMap(InheritanceMetadata::discriminatorValue, Function.identity()));
    }

    @Override
    public EntityMetadata findByName(String name) {
        Objects.requireNonNull(name, "name is required");
        return Optional.ofNullable(mappings.get(name.toUpperCase(Locale.US)))
                .orElseThrow(() -> new ClassInformationNotFoundException("There is not entity found with the name: " + name));

    }

    @Override
    public Optional<EntityMetadata> findBySimpleName(String name) {
        Objects.requireNonNull(name, "name is required");
        return Optional.ofNullable(findBySimpleName.get(name));
    }

    @Override
    public Optional<EntityMetadata> findByClassName(String name) {
        Objects.requireNonNull(name, "name is required");
        return Optional.ofNullable(findByClassName.get(name));
    }

    @Override
    public Optional<EntityMetadata> findByMappingName(String mappingName) {
        Objects.requireNonNull(mappingName, "mappingName is required");
        return Optional.ofNullable(findByMappingName.get(mappingName));
    }

    @Override
    public Optional<ProjectionMetadata> projection(Class<?> projection) {
        Objects.requireNonNull(projection, "projection is required");
        return Optional.ofNullable(projections.get(projection));
    }

    void projectionFound(@Observes ProjectionFound projectionFound) {
        LOGGER.fine(() -> "Adding projection: " + projectionFound);
        Class<?> type = projectionFound.type();
        if(type.getAnnotation(Entity.class) != null) {
            LOGGER.fine(() -> "Ignoring projection, because it is an entity: " + type);
            return;
        }
        Function<Class<?>, ProjectionMetadata> projectionConverter = new ProjectionConverter();
        ProjectionMetadata apply = projectionConverter.apply(type);
        this.projections.put(type, apply);
    }


    @Override
    public String toString() {
        return "DefaultEntitiesMetadata{" +
                "mappings=" + mappings +
                ", classes=" + classes +
                ", findBySimpleName=" + findBySimpleName +
                ", findByClassName=" + findByClassName +
                ", projections=" + projections +
                ", converter=" + converter +
                ", extension=" + extension +
                '}';
    }
}
