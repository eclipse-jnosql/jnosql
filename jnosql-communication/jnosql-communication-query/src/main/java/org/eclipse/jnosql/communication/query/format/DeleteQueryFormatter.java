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
package org.eclipse.jnosql.communication.query.format;

import org.eclipse.jnosql.communication.query.DeleteQuery;

import java.util.StringJoiner;

/**
 * Builds the readable form of a {@link DeleteQuery}. Field-level deletion is not JCQL, so the fields are shown
 * in square brackets as a diagnostic and never omitted.
 */
public final class DeleteQueryFormatter {

    private DeleteQueryFormatter() {
    }

    public static String format(DeleteQuery query) {
        var text = new StringJoiner(" ");
        text.add("DELETE");
        if (!query.fields().isEmpty()) {
            text.add("[FIELDS " + String.join(", ", query.fields()) + "]");
        }
        text.add("FROM " + ClauseFormatter.entity(query.entity()));
        ClauseFormatter.where(query.where()).ifPresent(text::add);
        return text.toString();
    }
}
