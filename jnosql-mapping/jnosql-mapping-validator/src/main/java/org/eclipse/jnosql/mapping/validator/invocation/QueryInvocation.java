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

import org.eclipse.jnosql.mapping.validator.invocation.MethodContract.Role;

import java.util.Objects;

/**
 * What the compiler establishes about one inspected invocation, without any dependency on the compiler. It is the
 * validation context of the invocation rules.
 *
 * @param subject  the validation subject, such as the class and method that make the invocation
 * @param role     what the invoked method provides
 * @param argument the static value of the argument the {@code role} describes: the query text for
 *                 {@link Role#QUERY_TEXT} or the attribute name for {@link Role#ATTRIBUTE_NAME}; unresolved otherwise
 * @param entity   the entity the invocation addresses: the established entity of a fluent chain, or unresolved when the
 *                 invocation is not part of a direct chain that establishes one
 * @param lookup   finds the entity a query text names
 */
public record QueryInvocation(String subject, Role role, StaticValue<String> argument, StaticValue<EntityContext> entity,
                              EntityLookup lookup) {

    /**
     * Creates the invocation.
     *
     * @throws NullPointerException when an argument is {@code null}
     */
    public QueryInvocation {
        Objects.requireNonNull(subject, "subject is required");
        Objects.requireNonNull(role, "role is required");
        Objects.requireNonNull(argument, "argument is required");
        Objects.requireNonNull(entity, "entity is required");
        Objects.requireNonNull(lookup, "lookup is required");
    }
}
