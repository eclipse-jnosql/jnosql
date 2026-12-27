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
package org.eclipse.jnosql.mapping.validator.query;

import java.util.Objects;

/**
 * An operand of a query comparison as the query text states it: another persistent attribute, a parameter placeholder,
 * or anything whose type the query does not establish, such as a literal or an expression. Internal implementation; not
 * part of the supported API.
 */
public sealed interface QueryTerm {

    /**
     * Another persistent attribute.
     *
     * @param path the attribute path as written
     */
    record AttributeTerm(String path) implements QueryTerm {

        /**
         * Creates the term.
         *
         * @throws NullPointerException when {@code path} is {@code null}
         */
        public AttributeTerm {
            Objects.requireNonNull(path, "path is required");
        }
    }

    /**
     * A parameter placeholder.
     *
     * @param placeholder the placeholder
     */
    record ParameterTerm(QueryPlaceholder placeholder) implements QueryTerm {

        /**
         * Creates the term.
         *
         * @throws NullPointerException when {@code placeholder} is {@code null}
         */
        public ParameterTerm {
            Objects.requireNonNull(placeholder, "placeholder is required");
        }
    }

    /**
     * A literal or expression whose type is not judged.
     */
    record OpaqueTerm() implements QueryTerm {
    }
}
