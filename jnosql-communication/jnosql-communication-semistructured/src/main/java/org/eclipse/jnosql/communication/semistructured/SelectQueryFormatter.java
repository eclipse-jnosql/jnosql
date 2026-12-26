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

import jakarta.data.Sort;

import java.util.List;
import java.util.Optional;
import java.util.StringJoiner;
import java.util.stream.Collectors;

/**
 * Builds the readable form of a {@link SelectQuery} from the information the query object holds. Pagination and
 * case-insensitive sorting go beyond JCQL, so they are shown as diagnostics rather than standard grammar.
 */
final class SelectQueryFormatter {

    private static final String COUNT = "COUNT(THIS)";

    private SelectQueryFormatter() {
    }

    static String format(SelectQuery query) {
        var text = new StringJoiner(" ");
        projection(query).ifPresent(text::add);
        text.add("FROM " + QueryClauseFormatter.entity(query.name()));
        QueryClauseFormatter.where(query.condition()).ifPresent(text::add);
        orderBy(query.sorts()).ifPresent(text::add);
        pagination(query).ifPresent(text::add);
        return text.toString();
    }

    private static Optional<String> projection(SelectQuery query) {
        var columns = String.join(", ", query.columns());
        if (query.isCount()) {
            return Optional.of("SELECT " + COUNT + (columns.isEmpty() ? "" : " [columns: " + columns + "]"));
        }
        return columns.isEmpty() ? Optional.empty() : Optional.of("SELECT " + columns);
    }

    private static Optional<String> orderBy(List<Sort<?>> sorts) {
        if (sorts.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(sorts.stream().map(SelectQueryFormatter::sort)
                .collect(Collectors.joining(", ", "ORDER BY ", "")));
    }

    private static String sort(Sort<?> sort) {
        return sort.property() + (sort.isAscending() ? " ASC" : " DESC") + (sort.ignoreCase() ? " [IGNORE CASE]" : "");
    }

    private static Optional<String> pagination(SelectQuery query) {
        var text = new StringJoiner(" ");
        if (query.limit() > 0) {
            text.add("LIMIT " + query.limit());
        }
        if (query.skip() > 0) {
            text.add("OFFSET " + query.skip());
        }
        return text.length() == 0 ? Optional.empty() : Optional.of(text.toString());
    }
}
