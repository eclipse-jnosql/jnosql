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

/**
 * How a repository method is provided. Only {@link #ABSTRACT} methods are left for the framework to implement.
 * Internal implementation; not part of the supported API.
 */
public enum MethodKind {
    /** An interface method without a body. */
    ABSTRACT,
    /** A {@code default} interface method implemented by the developer. */
    DEFAULT,
    /** A {@code static} interface method. */
    STATIC,
    /** A {@code private} interface helper method. */
    PRIVATE
}
