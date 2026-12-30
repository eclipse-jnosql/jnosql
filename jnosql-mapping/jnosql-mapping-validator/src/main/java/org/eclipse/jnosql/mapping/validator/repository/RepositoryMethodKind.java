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
package org.eclipse.jnosql.mapping.validator.repository;

/**
 * The contract that executes a repository method. Only {@link #UNKNOWN} identifies a method no contract covers.
 */
enum RepositoryMethodKind {
    /** An operation inherited from the Jakarta Data or Eclipse JNoSQL repository interfaces. */
    BUILT_IN,
    /** A method of {@code java.lang.Object}. */
    OBJECT_METHOD,
    /** A default, static or private method the developer implements. */
    IMPLEMENTED,
    /** An operation declared by {@code @Insert}, {@code @Save}, {@code @Update} or {@code @Delete}. */
    LIFECYCLE,
    /** An operation declared by {@code @Find}. */
    PARAMETER_BASED,
    /** An operation declared by {@code @Query}. */
    EXPLICIT_QUERY,
    /** An operation declared by a provider-specific query annotation. */
    PROVIDER_OPERATION,
    /** A method that returns a {@code CursoredPage}. */
    CURSOR_PAGINATION,
    /** A derived query, resolved from the method name. */
    QUERY_BY_METHOD_NAME,
    /** A method inherited from an interface that may be implemented by a custom repository. */
    CUSTOM_REPOSITORY,
    /** A method without any operation contract. */
    UNKNOWN
}
