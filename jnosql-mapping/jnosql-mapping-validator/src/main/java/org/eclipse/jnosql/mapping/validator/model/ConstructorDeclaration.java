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

/**
 * A declared constructor. Internal implementation; not part of the supported API.
 *
 * @param signature  the readable signature used in diagnostics, such as {@code Product(String, String)}
 * @param parameters all the parameters in declaration order
 */
public record ConstructorDeclaration(String signature, List<ParameterDeclaration> parameters) {

    /**
     * Creates the declaration.
     *
     * @throws NullPointerException when an argument is {@code null}
     */
    public ConstructorDeclaration {
        Objects.requireNonNull(signature, "signature is required");
        parameters = List.copyOf(Objects.requireNonNull(parameters, "parameters is required"));
    }

    /**
     * Indicates whether the constructor has no parameters.
     *
     * @return {@code true} for a no-argument constructor
     */
    public boolean isNoArg() {
        return parameters.isEmpty();
    }

    /**
     * Indicates whether any parameter is annotated as an identifier or a column, which makes it an explicit
     * persistence constructor.
     *
     * @return {@code true} when at least one parameter is mapped
     */
    public boolean isAnnotated() {
        return parameters.stream().anyMatch(ParameterDeclaration::mapped);
    }

    /**
     * Indicates whether the constructor is eligible for persistence: no-argument or explicitly annotated.
     *
     * @return {@code true} when eligible
     */
    public boolean isEligible() {
        return isNoArg() || isAnnotated();
    }

    /**
     * Returns the annotated parameters.
     *
     * @return the mapped parameters in declaration order
     */
    public List<ParameterDeclaration> mappedParameters() {
        return parameters.stream().filter(ParameterDeclaration::mapped).toList();
    }
}
