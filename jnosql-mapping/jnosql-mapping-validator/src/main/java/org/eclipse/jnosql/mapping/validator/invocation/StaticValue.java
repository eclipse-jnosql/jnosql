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
package org.eclipse.jnosql.mapping.validator.invocation;

import java.util.Objects;
import java.util.Optional;

/**
 * A value that is either known while the application is compiled or explicitly unresolved. A rule validates only
 * what is {@link Resolved}; an {@link Unresolved} value, such as a parameter or the result of a method call, is never
 * a violation. Internal implementation; not part of the supported API.
 *
 * @param <T> the type of the value
 */
public sealed interface StaticValue<T> {

    /**
     * Returns a known value.
     *
     * @param value the value
     * @param <T>   the type of the value
     * @return the resolved value
     * @throws NullPointerException when {@code value} is {@code null}
     */
    static <T> StaticValue<T> of(T value) {
        return new Resolved<>(value);
    }

    /**
     * Returns the value of an argument that cannot be determined at compile time.
     *
     * @param <T> the type of the value
     * @return the unresolved value
     */
    @SuppressWarnings("unchecked")
    static <T> StaticValue<T> unresolved() {
        return (StaticValue<T>) Unresolved.INSTANCE;
    }

    /**
     * Returns the value when it is known.
     *
     * @return the value, or empty when it is unresolved
     */
    Optional<T> value();

    /**
     * A value known at compile time.
     *
     * @param known the value
     * @param <T>   the type of the value
     */
    record Resolved<T>(T known) implements StaticValue<T> {

        /**
         * Creates the value.
         *
         * @throws NullPointerException when {@code known} is {@code null}
         */
        public Resolved {
            Objects.requireNonNull(known, "known is required");
        }

        @Override
        public Optional<T> value() {
            return Optional.of(known);
        }
    }

    /**
     * A value that cannot be determined at compile time.
     */
    enum Unresolved implements StaticValue<Object> {
        INSTANCE;

        @Override
        public Optional<Object> value() {
            return Optional.empty();
        }
    }
}
