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
import java.util.stream.Collectors;

/**
 * A method of a repository interface, declared or inherited. Internal implementation; not part of the supported API.
 *
 * @param name          the method name
 * @param returnType    the declared return type
 * @param parameters    the parameters, in order
 * @param annotations   the annotations on the method
 * @param kind          whether the framework or the developer provides the method body
 * @param declaringType the fully qualified name of the interface that declares the method
 */
public record RepositoryMethod(String name, TypeSignature returnType, List<RepositoryParameter> parameters,
                               List<AnnotationDeclaration> annotations, MethodKind kind, String declaringType) {

    /**
     * Creates the method.
     *
     * @throws NullPointerException     when an argument is {@code null}
     * @throws IllegalArgumentException when {@code name} is blank
     */
    public RepositoryMethod {
        Objects.requireNonNull(name, "name is required");
        if (name.isBlank()) {
            throw new IllegalArgumentException("name must not be blank");
        }
        Objects.requireNonNull(returnType, "returnType is required");
        parameters = List.copyOf(Objects.requireNonNull(parameters, "parameters is required"));
        annotations = List.copyOf(Objects.requireNonNull(annotations, "annotations is required"));
        Objects.requireNonNull(kind, "kind is required");
        Objects.requireNonNull(declaringType, "declaringType is required");
    }

    /**
     * Finds an annotation on the method.
     *
     * @param annotationName the fully qualified annotation name
     * @return the annotation, or empty
     */
    public Optional<AnnotationDeclaration> annotation(String annotationName) {
        return AnnotationDeclaration.find(annotations, annotationName);
    }

    /**
     * Returns the method as it is written, for diagnostics, such as {@code findByName(String)}.
     *
     * @return the name and the parameter types
     */
    public String signature() {
        return parameters.stream().map(parameter -> parameter.type().displayName())
                .collect(Collectors.joining(", ", name + "(", ")"));
    }

    /**
     * Returns the key that tells overloads apart: the name and the qualified erased parameter types, so that
     * {@code lookup(java.util.Date)} and {@code lookup(java.sql.Date)} differ.
     *
     * @return the name and the qualified parameter types
     */
    public String contractKey() {
        return parameters.stream().map(parameter -> parameter.type().type().name() + "[]".repeat(parameter.type().arrayDimensions()))
                .collect(Collectors.joining(",", name + "(", ")"));
    }
}
