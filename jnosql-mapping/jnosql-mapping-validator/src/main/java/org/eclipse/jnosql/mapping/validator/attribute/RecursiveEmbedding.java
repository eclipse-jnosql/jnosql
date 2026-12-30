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
package org.eclipse.jnosql.mapping.validator.attribute;

import java.util.List;
import java.util.Objects;

/**
 * A chain of flat embedded attributes that leads back to its first type, so flattening it would never end.
 * {@code types.get(i)} declares {@code properties.get(i)}, which embeds the next type, and the last property
 * embeds the first type again.
 * Internal implementation; not part of the supported API.
 *
 * @param types      the fully qualified names of the embeddables of the chain, starting with the smallest name
 * @param properties the properties that lead from each type to the next one
 */
public record RecursiveEmbedding(List<String> types, List<String> properties) {

    /**
     * Creates the chain.
     *
     * @throws NullPointerException when an argument is {@code null}
     */
    public RecursiveEmbedding {
        types = List.copyOf(Objects.requireNonNull(types, "types is required"));
        properties = List.copyOf(Objects.requireNonNull(properties, "properties is required"));
    }
}
