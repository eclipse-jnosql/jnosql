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
 * {@code MTH-001}: a method name the existing method name parser rejects.
 */
final class DerivedSyntaxRule extends DerivedQueryRule {

    static final String ID = "MTH-001";

    DerivedSyntaxRule() {
        super(ID);
    }

    @Override
    boolean accepts(DerivedQuery query) {
        return !query.parsed().valid();
    }

    @Override
    List<AutomaticQueryRule.Finding> inspect(DerivedQuery query) {
        return List.of(new AutomaticQueryRule.Finding("is not a valid derived query: " + query.parsed().syntaxError(),
                "Rename the method with the pattern action, By, conditions and OrderBy, or annotate it with @Find or @Query."));
    }
}
