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
 * Reports a lifecycle {@code @Delete}, one that receives an entity, that does not declare exactly one entity or
 * supported batch parameter. A malformed lifecycle deletion is never reinterpreted as a parameter-based deletion.
 */
final class LifecycleDeletionShapeRule extends OperationSignatureRule {

    static final String ID = "DEL-001";

    LifecycleDeletionShapeRule() {
        super(ID, DELETION);
    }

    @Override
    Optional<Finding> inspect(LifecycleSignature signature, RepositoryMethod method, OperationAnnotation operation) {
        if (signature.deletion() != LifecycleSignature.Deletion.LIFECYCLE) {
            return Optional.empty();
        }
        int count = signature.operands().size();
        if (count != 1) {
            return Optional.of(new Finding("receives an entity but declares " + count + " parameters, and it requires exactly one",
                    "Declare a single entity, List of entities or array of entities, or remove the entity to delete by conditions."));
        }
        if (signature.operands().get(0).form() == LifecycleSignature.Form.UNSUPPORTED) {
            return Optional.of(new Finding("receives the unsupported parameter type " + signature.operands().get(0).element().displayName(),
                    "Use an entity, or a List, Set, Collection, Iterable or one-dimensional array of entities."));
        }
        return Optional.empty();
    }
}
