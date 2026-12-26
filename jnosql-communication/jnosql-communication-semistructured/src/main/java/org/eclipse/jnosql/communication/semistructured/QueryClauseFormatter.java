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

import java.util.Optional;

/**
 * Formats the clauses shared by the readable forms of the SELECT, DELETE and UPDATE execution queries. The names
 * are those stored in the query object, which may differ from the ones in the original query.
 */
final class QueryClauseFormatter {

    private static final String UNKNOWN_ENTITY = "<entity>";

    private QueryClauseFormatter() {
    }

    static String entity(String name) {
        return name == null || name.isBlank() ? UNKNOWN_ENTITY : name;
    }

    static Optional<String> where(Optional<CriteriaCondition> condition) {
        return condition.map(value -> "WHERE " + CriteriaConditionFormatter.format(value));
    }
}
