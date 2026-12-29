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

import org.eclipse.jnosql.mapping.validator.engine.ValidationRule;

import java.util.List;

/**
 * The rules that validate the statically known queries and fluent attribute names of the inspected invocations.
 * Internal implementation; not part of the supported API.
 */
public final class QueryInvocationRules {

    private static final List<ValidationRule<QueryInvocation>> RULES = List.of(
            new TemplateQueryRule(List.of(new TemplateQuerySyntaxRule(), new TemplateQueryAttributeRule(),
                    new TemplateQueryOperandRule())),
            new FluentAttributeRule());

    private QueryInvocationRules() {
    }

    /**
     * Returns the rules.
     *
     * @return the immutable rules
     */
    public static List<ValidationRule<QueryInvocation>> rules() {
        return RULES;
    }
}
