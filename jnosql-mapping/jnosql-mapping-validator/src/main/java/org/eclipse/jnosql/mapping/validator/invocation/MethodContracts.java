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

import java.util.List;

/**
 * The persistence API methods whose invocations are inspected. Supporting another API, such as geolocation or
 * aggregation, means adding its contracts here; the compiler scanner does not change.
 * <p>
 * Every {@code SemiStructuredTemplate} specialization and the time-series fluent API are covered without an entry,
 * because they redeclare these methods. Jakarta NoSQL 1.0 declares no query text method in {@code Template}, so only the
 * semistructured {@code query(String)} is inspected.
 * Internal implementation; not part of the supported API.
 */
public final class MethodContracts {

    private static final String STRING = "java.lang.String";
    private static final String CLASS = "java.lang.Class";
    private static final String TEMPLATE = "jakarta.nosql.Template";
    private static final String SEMI_STRUCTURED_TEMPLATE = "org.eclipse.jnosql.mapping.semistructured.SemiStructuredTemplate";
    private static final String MAPPER_FROM = "jakarta.nosql.QueryMapper.MapperFrom";
    private static final String MAPPER_WHERE = "jakarta.nosql.QueryMapper.MapperWhere";
    private static final String MAPPER_NAME_ORDER = "jakarta.nosql.QueryMapper.MapperNameOrder";
    private static final String VECTOR_SEARCH = "org.eclipse.jnosql.mapping.vector.VectorSearch";

    private static final List<MethodContract> STANDARD = List.of(
            new MethodContract(SEMI_STRUCTURED_TEMPLATE, "query", List.of(STRING), Role.QUERY_TEXT, 0),
            new MethodContract(TEMPLATE, "select", List.of(CLASS), Role.ENTITY_ENTRY, 0),
            new MethodContract("org.eclipse.jnosql.mapping.vector.VectorTemplate", "search", List.of(CLASS),
                    Role.ENTITY_ENTRY, 0),
            new MethodContract(MAPPER_FROM, "where", List.of(STRING), Role.ATTRIBUTE_NAME, 0),
            new MethodContract(MAPPER_FROM, "orderBy", List.of(STRING), Role.ATTRIBUTE_NAME, 0),
            new MethodContract(MAPPER_WHERE, "and", List.of(STRING), Role.ATTRIBUTE_NAME, 0),
            new MethodContract(MAPPER_WHERE, "or", List.of(STRING), Role.ATTRIBUTE_NAME, 0),
            new MethodContract(MAPPER_WHERE, "orderBy", List.of(STRING), Role.ATTRIBUTE_NAME, 0),
            new MethodContract(MAPPER_NAME_ORDER, "orderBy", List.of(STRING), Role.ATTRIBUTE_NAME, 0),
            new MethodContract(VECTOR_SEARCH + ".MapperVector", "where", List.of(STRING), Role.ATTRIBUTE_NAME, 0),
            new MethodContract(VECTOR_SEARCH + ".MapperWhere", "and", List.of(STRING), Role.ATTRIBUTE_NAME, 0),
            new MethodContract(VECTOR_SEARCH + ".MapperWhere", "or", List.of(STRING), Role.ATTRIBUTE_NAME, 0));

    private MethodContracts() {
    }

    /**
     * Returns the contracts of the Jakarta NoSQL template, the fluent query API and the vector search API.
     *
     * @return the contracts
     */
    public static List<MethodContract> standard() {
        return STANDARD;
    }
}
