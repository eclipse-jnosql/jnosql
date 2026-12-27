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
 * Reports {@code @Insert}, {@code @Update} and {@code @Save} methods whose only parameter is not an entity or a
 * supported batch of entities. Parameters whose type is not resolved are deferred.
 */
final class LifecycleEntityParameterRule extends OperationSignatureRule {

    static final String ID = "LIF-002";

    LifecycleEntityParameterRule() {
        super(ID, LIFECYCLE);
    }

    @Override
    Optional<Finding> inspect(LifecycleSignature signature, RepositoryMethod method, OperationAnnotation operation) {
        if (signature.operands().size() != 1) {
            return Optional.empty();
        }
        LifecycleSignature.Operand operand = signature.operands().get(0);
        String type = operand.element().displayName();
        if (operand.form() == LifecycleSignature.Form.UNSUPPORTED) {
            return Optional.of(new Finding("uses the unsupported parameter type " + type,
                    "Use an entity, or a List, Set, Collection, Iterable or one-dimensional array of entities."));
        }
        if (operand.kind() == EntityTypes.Kind.OTHER) {
            return Optional.of(new Finding("uses the parameter type " + type + ", which is not a Jakarta NoSQL entity",
                    "Use a type annotated with @Entity, or a List or array of it."));
        }
        return Optional.empty();
    }
}
