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

import java.util.Optional;

/**
 * The action a derived query method name starts with. It follows the prefixes the mapping recognizes: {@code find},
 * {@code count}, {@code exists} and {@code delete}.
 * Internal implementation; not part of the supported API.
 */
enum DerivedAction {
    FIND("find"), COUNT("count"), EXISTS("exists"), DELETE("delete");

    private final String prefix;

    DerivedAction(String prefix) {
        this.prefix = prefix;
    }

    static Optional<DerivedAction> of(String methodName) {
        for (DerivedAction action : values()) {
            if (methodName.startsWith(action.prefix)) {
                return Optional.of(action);
            }
        }
        return Optional.empty();
    }
}
