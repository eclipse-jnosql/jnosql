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

import org.eclipse.jnosql.communication.query.data.DeleteProvider;
import org.eclipse.jnosql.communication.query.data.QueryType;
import org.eclipse.jnosql.communication.query.data.SelectProvider;
import org.eclipse.jnosql.communication.query.data.UpdateProvider;

import java.util.Objects;

/**
 * Reads a Jakarta Query text with the parsers of the communication layer, which cache what they parse, and reduces the
 * outcome to a {@link QueryStatement}. It adds no grammar of its own: what the parsers reject is a syntax error. The kind
 * of statement is chosen as the runtime chooses it. Internal implementation; not part of the supported API.
 */
public final class QueryStatementParser {

    // The select parser requires an entity; a name no query can write stands for a missing FROM.
    static final String ABSENT_ENTITY = "?";

    private QueryStatementParser() {
    }

    /**
     * Parses a query text. The entity is the one the text names, so a selection that omits {@code FROM} has none.
     *
     * @param text the query text
     * @return the statement, which is invalid when the parsers reject the text
     * @throws NullPointerException when {@code text} is {@code null}
     */
    public static QueryStatement parse(String text) {
        Objects.requireNonNull(text, "text is required");
        QueryType type = QueryType.parse(text);
        QueryStatement.Kind kind = QueryStatement.Kind.valueOf(type.name());
        try {
            QueryStatementReader reader = new QueryStatementReader();
            return switch (type) {
                case SELECT -> reader.select(SelectProvider.INSTANCE.apply(text, ABSENT_ENTITY));
                case UPDATE -> reader.update(UpdateProvider.INSTANCE.apply(text));
                case DELETE -> reader.delete(DeleteProvider.INSTANCE.apply(text));
            };
        } catch (RuntimeException exception) {
            return QueryStatement.invalid(kind, String.valueOf(exception.getMessage()));
        }
    }
}
