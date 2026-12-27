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

import org.eclipse.jnosql.mapping.validator.model.AnnotationDeclaration;

import java.util.ArrayList;
import java.util.List;

/**
 * {@code MOD-003}: a {@code @First} whose value is not a positive integer, or a static limit, either {@code @First} or a
 * derived {@code First} keyword, that is combined with another limit: a {@code Limit} or {@code PageRequest} parameter,
 * a page result, or both static limits at once.
 */
final class LimitRule extends ModifierRule {

    static final String ID = "MOD-003";

    LimitRule() {
        super(ID);
    }

    @Override
    List<AutomaticQueryRule.Finding> inspect(ModifiedMethod method) {
        if (!method.operation().modifiable()) {
            return List.of();
        }
        List<AutomaticQueryRule.Finding> findings = new ArrayList<>();
        boolean annotated = !method.first().isEmpty();
        boolean keyword = method.derived() != null && method.derived().limit() > 0;
        for (AnnotationDeclaration first : method.first()) {
            String value = first.value("value").orElse("1");
            if (!positive(value)) {
                findings.add(new AutomaticQueryRule.Finding("declares @First(" + value + "), which is not a positive limit", "Use a limit of at least 1."));
            }
        }
        String limit = annotated ? "@First" : "the First keyword of the method name";
        if (annotated && keyword) {
            findings.add(new AutomaticQueryRule.Finding("limits the results with both @First and the First keyword of its name", "Keep a single limit."));
        }
        if (annotated || keyword) {
            for (String special : List.of(LifecycleSignature.LIMIT, LifecycleSignature.PAGE_REQUEST)) {
                if (!method.specials(special).isEmpty()) {
                    String name = special.substring(special.lastIndexOf('.') + 1);
                    findings.add(new AutomaticQueryRule.Finding("combines " + limit + " with a " + name + " parameter",
                            "Remove " + limit + " or the " + name + " parameter, because only one limit applies."));
                }
            }
            if (method.paginated()) {
                findings.add(new AutomaticQueryRule.Finding("combines " + limit + " with the page result " + method.returnType().displayName(),
                        "Remove " + limit + ", because the page request defines the limit."));
            }
        }
        return findings;
    }

    private static boolean positive(String value) {
        try {
            return Integer.parseInt(value.trim()) > 0;
        } catch (NumberFormatException exception) {
            return false;
        }
    }
}
