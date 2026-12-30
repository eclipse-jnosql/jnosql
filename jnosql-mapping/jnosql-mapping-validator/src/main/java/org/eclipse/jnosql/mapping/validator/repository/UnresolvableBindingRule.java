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
 * {@code AUT-001}: a condition parameter that names no attribute, because it has no {@code @By} and the compiler did not
 * keep its name, so only a placeholder such as {@code arg0} remains.
 */
final class UnresolvableBindingRule extends AutomaticQueryRule {

    static final String ID = "AUT-001";

    UnresolvableBindingRule() {
        super(ID);
    }

    @Override
    List<Finding> inspect(AutomaticQuery query) {
        return query.conditions().stream()
                .filter(binding -> binding.name().isEmpty() && !binding.identifier())
                .map(binding -> new Finding("declares the condition parameter '" + binding.parameter().name()
                        + "' without a resolvable attribute name",
                        "Annotate the parameter with @By(\"attribute\") or compile with the -parameters option."))
                .toList();
    }
}
