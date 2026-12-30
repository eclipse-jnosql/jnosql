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
 * Reports {@code @Insert}, {@code @Update} and {@code @Save} methods that neither return {@code void} nor the entity or
 * entities they receive in the same single, array or collection shape. Asynchronous return types are not supported
 * by lifecycle operations. A method whose parameter is already invalid is reported by the parameter rules only.
 */
final class LifecycleReturnTypeRule extends OperationSignatureRule {

    static final String ID = "LIF-003";

    LifecycleReturnTypeRule() {
        super(ID, LIFECYCLE);
    }

    @Override
    Optional<Finding> inspect(LifecycleSignature signature, RepositoryMethod method, OperationAnnotation operation) {
        if (signature.operands().size() != 1 || !isValidOperand(signature.operands().get(0))
                || signature.matchesOperand() != LifecycleSignature.Compatibility.INCOMPATIBLE) {
            return Optional.empty();
        }
        return Optional.of(new Finding("returns " + signature.returnType().displayName() + ", which is incompatible with its parameter",
                "Return void, or the entity, List or array it receives, in the same shape."));
    }

    private static boolean isValidOperand(LifecycleSignature.Operand operand) {
        return operand.kind() == EntityTypes.Kind.ENTITY && operand.form() != LifecycleSignature.Form.UNSUPPORTED;
    }
}
