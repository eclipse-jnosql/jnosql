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
import java.util.stream.Collectors;

/**
 * Builds the readable form of an {@link UpdateQuery}. Assignment values go through {@link ConstantFormatter}, so
 * functions are shown structurally and neither lazy values nor bound parameters are read.
 */
final class UpdateQueryFormatter {

    private UpdateQueryFormatter() {
    }

    static String format(UpdateQuery query) {
        var text = new StringJoiner(" ");
        text.add("UPDATE " + QueryClauseFormatter.entity(query.name()));
        text.add(query.set().stream().map(UpdateQueryFormatter::assignment)
                .collect(Collectors.joining(", ", "SET ", "")));
        QueryClauseFormatter.where(query.condition()).ifPresent(text::add);
        return text.toString();
    }

    private static String assignment(Element element) {
        return element.name() + " = " + ConstantFormatter.format(element.value());
    }
}
