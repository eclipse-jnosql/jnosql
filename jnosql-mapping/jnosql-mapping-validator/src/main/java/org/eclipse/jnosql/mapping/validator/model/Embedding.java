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

import java.util.Objects;

/**
 * The embedded mapping of an attribute whose type is an embeddable, with the strategy the embeddable declares.
 * Whether an attribute is embedded is decided from the declared type, after converters have taken precedence.
 * Internal implementation; not part of the supported API.
 *
 * @param typeName the fully qualified name of the embeddable type
 * @param grouping {@code true} for the grouping strategy, {@code false} for the flat strategy, which is the default
 */
public record Embedding(String typeName, boolean grouping) {

    /**
     * Creates the embedding.
     *
     * @throws NullPointerException when {@code typeName} is {@code null}
     */
    public Embedding {
        Objects.requireNonNull(typeName, "typeName is required");
    }
}
