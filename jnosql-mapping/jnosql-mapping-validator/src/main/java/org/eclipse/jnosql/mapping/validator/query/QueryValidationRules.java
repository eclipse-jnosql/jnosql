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
package org.eclipse.jnosql.mapping.validator.query;

import org.eclipse.jnosql.mapping.validator.engine.ValidationRule;

import java.util.List;

/**
 * The query semantic rules shared by repository, query by method name, annotated and template queries.
 * They are not part of any active validation yet. Internal implementation; not part of the supported API.
 */
public final class QueryValidationRules {

    private QueryValidationRules() {
    }

    /**
     * Returns the rules that validate the conditions of a query against the entity it addresses.
     *
     * @return the rules, which ignore whatever cannot be determined from the declarations
     */
    public static List<ValidationRule<QueryTarget>> rules() {
        return List.of(new UnknownQueryAttributeRule(), new IncompatibleQueryOperandRule());
    }
}
