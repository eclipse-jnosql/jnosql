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

import org.eclipse.jnosql.mapping.validator.diagnostic.ValidationViolation;
import org.eclipse.jnosql.mapping.validator.engine.ValidationRule;
import org.eclipse.jnosql.mapping.validator.query.QueryStatementChecks;

import java.util.Optional;
import java.util.List;

/**
 * Reports the comparisons of a template query that the attribute type does not support or whose operands do not match it.
 * Parameter types are not known for a template call, so a placeholder operand is never checked.
 */
final class TemplateQueryOperandRule implements ValidationRule<QueryInvocation> {

    static final String ID = "QRY-006";

    @Override
    public List<ValidationViolation> validate(QueryInvocation invocation) {
        return TemplateQuery.of(invocation).filter(query -> query.statement().valid())
                .flatMap(query -> query.entity().map(entity -> QueryStatementChecks
                        .typeProblems(query.statement(), entity.attributes(), placeholder -> Optional.empty()).stream()
                        .map(problem -> ValidationViolation.of(ID, invocation.subject(),
                                "The template query is invalid: " + problem.description(), problem.recommendation()))
                        .toList()))
                .orElse(List.of());
    }
}
