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

import java.util.Arrays;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * How the persistence validation reacts to the violations it finds. The mode is shared by the
 * mapping, repository and query validation and is configured with the {@value #PROPERTY} property.
 * At compile time it is passed to the annotation processor as {@code -Ajnosql.mapping.validation.mode}.
 * Internal implementation; not part of the supported API.
 */
public enum ValidationMode {

    /**
     * Rejects invalid persistence mappings. It must be requested explicitly.
     */
    ERROR,

    /**
     * Reports actionable warnings and keeps the existing behavior where possible. This is the default mode.
     */
    WARN,

    /**
     * Disables the additional validation entirely.
     */
    OFF;

    /**
     * The configuration property that selects the validation mode.
     */
    public static final String PROPERTY = "jnosql.mapping.validation.mode";

    /**
     * Indicates whether the additional validation must run.
     *
     * @return {@code false} only for {@link #OFF}
     */
    public boolean isEnabled() {
        return this != OFF;
    }

    /**
     * Returns the mode used when the property is not configured.
     *
     * @return {@link #WARN}
     */
    public static ValidationMode defaultMode() {
        return WARN;
    }

    /**
     * Resolves the mode from the configured property value, ignoring case and surrounding whitespace.
     *
     * @param value the configured value, or {@code null} when the property is not configured
     * @return the default mode when the value is {@code null} or blank, otherwise the matching mode
     * @throws ValidationConfigurationException when the value is not a supported mode
     */
    public static ValidationMode resolve(String value) {
        if (value == null || value.isBlank()) {
            return defaultMode();
        }
        String normalized = value.strip().toUpperCase(Locale.ROOT);
        return Arrays.stream(values())
                .filter(mode -> mode.name().equals(normalized))
                .findFirst()
                .orElseThrow(() -> new ValidationConfigurationException(
                        "Invalid value '" + value + "' for the configuration property '" + PROPERTY
                                + "'. Supported values: " + supportedValues() + "."));
    }

    private static String supportedValues() {
        return Arrays.stream(values()).map(Enum::name).collect(Collectors.joining(", "));
    }
}
