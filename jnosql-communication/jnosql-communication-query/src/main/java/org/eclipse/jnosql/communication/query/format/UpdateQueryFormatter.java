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

import org.eclipse.jnosql.communication.query.UpdateItem;
import org.eclipse.jnosql.communication.query.UpdateQuery;

import java.util.StringJoiner;
import java.util.stream.Collectors;

/**
 * Builds the readable form of an {@link UpdateQuery}. Assignment values are formatted structurally, so nothing is
 * evaluated and no bound value is exposed.
 */
public final class UpdateQueryFormatter {

    private UpdateQueryFormatter() {
    }

    public static String format(UpdateQuery query) {
        var text = new StringJoiner(" ");
        text.add("UPDATE " + ClauseFormatter.entity(query.entity()));
        text.add(query.set().stream().map(UpdateQueryFormatter::assignment)
                .collect(Collectors.joining(", ", "SET ", "")));
        ClauseFormatter.where(query.where()).ifPresent(text::add);
        return text.toString();
    }

    private static String assignment(UpdateItem item) {
        return item.name() + " = " + QueryValueFormatter.format(item.value());
    }
}
