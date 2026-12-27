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
 * Reports a well-formed lifecycle {@code @Delete} that does not return {@code void}.
 */
final class LifecycleDeletionReturnRule extends OperationSignatureRule {

    static final String ID = "DEL-002";

    LifecycleDeletionReturnRule() {
        super(ID, DELETION);
    }

    @Override
    Optional<Finding> inspect(LifecycleSignature signature, RepositoryMethod method, OperationAnnotation operation) {
        boolean wellFormed = signature.deletion() == LifecycleSignature.Deletion.LIFECYCLE && signature.operands().size() == 1
                && signature.operands().get(0).form() != LifecycleSignature.Form.UNSUPPORTED;
        if (!wellFormed || signature.returnsVoidResult() != LifecycleSignature.Compatibility.INCOMPATIBLE) {
            return Optional.empty();
        }
        return Optional.of(new Finding("returns " + signature.returnType().displayName() + ", but deleting entities requires void",
                "Declare the method as void."));
    }
}
