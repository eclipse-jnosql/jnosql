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

import org.eclipse.jnosql.mapping.validator.model.RepositoryParameter;
import org.eclipse.jnosql.mapping.validator.model.TypeSignature;

import java.util.Optional;
import java.util.regex.Pattern;

/**
 * A parameter of an annotated query method as the query can bind it: by the name {@code @Param} gives it or, without
 * it, by its Java name unless the compiler did not keep that name, and by its position among the query parameters.
 * Special parameters take no part in the binding and have no position. Internal implementation; not part of the
 * supported API.
 *
 * @param parameter the declared parameter
 * @param type      the parameter type after generic substitution
 * @param position  the position among the query parameters starting at one, or zero for a special parameter
 */
record QueryBinding(RepositoryParameter parameter, TypeSignature type, int position) {

    static final String PARAM = "jakarta.data.repository.Param";
    private static final Pattern UNAVAILABLE_NAME = Pattern.compile("arg\\d+");

    boolean special() {
        return position == 0;
    }

    boolean hasParam() {
        return parameter.annotation(PARAM).isPresent();
    }

    /**
     * Returns the name the query binds, which is empty when {@code @Param} has no name or the Java name is only a
     * placeholder such as {@code arg0}.
     */
    Optional<String> name() {
        if (hasParam()) {
            return parameter.annotation(PARAM).flatMap(param -> param.value("value")).filter(value -> !value.isBlank());
        }
        String javaName = parameter.name();
        return javaName.isBlank() || UNAVAILABLE_NAME.matcher(javaName).matches() ? Optional.empty() : Optional.of(javaName);
    }
}
