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
package org.eclipse.jnosql.mapping.validator.query;

import org.eclipse.jnosql.mapping.validator.attribute.EffectivePaths;
import org.eclipse.jnosql.mapping.validator.attribute.PersistentPath;
import org.eclipse.jnosql.mapping.validator.identifier.LogicalIdentifier;
import org.eclipse.jnosql.mapping.validator.identifier.LogicalIdentifiers;
import org.eclipse.jnosql.mapping.validator.model.AttributeDeclaration;
import org.eclipse.jnosql.mapping.validator.model.EntityDeclaration;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * Resolves the names a query uses against the persistent attributes of an entity, from its declaration alone.
 * <p>
 * Queries address attributes by Java property name, which is what the mapping converts into the storage name.
 * Properties are therefore looked up first, including the nested path of an embedded attribute
 * ({@code address.city}) and its camel-case form ({@code addressCity}); the name {@code id} stands for the effective
 * identifier when no property has that name. A name that is not a property but matches a storage name is reported
 * apart, because the mapping passes unknown names through to the database unchanged. The persistent paths, their
 * storage names and the identifier come from {@link EffectivePaths} and {@link LogicalIdentifiers}, so the
 * entity mapping conventions are not repeated here.
 * Internal implementation; not part of the supported API.
 */
public final class PersistentAttributes {

    private static final String CAMEL_CASE = "(?<=[a-z])(?=[A-Z])|(?<=[A-Z])(?=[A-Z][a-z])";
    private static final String ID = "id";
    private static final PersistentAttributes UNRESOLVED = new PersistentAttributes(Map.of(), Map.of(), null, false, false);

    private final Map<String, AttributeResolution> properties;
    private final Map<String, AttributeResolution> storageNames;
    private final AttributeResolution identifier;
    private final boolean ambiguousIdentifier;
    private final boolean complete;

    private PersistentAttributes(Map<String, AttributeResolution> properties, Map<String, AttributeResolution> storageNames,
                                 AttributeResolution identifier, boolean ambiguousIdentifier, boolean complete) {
        this.properties = properties;
        this.storageNames = storageNames;
        this.identifier = identifier;
        this.ambiguousIdentifier = ambiguousIdentifier;
        this.complete = complete;
    }

    /**
     * Returns the attributes of an entity whose declaration is not available, so every name stays unresolved.
     *
     * @return attributes that resolve every name as {@link AttributeResolution.Status#UNRESOLVED}
     */
    public static PersistentAttributes unresolved() {
        return UNRESOLVED;
    }

    /**
     * Indexes the persistent attributes of an entity.
     *
     * @param owner the entity, with its inherited attributes
     * @param known the known declarations, from which the embeddables are looked up
     * @return the attributes
     * @throws NullPointerException when an argument is {@code null}
     */
    public static PersistentAttributes of(EntityDeclaration owner, Collection<EntityDeclaration> known) {
        Objects.requireNonNull(owner, "owner is required");
        Objects.requireNonNull(known, "known is required");
        Map<String, EntityDeclaration> embeddables = new TreeMap<>();
        known.stream().filter(EntityDeclaration::embeddable)
                .forEach(declaration -> embeddables.putIfAbsent(declaration.qualifiedName(), declaration));
        LogicalIdentifiers identifiers = LogicalIdentifiers.of(owner);
        String identifierProperty = identifiers.effective().map(LogicalIdentifier::property).orElse(null);
        Map<String, AttributeResolution> properties = new LinkedHashMap<>();
        Map<String, AttributeResolution> storageNames = new LinkedHashMap<>();
        for (PersistentPath path : EffectivePaths.of(owner, known).paths()) {
            attributeAt(owner, embeddables, path.logicalPath()).ifPresent(attribute -> {
                AttributeResolution resolution = resolution(path, attribute, identifierProperty);
                properties.putIfAbsent(path.logicalPath(), resolution);
                if (!path.group()) {
                    storageNames.putIfAbsent(resolution.storageName(), resolution);
                }
            });
        }
        AttributeResolution identifier = identifierProperty == null ? null : properties.get(identifierProperty);
        return new PersistentAttributes(properties, storageNames, identifier, identifiers.isAmbiguous(),
                isComplete(owner, embeddables, new HashSet<>()));
    }

