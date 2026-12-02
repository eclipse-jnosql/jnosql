/*
 *  Copyright (c) 2026 Contributors to the Eclipse Foundation
 *  All rights reserved. This program and the accompanying materials
 *  are made available under the terms of the Eclipse Public License 2.0
 *  and Apache License v2.0 which accompanies this distribution.
 *  The Eclipse Public License is available at https://www.eclipse.org/legal/epl-2.0
 *  and the Apache License v2.0 is available at https://www.apache.org/licenses/LICENSE-2.0.
 *  You may elect to redistribute this code under either of these licenses.
 *  Contributors:
 *  Otavio Santana
 */
package org.eclipse.jnosql.communication.function;

import java.util.Optional;

/**
 * Resolves the {@link FunctionSignature} of a function name: the standard functions first, then the
 * internal {@link ScalarOperation operations}.
 */
final class FunctionSignatures {

    private FunctionSignatures() {
    }

    static Optional<FunctionSignature> find(String name) {
        Optional<FunctionSignature> standard = StandardFunction.find(name).map(FunctionSignature.class::cast);
        if (standard.isPresent()) {
            return standard;
        }
        return ScalarOperation.find(name).map(FunctionSignature.class::cast);
    }
}
