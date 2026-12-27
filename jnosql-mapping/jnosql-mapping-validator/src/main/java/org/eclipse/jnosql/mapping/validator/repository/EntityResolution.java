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
 * The outcome of resolving the entity an operation targets.
 *
 * @param status the outcome
 * @param entity the qualified entity name, only for {@link Status#RESOLVED}
 * @param detail what the resolution was based on, or why it failed, for diagnostics
 */
record EntityResolution(Status status, String entity, String detail) {

    enum Status {
        /** The operation targets the entity. */
        RESOLVED,
        /** The operation requires an entity, but none is declared or inferable. */
        MISSING,
        /** The operation requires one entity, but several candidates are equally valid. */
        AMBIGUOUS,
        /** The declared source is established not to be a Jakarta NoSQL entity. */
        INVALID,
        /** The declared sources disagree. */
        CONTRADICTORY,
        /** The metadata is not enough to decide, so no diagnostic is justified yet. */
        UNRESOLVED,
        /** The operation does not depend on an entity. */
        NOT_REQUIRED
    }

    static EntityResolution resolved(String entity, String detail) {
        return new EntityResolution(Status.RESOLVED, entity, detail);
    }

    static EntityResolution of(Status status, String detail) {
        return new EntityResolution(status, "", detail);
    }

    boolean isResolved() {
        return status == Status.RESOLVED;
    }
}
