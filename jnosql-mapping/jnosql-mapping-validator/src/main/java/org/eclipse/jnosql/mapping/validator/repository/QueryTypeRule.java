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
 * {@code QRY-006}: an annotated query that compares an attribute with a parameter or another attribute of an
 * incompatible type, or applies an operation the attribute type does not support. The semantics are the shared ones;
 * this rule only supplies the types of the method parameters. A parameter that cannot be bound is left to
 * {@code QRY-005}, and a converted attribute is never reported.
 */
final class QueryTypeRule extends AnnotatedQueryRule {

    static final String ID = "QRY-006";

    QueryTypeRule() {
        super(ID);
    }

    @Override
    List<AutomaticQueryRule.Finding> inspect(AnnotatedQuery query) {
        return QueryStatementChecks.typeProblems(query.statement(), query.attributes(), query::typeOf).stream()
                .map(problem -> new AutomaticQueryRule.Finding("has a query that is invalid: " + problem.description(), problem.recommendation()))
                .toList();
    }
}
