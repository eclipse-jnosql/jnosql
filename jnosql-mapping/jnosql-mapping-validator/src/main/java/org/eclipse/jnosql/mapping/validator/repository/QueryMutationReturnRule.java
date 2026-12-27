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

import org.eclipse.jnosql.mapping.validator.model.TypeSignature;

import java.util.List;
import java.util.Set;

/**
 * {@code QRY-007}: an annotated {@code UPDATE} or {@code DELETE} query whose method returns something other than
 * {@code void} or {@link Void}, the only results the query execution supports. An unresolved return type is not
 * reported.
 */
final class QueryMutationReturnRule extends AnnotatedQueryRule {

    static final String ID = "QRY-007";

    private static final Set<String> SUPPORTED = Set.of("void", "java.lang.Void");

    QueryMutationReturnRule() {
        super(ID);
    }

    @Override
    boolean accepts(AnnotatedQuery query) {
        return query.statement().valid() && query.statement().kind().mutation();
    }

    @Override
    List<AutomaticQueryRule.Finding> inspect(AnnotatedQuery query) {
        TypeSignature returned = query.returnType();
        if (!returned.isResolved() || !returned.type().isResolved() || supported(returned)) {
            return List.of();
        }
        return List.of(new AutomaticQueryRule.Finding("returns " + query.returnType().displayName() + ", but a "
                + query.statement().kind().name() + " query supports only void",
                "Declare the method as void."));
    }

    private static boolean supported(TypeSignature type) {
        return !type.isArray() && SUPPORTED.contains(type.type().name());
    }
}
