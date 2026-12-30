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
 * The context of the rules that validate the effective paths of one owner: the owner and every embeddable
 * declaration known to the compilation. Embeddables that are not known, such as unresolved ones, are deferred.
 * Internal implementation; not part of the supported API.
 *
 * @param owner the entity or embeddable whose paths are validated
 * @param known the known declarations, from which the embeddables are looked up
 */
public record EmbeddingContext(EntityDeclaration owner, List<EntityDeclaration> known) {

    /**
     * Creates the context.
     *
     * @throws NullPointerException when an argument is {@code null}
     */
    public EmbeddingContext {
        Objects.requireNonNull(owner, "owner is required");
        known = List.copyOf(Objects.requireNonNull(known, "known is required"));
    }
}