    /**
     * Resolves a name used by a query.
     *
     * @param name the property path, camel-case path, {@code id} alias or storage name
     * @return the resolution, never {@code null}
     * @throws NullPointerException when the name is {@code null}
     */
    public AttributeResolution resolve(String name) {
        Objects.requireNonNull(name, "name is required");
        AttributeResolution property = properties.get(name);
        if (property != null) {
            return property;
        }
        if (ID.equalsIgnoreCase(name) && (identifier != null || ambiguousIdentifier)) {
            return identifier == null ? AttributeResolution.of(AttributeResolution.Status.UNRESOLVED, name) : named(identifier, name);
        }
        Optional<AttributeResolution> camelCase = camelCase(name);
        if (camelCase.isPresent()) {
            return camelCase.get();
        }
        AttributeResolution storage = storageNames.get(name);
        if (storage != null) {
            return new AttributeResolution(AttributeResolution.Status.STORAGE_NAME, name, storage.property(), storage.storageName(),
                    storage.type(), storage.identifier(), storage.converted());
        }
        return AttributeResolution.of(complete ? AttributeResolution.Status.UNKNOWN : AttributeResolution.Status.UNRESOLVED, name);
    }

    /**
     * Indicates whether the path is a modeled grouping, such as an embedded attribute, that has persistent members.
     *
     * @param path the logical path
     * @return {@code true} when at least one persistent attribute is declared below the path
     * @throws NullPointerException when {@code path} is {@code null}
     */
    public boolean hasMembers(String path) {
        String prefix = Objects.requireNonNull(path, "path is required") + ".";
        return properties.keySet().stream().anyMatch(key -> key.startsWith(prefix));
    }

    /**
     * Returns the effective identifier, which stays absent when the entity has none or several, as the mapping rules
     * report those cases.
     *
     * @return the identifier attribute
     */
    public Optional<AttributeResolution> identifier() {
        return Optional.ofNullable(identifier);
    }

    private Optional<AttributeResolution> camelCase(String name) {
        String[] parts = name.split(CAMEL_CASE);
        for (int index = 0; index < parts.length - 1; index++) {
            String prefix = decapitalize(parts[0]) + String.join("", Arrays.copyOfRange(parts, 1, index + 1));
            if (properties.containsKey(prefix)) {
                String[] rest = Arrays.copyOfRange(parts, index + 1, parts.length);
                String joined = prefix + "." + decapitalize(String.join("", rest));
                String nested = prefix + "." + Arrays.stream(rest).map(PersistentAttributes::decapitalize).collect(Collectors.joining("."));
                return Optional.ofNullable(properties.containsKey(joined) ? properties.get(joined) : properties.get(nested))
                        .map(resolution -> named(resolution, name));
            }
        }
        return Optional.empty();
    }

    private static AttributeResolution named(AttributeResolution resolution, String name) {
        return new AttributeResolution(resolution.status(), name, resolution.property(), resolution.storageName(), resolution.type(),
                resolution.identifier(), resolution.converted());
    }

    private static AttributeResolution resolution(PersistentPath path, AttributeDeclaration attribute, String identifierProperty) {
        List<String> storage = new ArrayList<>(path.namespace());
        storage.add(path.storageName());
        return new AttributeResolution(AttributeResolution.Status.PROPERTY, path.logicalPath(), path.logicalPath(),
                String.join(".", storage), attribute.type(), path.logicalPath().equals(identifierProperty), attribute.converted());
    }

    private static Optional<AttributeDeclaration> attributeAt(EntityDeclaration owner, Map<String, EntityDeclaration> embeddables,
                                                              String logicalPath) {
        EntityDeclaration current = owner;
        Optional<AttributeDeclaration> attribute = Optional.empty();
        for (String segment : logicalPath.split("\\.")) {
            if (current == null) {
                return Optional.empty();
            }
            attribute = current.attributes().stream().filter(candidate -> candidate.property().equals(segment)).findFirst();
            current = attribute.filter(AttributeDeclaration::embedded)
                    .map(embedded -> embeddables.get(embedded.embedding().typeName())).orElse(null);
        }
        return attribute;
    }

    private static boolean isComplete(EntityDeclaration declaration, Map<String, EntityDeclaration> embeddables, Set<String> visited) {
        for (AttributeDeclaration attribute : declaration.attributes()) {
            if (!attribute.embedded()) {
                continue;
            }
            String type = attribute.embedding().typeName();
            EntityDeclaration target = embeddables.get(type);
            if (target == null || visited.add(type) && !isComplete(target, embeddables, visited)) {
                return false;
            }
        }
        return true;
    }

    private static String decapitalize(String value) {
        return value.isEmpty() ? value : Character.toLowerCase(value.charAt(0)) + value.substring(1);
    }
}
