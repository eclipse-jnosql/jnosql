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
 * {@code MTH-003}: a static ordering attribute that the targeted entity does not have.
 */
final class DerivedUnknownOrderRule extends DerivedQueryRule {

    static final String ID = "MTH-003";

    DerivedUnknownOrderRule() {
        super(ID);
    }

    @Override
    List<AutomaticQueryRule.Finding> inspect(DerivedQuery query) {
        return query.parsed().ordering().stream().distinct().filter(attribute -> unknown(query, attribute))
                .map(attribute -> new AutomaticQueryRule.Finding("orders by the attribute '" + attribute + "', which "
                        + query.entityName() + " does not declare", "Order by an existing attribute of " + query.entityName() + "."))
                .toList();
    }
}
