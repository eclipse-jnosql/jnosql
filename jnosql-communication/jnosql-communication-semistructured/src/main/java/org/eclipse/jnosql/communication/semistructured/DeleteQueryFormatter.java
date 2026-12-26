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
package org.eclipse.jnosql.communication.semistructured;

import java.util.StringJoiner;

/**
 * Builds the readable form of a {@link DeleteQuery}. Deleting columns is not JCQL, so the columns are shown as a
 * diagnostic and never omitted: without them the query removes whole records.
 */
final class DeleteQueryFormatter {

    private DeleteQueryFormatter() {
    }

    static String format(DeleteQuery query) {
        var text = new StringJoiner(" ");
        text.add("DELETE");
        if (!query.columns().isEmpty()) {
            text.add("[COLUMNS " + String.join(", ", query.columns()) + "]");
        }
        text.add("FROM " + QueryClauseFormatter.entity(query.name()));
        QueryClauseFormatter.where(query.condition()).ifPresent(text::add);
        return text.toString();
    }
}
