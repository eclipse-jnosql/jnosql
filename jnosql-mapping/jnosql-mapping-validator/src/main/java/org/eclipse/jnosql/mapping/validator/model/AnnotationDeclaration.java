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

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;

/**
 * An annotation on a declaration, reduced to its qualified name and the values written explicitly, each rendered as
 * text. Internal implementation; not part of the supported API.
 *
 * @param name          the fully qualified annotation name
 * @param values        the explicitly written element values by element name, in a deterministic order
 * @param providerQuery whether the annotation is itself marked as a provider-specific query annotation
 */
public record AnnotationDeclaration(String name, Map<String, String> values, boolean providerQuery) {

    /**
     * Creates the annotation.
     *
     * @throws NullPointerException when an argument is {@code null}
     */
    public AnnotationDeclaration {
        Objects.requireNonNull(name, "name is required");
        values = Collections.unmodifiableMap(new TreeMap<>(Objects.requireNonNull(values, "values is required")));
    }

    /**
     * Creates an annotation that is not a provider-specific query annotation.
     *
     * @param name   the fully qualified annotation name
     * @param values the explicitly written element values by element name
     * @throws NullPointerException when an argument is {@code null}
     */
    public AnnotationDeclaration(String name, Map<String, String> values) {
        this(name, values, false);
    }

    /**
     * Creates an annotation without explicit values.
     *
     * @param name the fully qualified annotation name
     * @return the annotation
     */
    public static AnnotationDeclaration of(String name) {
        return new AnnotationDeclaration(name, Map.of());
    }

    /**
     * Returns the explicit value of an element.
     *
     * @param element the element name, such as {@code value}
     * @return the value, or empty when the element was not written
     */
    public Optional<String> value(String element) {
        return Optional.ofNullable(values.get(element));
    }

    /**
     * Finds an annotation by name in a list.
     *
     * @param annotations the annotations of a declaration
     * @param name        the fully qualified annotation name
     * @return the first annotation with that name, or empty
     */
    public static Optional<AnnotationDeclaration> find(List<AnnotationDeclaration> annotations, String name) {
        return annotations.stream().filter(annotation -> annotation.name.equals(name)).findFirst();
    }
}
