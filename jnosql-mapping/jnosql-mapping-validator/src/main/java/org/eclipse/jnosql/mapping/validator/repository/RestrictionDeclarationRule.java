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
 * {@code MOD-008}: a {@code Restriction} parameter that is declared without the entity it restricts, or more than once.
 * The restriction itself is only known when the method runs and is never evaluated. A restriction on another entity is
 * reported by {@code AUT-007}.
 */
final class RestrictionDeclarationRule extends ModifierRule {

    static final String ID = "MOD-008";

    RestrictionDeclarationRule() {
        super(ID);
    }

    @Override
    List<AutomaticQueryRule.Finding> inspect(ModifiedMethod method) {
        List<AutomaticQueryRule.Finding> findings = new ArrayList<>();
        var restrictions = method.specials(LifecycleSignature.RESTRICTION);
        if (restrictions.size() > 1) {
            findings.add(new AutomaticQueryRule.Finding("declares more than one Restriction parameter", "Declare a single Restriction parameter."));
        }
        if (restrictions.stream().anyMatch(restriction -> restriction.arguments().isEmpty())) {
            findings.add(new AutomaticQueryRule.Finding("declares a raw Restriction parameter",
                    "Declare Restriction<" + method.entityName() + ">."));
        }
        return findings;
    }
}
