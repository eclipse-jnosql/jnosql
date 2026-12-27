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
 * A generic interface in the hierarchy of a repository, which lets the type arguments of built-in repository interfaces
 * be resolved through indirect inheritance. A type variable is written as an unresolved {@link TypeSignature} named after
 * the type parameter. Internal implementation; not part of the supported API.
 *
 * @param name           the fully qualified interface name
 * @param typeParameters the names of the type parameters, in order
 * @param interfaces     the directly extended interfaces, which may use the type parameters
 */
public record InterfaceDeclaration(String name, List<String> typeParameters, List<TypeSignature> interfaces) {

    /**
     * Creates the interface declaration.
     *
     * @throws NullPointerException when an argument is {@code null}
     */
    public InterfaceDeclaration {
        Objects.requireNonNull(name, "name is required");
        typeParameters = List.copyOf(Objects.requireNonNull(typeParameters, "typeParameters is required"));
        interfaces = List.copyOf(Objects.requireNonNull(interfaces, "interfaces is required"));
    }
}
