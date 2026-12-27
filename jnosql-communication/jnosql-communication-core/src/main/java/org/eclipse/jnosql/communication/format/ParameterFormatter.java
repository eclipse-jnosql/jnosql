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

import java.util.Objects;

/**
 * Formats named and positional parameters by their name only, never by a bound value.
 * Internal implementation; not part of the supported API.
 */
public final class ParameterFormatter {

    private ParameterFormatter() {
    }

    /**
     * Formats a named parameter.
     *
     * @param name the parameter name without prefix
     * @return the named parameter, for example {@code :name}
     */
    public static String named(String name) {
        return ":" + Objects.requireNonNull(name, "name is required");
    }

    /**
     * Formats a positional parameter.
     *
     * @param position the one-based parameter position
     * @return the positional parameter, for example {@code ?1}
     */
    public static String positional(int position) {
        return "?" + position;
    }

    /**
     * Formats a parameter identified by its raw name, which may already carry the {@code :} or {@code ?} prefix.
     *
     * @param name the raw parameter name
     * @return the readable parameter
     */
    public static String of(String name) {
        Objects.requireNonNull(name, "name is required");
        if (name.startsWith("?") || name.startsWith(":")) {
            return name;
        }
        return named(name);
    }
}
