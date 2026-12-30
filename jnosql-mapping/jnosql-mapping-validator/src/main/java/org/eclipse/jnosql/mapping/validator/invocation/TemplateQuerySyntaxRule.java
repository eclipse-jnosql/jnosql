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

import java.util.List;

/**
 * Reports a template query text that is not valid Jakarta Query, whatever the template specialization.
 */
final class TemplateQuerySyntaxRule implements ValidationRule<TemplateQuery> {

    static final String ID = "QRY-001";

    @Override
    public List<ValidationViolation> validate(TemplateQuery query) {
        if (query.statement().valid()) {
            return List.of();
        }
        return List.of(ValidationViolation.of(ID, query.subject(),
                "The template query is not valid Jakarta Query: " + query.statement().error().lines().findFirst().orElse("") + ".",
                "Correct the query text so that it follows the Jakarta Query grammar."));
    }
}
