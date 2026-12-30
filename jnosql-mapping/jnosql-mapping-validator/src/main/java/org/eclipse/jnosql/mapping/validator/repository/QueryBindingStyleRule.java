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

import org.eclipse.jnosql.mapping.validator.query.QueryPlaceholder;

import java.util.ArrayList;
import java.util.List;

/**
 * {@code QRY-004}: an annotated query that mixes named and positional parameters, or whose positional parameter does
 * not designate a query parameter of the method. Positions count the query parameters only, which excludes the special
 * parameters, as the runtime does.
 */
final class QueryBindingStyleRule extends AnnotatedQueryRule {

    static final String ID = "QRY-004";

    QueryBindingStyleRule() {
        super(ID);
    }

    @Override
    List<AutomaticQueryRule.Finding> inspect(AnnotatedQuery query) {
        List<AutomaticQueryRule.Finding> findings = new ArrayList<>();
        if (query.statement().mixesBindingStyles()) {
            findings.add(new AutomaticQueryRule.Finding("mixes named and positional parameters in its query",
                    "Use either named parameters such as :name or positional parameters such as ?1, not both."));
        }
        int count = query.ordinary().size();
        for (QueryPlaceholder placeholder : query.statement().positional()) {
            if (placeholder.position() < 1 || placeholder.position() > count) {
                findings.add(new AutomaticQueryRule.Finding("uses " + placeholder.token() + ", but the method declares " + count
                        + " query parameter(s) and positions start at 1",
                        "Use a position between 1 and the number of query parameters, which excludes special parameters."));
            }
        }
        return findings;
    }
}
