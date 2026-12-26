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

import org.eclipse.jnosql.communication.query.Where;

import java.util.Optional;

/**
 * Formats the clauses shared by the readable forms of SELECT, DELETE and UPDATE queries.
 */
public final class ClauseFormatter {

    private static final String UNKNOWN_ENTITY = "<entity>";
    private static final String UNKNOWN_CONDITION = "<condition>";

    private ClauseFormatter() {
    }

    /**
     * @param entity the entity name, which may be missing
     * @return the entity name, or a placeholder when it is missing
     */
    static String entity(String entity) {
        return entity == null || entity.isBlank() ? UNKNOWN_ENTITY : entity;
    }

    /**
     * @param where the filter
     * @return {@code WHERE} followed by the readable condition
     */
    public static String where(Where where) {
        var condition = where.condition();
        return "WHERE " + (condition == null ? UNKNOWN_CONDITION : QueryConditionFormatter.format(condition));
    }

    static Optional<String> where(Optional<Where> where) {
        return where.map(ClauseFormatter::where);
    }
}
