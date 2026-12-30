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
import java.util.Optional;

/**
 * {@code AUT-005}: a {@code @Find} method that returns {@code void}, so its results are lost. An explicit entity that contradicts the return type is reported by {@code CUR-002}.
 */
final class ResultShapeRule extends AutomaticQueryRule {

    static final String ID = "AUT-005";

    ResultShapeRule() {
        super(ID);
    }

    @Override
    List<Finding> inspect(AutomaticQuery query) {
        if (!query.find()) {
            return List.of();
        }
        return reason(query).map(reason -> new Finding("returns " + query.method().returnType().displayName() + ", " + reason,
                "Return an entity, a projection, or a container of them.")).stream().toList();
    }

    private Optional<String> reason(AutomaticQuery query) {
        var type = query.method().returnType();
        if ("void".equals(type.type().name()) || "java.lang.Void".equals(type.type().name())) {
            return Optional.of("but a @Find method must return its results");
        }
        return Optional.empty();
    }
}
