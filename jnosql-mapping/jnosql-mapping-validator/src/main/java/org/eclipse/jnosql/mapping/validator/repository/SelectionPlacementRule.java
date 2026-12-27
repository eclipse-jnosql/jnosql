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

import java.util.ArrayList;
import java.util.List;

/**
 * {@code MOD-005}: a {@code @Select} that cannot take effect: on a derived count, existence or deletion method, which
 * returns no projection, or one that names no attribute.
 */
final class SelectionPlacementRule extends ModifierRule {

    static final String ID = "MOD-005";

    SelectionPlacementRule() {
        super(ID);
    }

    @Override
    List<AutomaticQueryRule.Finding> inspect(ModifiedMethod method) {
        List<AutomaticQueryRule.Finding> findings = new ArrayList<>();
        if (method.selections().isEmpty()) {
            return findings;
        }
        if (method.operation() == ModifiedMethod.Operation.DERIVED_OTHER) {
            findings.add(new AutomaticQueryRule.Finding("declares @Select, but a " + method.derived().action().name().toLowerCase(java.util.Locale.ROOT)
                    + " method does not return a projection", "Remove @Select."));
        } else if (method.selections().stream().anyMatch(selection -> selection.value("value").orElse("").isBlank())) {
            findings.add(new AutomaticQueryRule.Finding("declares @Select without an attribute", "Name the attribute to select."));
        }
        return findings;
    }
}
