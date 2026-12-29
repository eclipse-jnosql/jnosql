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
package org.eclipse.jnosql.mapping.validator.invocation;

import java.util.List;
import java.util.Objects;
import java.util.OptionalInt;
import java.util.stream.IntStream;

/**
 * A method of a persistence API whose invocations are inspected. A contract names a declaration; an invocation matches
 * it when the compiler resolves the invoked method to that declaration or to a method that overrides it, so that every
 * specialization of an API is recognised without being listed. Internal implementation; not part of the supported API.
 *
 * @param declaringType  the qualified name of the type that declares the method
 * @param name           the method name
 * @param parameterTypes the qualified names of the erased parameter types
 * @param role           what the invocation provides
 * @param argument       the index of the argument that carries what the {@code role} describes
 */
public record MethodContract(String declaringType, String name, List<String> parameterTypes, Role role, int argument) {

    private static final String CLASS = "java.lang.Class";

    /**
     * What an invocation of a contract provides.
     */
    public enum Role {
        /** An argument that is a Jakarta Query statement. */
        QUERY_TEXT,
        /** An argument that is the entity class a fluent chain addresses. */
        ENTITY_ENTRY,
        /** An argument that is a persistent attribute name of the entity the fluent chain addresses. */
        ATTRIBUTE_NAME
    }

    /**
     * Creates the contract.
     *
     * @throws NullPointerException     when an argument is {@code null}
     * @throws IllegalArgumentException when {@code argument} is not an index of {@code parameterTypes}
     */
    public MethodContract {
        Objects.requireNonNull(declaringType, "declaringType is required");
        Objects.requireNonNull(name, "name is required");
        parameterTypes = List.copyOf(Objects.requireNonNull(parameterTypes, "parameterTypes is required"));
        Objects.requireNonNull(role, "role is required");
        if (argument < 0 || argument >= parameterTypes.size()) {
            throw new IllegalArgumentException("argument must be an index of the parameters of " + name);
        }
    }

    /**
     * Returns the index of the parameter that is a {@code Class}, which names the entity of a query that omits it.
     *
     * @return the index, or empty when the method has no such parameter
     */
    public OptionalInt classArgument() {
        return IntStream.range(0, parameterTypes.size()).filter(index -> CLASS.equals(parameterTypes.get(index))).findFirst();
    }
}
