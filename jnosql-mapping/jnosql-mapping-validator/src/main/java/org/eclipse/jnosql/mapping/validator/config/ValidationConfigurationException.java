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
package org.eclipse.jnosql.mapping.validator.config;

/**
 * Thrown when the persistence validation configuration holds an unsupported value.
 * Internal implementation; not part of the supported API.
 */
public class ValidationConfigurationException extends IllegalArgumentException {

    /**
     * Creates the exception.
     *
     * @param message the actionable description of the invalid configuration
     */
    public ValidationConfigurationException(String message) {
        super(message);
    }
}
