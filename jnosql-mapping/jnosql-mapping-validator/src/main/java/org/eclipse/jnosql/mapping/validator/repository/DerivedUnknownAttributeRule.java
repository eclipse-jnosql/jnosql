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
 * {@code MTH-002}: a condition of the method name that references an attribute or path the targeted entity does not
 * have. Nothing is reported when the entity is not resolved.
 */
final class DerivedUnknownAttributeRule extends DerivedQueryRule {

    static final String ID = "MTH-002";

    DerivedUnknownAttributeRule() {
        super(ID);
    }

    @Override
    List<AutomaticQueryRule.Finding> inspect(DerivedQuery query) {
        return query.parsed().conditions().stream().map(DerivedCondition::attribute).distinct()
                .filter(attribute -> unknown(query, attribute))
                .map(attribute -> new AutomaticQueryRule.Finding("references the attribute '" + attribute + "', which "
                        + query.entityName() + " does not declare", "Use an existing attribute or embedded path of "
                        + query.entityName() + " in the method name."))
                .toList();
    }
}
