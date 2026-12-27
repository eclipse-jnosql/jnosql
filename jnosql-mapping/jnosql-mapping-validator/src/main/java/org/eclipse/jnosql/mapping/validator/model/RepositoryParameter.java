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
 * A parameter of a repository method. Internal implementation; not part of the supported API.
 *
 * @param name        the parameter name in the source
 * @param type        the declared type
 * @param annotations the annotations on the parameter
 */
public record RepositoryParameter(String name, TypeSignature type, List<AnnotationDeclaration> annotations) {

    /**
     * Creates the parameter.
     *
     * @throws NullPointerException when an argument is {@code null}
     */
    public RepositoryParameter {
        Objects.requireNonNull(name, "name is required");
        Objects.requireNonNull(type, "type is required");
        annotations = List.copyOf(Objects.requireNonNull(annotations, "annotations is required"));
    }

    /**
     * Finds an annotation on the parameter.
     *
     * @param annotationName the fully qualified annotation name
     * @return the annotation, or empty
     */
    public Optional<AnnotationDeclaration> annotation(String annotationName) {
        return AnnotationDeclaration.find(annotations, annotationName);
    }
}
