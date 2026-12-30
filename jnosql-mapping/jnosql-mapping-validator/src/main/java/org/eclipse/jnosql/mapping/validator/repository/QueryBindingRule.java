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
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * {@code QRY-005}: an annotated query whose named parameters and method parameters do not match: a named parameter that
 * no method parameter binds, a method parameter that the query never uses, or two method parameters that bind the same
 * name. A placeholder repeated in the query shares one binding. A query that mixes binding styles is left to
 * {@code QRY-004}.
 */
final class QueryBindingRule extends AnnotatedQueryRule {

    static final String ID = "QRY-005";

    QueryBindingRule() {
        super(ID);
    }

    @Override
    boolean accepts(AnnotatedQuery query) {
        return query.statement().valid() && !query.statement().mixesBindingStyles();
    }

    @Override
    List<AutomaticQueryRule.Finding> inspect(AnnotatedQuery query) {
        List<AutomaticQueryRule.Finding> findings = new ArrayList<>();
        for (QueryPlaceholder placeholder : query.statement().named()) {
            if (query.typeOf(placeholder).isEmpty()) {
                findings.add(new AutomaticQueryRule.Finding("uses " + placeholder.token() + " in its query, but no parameter binds it",
                        "Name a parameter with @Param(\"" + placeholder.name() + "\"), or compile with -parameters so that its Java name is kept."));
            }
        }
        Set<String> names = new HashSet<>();
        for (QueryBinding binding : query.ordinary()) {
            if (!used(query, binding)) {
                findings.add(new AutomaticQueryRule.Finding("declares parameter '" + binding.parameter().name() + "', which its query never uses",
                        "Remove the parameter or use it in the query."));
            }
            if (binding.name().filter(name -> !names.add(name)).isPresent()) {
                findings.add(new AutomaticQueryRule.Finding("binds the name '" + binding.name().orElse("") + "' with more than one parameter",
                        "Give each query parameter a distinct @Param name."));
            }
        }
        return findings;
    }

    private static boolean used(AnnotatedQuery query, QueryBinding binding) {
        return query.statement().placeholders().stream().anyMatch(placeholder -> placeholder.isPositional()
                ? placeholder.position() == binding.position() : binding.name().filter(placeholder.name()::equals).isPresent());
    }
}
