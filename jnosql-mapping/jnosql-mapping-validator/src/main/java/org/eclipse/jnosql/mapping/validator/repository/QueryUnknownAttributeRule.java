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
package org.eclipse.jnosql.mapping.validator.repository;

import org.eclipse.jnosql.mapping.validator.query.QueryStatementChecks;

import java.util.List;

/**
 * {@code QRY-003}: an annotated query that refers to an attribute the entity definitely lacks, in a selection, a
 * condition, an ordering or an assignment. The resolution is the shared one, so an unresolved entity or embeddable is
 * never reported.
 */
final class QueryUnknownAttributeRule extends AnnotatedQueryRule {

    static final String ID = "QRY-003";

    QueryUnknownAttributeRule() {
        super(ID);
    }

    @Override
    List<AutomaticQueryRule.Finding> inspect(AnnotatedQuery query) {
        return QueryStatementChecks.unknownAttributes(query.statement(), query.attributes()).stream()
                .map(name -> new AutomaticQueryRule.Finding("refers to '" + name + "', which is not a persistent attribute of "
                        + simpleName(query.entity().entity()), "Use the Java name of an existing attribute, such as one declared by the entity or its embeddables."))
                .toList();
    }

    private static String simpleName(String qualified) {
        return qualified.substring(qualified.lastIndexOf('.') + 1);
    }
}
