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
 * Reports a parameter-based {@code @Delete}, one without entity parameters, that returns anything but {@code void}, the only
 * result the deletion runtime supports. A deletion without parameters is valid and deletes every entity.
 */
final class ParameterDeletionReturnRule extends OperationSignatureRule {

    static final String ID = "DEL-003";

    ParameterDeletionReturnRule() {
        super(ID, DELETION);
    }

    @Override
    Optional<Finding> inspect(LifecycleSignature signature, RepositoryMethod method, OperationAnnotation operation) {
        if (signature.deletion() != LifecycleSignature.Deletion.PARAMETER_BASED
                || signature.returnsVoidResult() != LifecycleSignature.Compatibility.INCOMPATIBLE) {
            return Optional.empty();
        }
        return Optional.of(new Finding("returns " + signature.returnType().displayName() + ", but deleting by conditions requires void",
                "Declare the method as void."));
    }
}
