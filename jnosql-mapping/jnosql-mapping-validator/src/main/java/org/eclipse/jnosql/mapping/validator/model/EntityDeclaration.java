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
package org.eclipse.jnosql.mapping.validator.model;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * The declaration facts of a persistence type that the entity and identifier rules validate: its mapping roles,
 * its Java kind, its effective mapped attributes and its declared constructors.
 * It is plain immutable data, so the rules do not depend on how it was read, whether by the annotation
 * processor at build time or by another producer.
 * Internal implementation; not part of the supported API.
 *
 * @param qualifiedName     the fully qualified type name, the stable subject of the violations
 * @param simpleName        the readable type name used in diagnostics
 * @param kind              the Java kind in words, such as {@code a class}
 * @param entity            whether the type declares the Jakarta NoSQL entity role
 * @param mappedSuperclass  whether the type declares the mapped superclass role
 * @param embeddable        whether the type declares the embeddable role
 * @param abstractType      whether the type cannot be instantiated, such as an abstract hierarchy root
 * @param unsupportedKind   whether the Java kind can never be an entity: interfaces, annotation types and enums
 * @param innerClass        whether the type is a non-static member class, which needs an enclosing instance
 * @param record            whether the type is a record
 * @param attributes        the effective mapped instance fields, including inherited ones
 * @param staticMembers     the static fields that carry persistence annotations
 * @param constructors      the declared constructors, including implicit ones
 * @param names             the name the runtime registers the entity under
 */
public record EntityDeclaration(String qualifiedName, String simpleName, String kind, boolean entity,
                                boolean mappedSuperclass, boolean embeddable, boolean abstractType,
                                boolean unsupportedKind, boolean innerClass, boolean record,
                                List<AttributeDeclaration> attributes, List<StaticMember> staticMembers,
                                List<ConstructorDeclaration> constructors, EntityNames names) {

    /**
     * Creates the declaration.
     *
     * @throws NullPointerException when a name, the kind or a list is {@code null}
     */
    public EntityDeclaration {
        Objects.requireNonNull(qualifiedName, "qualifiedName is required");
        Objects.requireNonNull(simpleName, "simpleName is required");
        Objects.requireNonNull(kind, "kind is required");
        attributes = List.copyOf(Objects.requireNonNull(attributes, "attributes is required"));
        staticMembers = List.copyOf(Objects.requireNonNull(staticMembers, "staticMembers is required"));
        constructors = List.copyOf(Objects.requireNonNull(constructors, "constructors is required"));
        Objects.requireNonNull(names, "names is required");
    }

    /**
     * Creates the declaration of a type whose entity names are the default ones.
     *
     * @throws NullPointerException when a name, the kind or a list is {@code null}
     */
    public EntityDeclaration(String qualifiedName, String simpleName, String kind, boolean entity,
                             boolean mappedSuperclass, boolean embeddable, boolean abstractType,
                             boolean unsupportedKind, boolean innerClass, boolean record,
                             List<AttributeDeclaration> attributes, List<StaticMember> staticMembers,
                             List<ConstructorDeclaration> constructors) {
        this(qualifiedName, simpleName, kind, entity, mappedSuperclass, embeddable, abstractType, unsupportedKind,
                innerClass, record, attributes, staticMembers, constructors,
                EntityNames.byDefault(Objects.requireNonNull(simpleName, "simpleName is required")));
    }

    /**
     * Indicates whether the type is validated as an entity. Embeddables, mapped superclasses and unrelated types
     * are not.
     *
     * @return {@code true} when the type declares the entity role
     */
    public boolean isEntity() {
        return entity;
    }

    /**
     * Indicates whether the type owns persistent attributes that the attribute and converter rules validate: the
     * entities and the embeddables. Mapped superclasses are validated through the types that inherit them.
     *
     * @return {@code true} when the type is an entity or an embeddable
     */
    public boolean hasAttributeMapping() {
        return entity || embeddable;
    }

    /**
     * Indicates whether the type declares the entity and the mapped superclass roles at once.
     *
     * @return {@code true} when both roles are declared
     */
    public boolean hasConflictingRoles() {
        return entity && mappedSuperclass;
    }

    /**
     * Indicates whether the type is an entity or embeddable that must be instantiated by the mapping, so abstract
     * types, unsupported kinds and role conflicts are excluded. It does not require an identifier.
     *
     * @return {@code true} when a persistence constructor is required
     */
    public boolean requiresPersistenceConstructor() {
        return (entity || embeddable) && !abstractType && !unsupportedKind && !hasConflictingRoles();
    }

    /**
     * Returns the constructors that qualify as explicit persistence constructors.
     *
     * @return the constructors with at least one annotated parameter
     */
    public List<ConstructorDeclaration> annotatedConstructors() {
        return constructors.stream().filter(ConstructorDeclaration::isAnnotated).toList();
    }

    /**
     * Indicates whether a no-argument constructor exists, which takes precedence over annotated constructors.
     *
     * @return {@code true} when a no-argument constructor is declared
     */
    public boolean hasNoArgConstructor() {
        return constructors.stream().anyMatch(ConstructorDeclaration::isNoArg);
    }

    /**
     * Returns the annotated constructor that is not shadowed by a no-argument constructor.
     *
     * @return the single annotated constructor when it is the one the mapping selects, otherwise empty
     */
    public Optional<ConstructorDeclaration> selectedAnnotatedConstructor() {
        List<ConstructorDeclaration> annotated = annotatedConstructors();
        return annotated.size() == 1 && !hasNoArgConstructor() ? Optional.of(annotated.get(0)) : Optional.empty();
    }

    /**
     * Returns the mapped parameters of the single annotated constructor, whether or not a no-argument
     * constructor takes precedence, so identifier rules see the declared identifier parameter.
     *
     * @return the mapped parameters, empty when there is not exactly one annotated constructor
     */
    public List<ParameterDeclaration> constructorParameters() {
        List<ConstructorDeclaration> annotated = annotatedConstructors();
        return annotated.size() == 1 ? annotated.get(0).mappedParameters() : List.of();
    }
}
