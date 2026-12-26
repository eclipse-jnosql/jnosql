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

import org.eclipse.jnosql.mapping.validator.config.ValidationConfigurationException;
import org.eclipse.jnosql.mapping.validator.config.ValidationMode;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("ValidationModeResolver")
class ValidationModeResolverTest {

    @AfterEach
    void clearProperty() {
        System.clearProperty(ValidationMode.PROPERTY);
    }

    @Test
    @DisplayName("Should default to ERROR when the property is not configured")
    void shouldDefaultToError() {
        assertThat(ValidationModeResolver.resolve()).isEqualTo(ValidationMode.ERROR);
    }

    @ParameterizedTest
    @EnumSource(ValidationMode.class)
    @DisplayName("Should read the configured mode")
    void shouldReadConfiguredMode(ValidationMode mode) {
        System.setProperty(ValidationMode.PROPERTY, mode.name().toLowerCase());

        assertThat(ValidationModeResolver.resolve()).isEqualTo(mode);
    }

    @Test
    @DisplayName("Should fail with an actionable error when the configured mode is invalid")
    void shouldRejectInvalidMode() {
        System.setProperty(ValidationMode.PROPERTY, "STRICT");

        assertThatThrownBy(ValidationModeResolver::resolve)
                .isInstanceOf(ValidationConfigurationException.class)
                .hasMessageContaining("STRICT")
                .hasMessageContaining(ValidationMode.PROPERTY);
    }
}
