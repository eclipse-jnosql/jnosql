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

import org.eclipse.jnosql.mapping.validator.invocation.MethodContract.Role;
import org.eclipse.jnosql.mapping.validator.query.QueryStatement;
import org.eclipse.jnosql.mapping.validator.query.QueryStatementParser;

import java.util.Optional;

/**
 * A statically known Jakarta Query text passed to a template, parsed once with the grammar the repositories use, and the
 * entity it names when that entity can be reliably resolved. Template calls have no method signature, return type or
 * parameter binding to validate, so only the text is examined.
 *
 * @param subject   the validation subject of the invocation
 * @param statement the parsed query
 * @param entity    the entity the query names, when it could be reliably resolved
 */
record TemplateQuery(String subject, QueryStatement statement, Optional<EntityContext> entity) {

    static Optional<TemplateQuery> of(QueryInvocation invocation) {
        if (invocation.role() != Role.QUERY_TEXT) {
            return Optional.empty();
        }
        return invocation.argument().value().map(text -> {
            QueryStatement statement = QueryStatementParser.parse(text);
            Optional<EntityContext> entity = statement.valid() && statement.hasEntity()
                    ? invocation.lookup().find(statement.entity()).value() : implied(statement, invocation);
            return new TemplateQuery(invocation.subject(), statement, entity);
        });
    }

    private static Optional<EntityContext> implied(QueryStatement statement, QueryInvocation invocation) {
        return statement.valid() ? invocation.entity().value() : Optional.empty();
    }
}
