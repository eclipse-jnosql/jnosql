/*
 *  Copyright (c) 2026 Contributors to the Eclipse Foundation
 *   All rights reserved. This program and the accompanying materials
 *   are made available under the terms of the Eclipse Public License v1.0
 *   and Apache License v2.0 which accompanies this distribution.
 *   The Eclipse Public License is available at http://www.eclipse.org/legal/epl-v10.html
 *   and the Apache License v2.0 is available at http://www.opensource.org/licenses/apache2.0.php.
 *
 *   You may elect to redistribute this code under either of these licenses.
 *
 *   Contributors:
 *
 *   Otavio Santana
 */
package org.eclipse.jnosql.communication.semistructured;

import org.eclipse.jnosql.communication.ReferenceToken;
import org.eclipse.jnosql.communication.Value;
import org.eclipse.jnosql.communication.function.EvaluableFunction;
import org.eclipse.jnosql.communication.function.NativeFunction;

/**
 * Checks the assignments of an update against the default read, modify and write execution, which can only apply
 * values that are available to the application.
 */
final class Assignments {

    private Assignments() {
    }

    static void requireSupported(Element assignment) {
        var value = assignment.value();
        // lazy values are independent by construction and must not be evaluated just to be inspected
        if (value instanceof FunctionValue || value instanceof TemporalValue || value instanceof EvaluableFunction) {
            return;
        }
        Object content = value;
        while (content instanceof Value wrapped) {
            if (wrapped instanceof FunctionValue || wrapped instanceof TemporalValue) {
                return;
            }
            content = wrapped.get();
        }
        if (content instanceof NativeFunction || content instanceof ReferenceToken) {
            throw new UnsupportedOperationException("The assignment to '" + assignment.name()
                    + "' depends on stored attributes and needs a database driver that supports calculated updates: "
                    + content);
        }
    }
}
