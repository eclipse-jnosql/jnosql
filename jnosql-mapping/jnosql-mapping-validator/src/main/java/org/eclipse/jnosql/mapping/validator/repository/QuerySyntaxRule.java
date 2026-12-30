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

import java.util.List;

/**
 * {@code QRY-001}: an annotated query whose text the Jakarta Query parser rejects. It is the only rule that sees an
 * invalid query.
 */
final class QuerySyntaxRule extends AnnotatedQueryRule {

    static final String ID = "QRY-001";

    QuerySyntaxRule() {
        super(ID);
    }

    @Override
    boolean accepts(AnnotatedQuery query) {
        return !query.statement().valid();
    }

    @Override
    List<AutomaticQueryRule.Finding> inspect(AnnotatedQuery query) {
        String error = query.statement().error().lines().findFirst().orElse("");
        return List.of(new AutomaticQueryRule.Finding("declares a query that is not valid Jakarta Query: " + error,
                "Correct the query text so that it follows the Jakarta Query grammar."));
    }
}
