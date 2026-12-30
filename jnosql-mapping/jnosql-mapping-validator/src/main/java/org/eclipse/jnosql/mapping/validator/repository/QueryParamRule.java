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
 * {@code QRY-009}: a {@code @Param} that cannot bind a query parameter, because it annotates a special parameter such
 * as pagination, sorting or a limit, or because it gives no name. It does not depend on the query text.
 */
final class QueryParamRule extends AnnotatedQueryRule {

    static final String ID = "QRY-009";

    QueryParamRule() {
        super(ID);
    }

    @Override
    boolean accepts(AnnotatedQuery query) {
        return true;
    }

    @Override
    List<AutomaticQueryRule.Finding> inspect(AnnotatedQuery query) {
        List<AutomaticQueryRule.Finding> findings = new ArrayList<>();
        for (QueryBinding binding : query.bindings()) {
            if (!binding.hasParam()) {
                continue;
            }
            String parameter = binding.parameter().name();
            if (binding.special()) {
                findings.add(new AutomaticQueryRule.Finding("annotates the special parameter '" + parameter + "' of type "
                        + binding.type().displayName() + " with @Param", "Remove @Param, because special parameters never bind query parameters."));
            } else if (binding.name().isEmpty()) {
                findings.add(new AutomaticQueryRule.Finding("declares @Param on parameter '" + parameter + "' without a name",
                        "Give @Param the name the query uses."));
            }
        }
        return findings;
    }
}
