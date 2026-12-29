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
 * Applies the template query rules to the query text of an invocation. The text is parsed and its entity resolved once,
 * however many rules examine it. An invocation that does not pass a static query text has nothing to validate.
 */
final class TemplateQueryRule implements ValidationRule<QueryInvocation> {

    private final List<ValidationRule<TemplateQuery>> rules;

    TemplateQueryRule(List<ValidationRule<TemplateQuery>> rules) {
        this.rules = List.copyOf(rules);
    }

    @Override
    public List<ValidationViolation> validate(QueryInvocation invocation) {
        return TemplateQuery.of(invocation)
                .map(query -> rules.stream().flatMap(rule -> rule.validate(query).stream()).toList())
                .orElse(List.of());
    }
}
