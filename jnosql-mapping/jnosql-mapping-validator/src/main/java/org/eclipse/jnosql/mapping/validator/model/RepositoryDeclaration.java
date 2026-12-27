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
 * A repository interface, independent of how it was read, whether from the compiler or from loaded classes.
 * Internal implementation; not part of the supported API.
 *
 * @param name        the fully qualified name of the repository
 * @param provider    the provider the repository selects, blank when it accepts any provider
 * @param interfaces  the directly extended interfaces with their type arguments, such as {@code CrudRepository<Person, String>}
 * @param annotations the annotations on the repository
 * @param methods     the declared and inherited methods
 */
public record RepositoryDeclaration(String name, String provider, List<TypeSignature> interfaces,
                                    List<AnnotationDeclaration> annotations, List<RepositoryMethod> methods) {

    /**
     * Creates the declaration.
     *
     * @throws NullPointerException     when an argument is {@code null}
     * @throws IllegalArgumentException when {@code name} is blank
     */
    public RepositoryDeclaration {
        Objects.requireNonNull(name, "name is required");
        if (name.isBlank()) {
            throw new IllegalArgumentException("name must not be blank");
        }
        Objects.requireNonNull(provider, "provider is required");
        interfaces = List.copyOf(Objects.requireNonNull(interfaces, "interfaces is required"));
        annotations = List.copyOf(Objects.requireNonNull(annotations, "annotations is required"));
        methods = List.copyOf(Objects.requireNonNull(methods, "methods is required"));
    }

    /**
     * Returns the unqualified name, for diagnostics.
     *
     * @return the simple name
     */
    public String simpleName() {
        return name.substring(name.lastIndexOf('.') + 1);
    }

    /**
     * Indicates whether the repository selects a provider.
     *
     * @return {@code true} when the provider is not blank
     */
    public boolean hasProvider() {
        return !provider.isBlank();
    }

    /**
     * Finds an annotation on the repository.
     *
     * @param annotationName the fully qualified annotation name
     * @return the annotation, or empty
     */
    public Optional<AnnotationDeclaration> annotation(String annotationName) {
        return AnnotationDeclaration.find(annotations, annotationName);
    }
}
