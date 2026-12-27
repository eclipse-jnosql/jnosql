/*
 *  Copyright (c) 2026 Contributors to the Eclipse Foundation
 *   All rights reserved. This program and the accompanying materials
 *  are made available under the terms of the Eclipse Public License 2.0
 * and Apache License v2.0 which accompanies this distribution.
 * The Eclipse Public License is available at https://www.eclipse.org/legal/epl-2.0
 * and the Apache License v2.0 is available at https://www.apache.org/licenses/LICENSE-2.0.
 * You may elect to redistribute this code under either of these licenses.
 *
 */
package org.eclipse.jnosql.communication.format;

/**
 * A lazy or otherwise non-trivial value that can describe itself for diagnostics from its structure only.
 * An implementation must never evaluate the value, read the clock, resolve a parameter or expose a bound value.
 * Internal implementation; not part of the supported API.
 */
public interface ReadableValue {

    /**
     * Describes the value in a readable form.
     *
     * @return the human-readable description of the value, for example {@code UPPER(:name)} or {@code LOCAL DATE}
     */
    String readable();

    /**
     * Describes the value together with its binding strength.
     *
     * @return the description together with its binding strength, so that composing it into a larger scalar
     * expression keeps the required parentheses; an atom unless the value is itself an operation
     */
    default Fragment fragment() {
        return Fragment.atom(readable());
    }
}
