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
 * A piece of the human-readable representation of an expression together with its binding strength.
 * Internal implementation; not part of the supported API.
 *
 * @param text       the readable text
 * @param precedence how tightly the text binds; {@link #ATOM} never needs parentheses
 */
public record Fragment(String text, int precedence) {

    /**
     * The precedence of an operand that is self-delimiting, such as a literal, a reference or a function call.
     */
    public static final int ATOM = Integer.MAX_VALUE;

    /**
     * Creates the fragment.
     *
     * @param text    the readable text
     * @param precedence how tightly the text binds
     */
    public Fragment {
        Objects.requireNonNull(text, "text is required");
    }

    /**
     * Creates a self-delimiting fragment.
     *
     * @param text the readable text
     * @return the fragment
     */
    public static Fragment atom(String text) {
        return new Fragment(text, ATOM);
    }
}
