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

import org.eclipse.jnosql.mapping.validator.model.RepositoryMethod;

import java.util.Optional;

/**
 * Reports {@code @Insert}, {@code @Update} and {@code @Save} methods that do not declare exactly one entity or batch
 * parameter. Special parameters are reported by the modifier rule instead.
 */
final class LifecycleParameterCountRule extends OperationSignatureRule {

    static final String ID = "LIF-001";

    LifecycleParameterCountRule() {
        super(ID, LIFECYCLE);
    }

    @Override
    Optional<Finding> inspect(LifecycleSignature signature, RepositoryMethod method, OperationAnnotation operation) {
        int count = signature.operands().size();
        if (count == 1) {
            return Optional.empty();
        }
        return Optional.of(new Finding("declares " + count + " entity parameters, but it requires exactly one",
                "Declare a single parameter: an entity, a List of entities or an array of entities."));
    }
}
