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
package org.eclipse.jnosql.mapping.reflection;

import org.eclipse.microprofile.config.ConfigProvider;
import org.eclipse.jnosql.mapping.validator.config.ValidationMode;

import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Reads the persistence validation mode from the MicroProfile Config, as the other mapping settings are read.
 */
final class ValidationModeResolver {

    private static final Logger LOGGER = Logger.getLogger(ValidationModeResolver.class.getName());

    private ValidationModeResolver() {
    }

    /**
     * Resolves the configured mode.
     *
     * @return the configured mode, or the default mode when it is not configured
     * or no MicroProfile Config is available
     * @throws org.eclipse.jnosql.mapping.validator.config.ValidationConfigurationException when the configured
     *                                                                                      value is not supported
     */
    static ValidationMode resolve() {
        return ValidationMode.resolve(read().orElse(null));
    }

    private static Optional<String> read() {
        try {
            return ConfigProvider.getConfig().getOptionalValue(ValidationMode.PROPERTY, String.class);
        } catch (NoClassDefFoundError | IllegalStateException exception) {
            LOGGER.log(Level.FINE, "MicroProfile Config is not available, using the default validation mode",
                    exception);
            return Optional.empty();
        }
    }
}
