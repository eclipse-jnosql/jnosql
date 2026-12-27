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

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("ValidationMode")
class ValidationModeTest {

    @Test
    @DisplayName("Should default to ERROR when the property is missing")
    void shouldDefaultToErrorWhenMissing() {
        assertThat(ValidationMode.resolve(null)).isEqualTo(ValidationMode.ERROR);
        assertThat(ValidationMode.resolve("  ")).isEqualTo(ValidationMode.ERROR);
        assertThat(ValidationMode.defaultMode()).isEqualTo(ValidationMode.ERROR);
    }

    @ParameterizedTest
    @ValueSource(strings = {"ERROR", "error", " Error "})
    @DisplayName("Should resolve ERROR explicitly")
    void shouldResolveError(String value) {
        assertThat(ValidationMode.resolve(value)).isEqualTo(ValidationMode.ERROR);
    }

    @ParameterizedTest
    @ValueSource(strings = {"WARN", "warn", " Warn "})
    @DisplayName("Should resolve WARN explicitly")
    void shouldResolveWarn(String value) {
        assertThat(ValidationMode.resolve(value)).isEqualTo(ValidationMode.WARN);
    }

    @ParameterizedTest
    @ValueSource(strings = {"OFF", "off", " Off "})
    @DisplayName("Should resolve OFF explicitly")
    void shouldResolveOff(String value) {
        assertThat(ValidationMode.resolve(value)).isEqualTo(ValidationMode.OFF);
    }

    @ParameterizedTest
    @ValueSource(strings = {"STRICT", "true", "WARNING"})
    @DisplayName("Should reject an unsupported value with an actionable message")
    void shouldRejectInvalidValue(String value) {
        assertThatThrownBy(() -> ValidationMode.resolve(value))
                .isInstanceOf(ValidationConfigurationException.class)
                .hasMessageContaining("'" + value + "'")
                .hasMessageContaining("jnosql.mapping.validation.mode")
                .hasMessageContaining("ERROR, WARN, OFF");
    }

    @Test
    @DisplayName("Should be enabled except when OFF")
    void shouldBeEnabledExceptWhenOff() {
        assertThat(ValidationMode.ERROR.isEnabled()).isTrue();
        assertThat(ValidationMode.WARN.isEnabled()).isTrue();
        assertThat(ValidationMode.OFF.isEnabled()).isFalse();
    }

    @Test
    @DisplayName("Should expose the configuration property")
    void shouldExposeProperty() {
        assertThat(ValidationMode.PROPERTY).isEqualTo("jnosql.mapping.validation.mode");
    }
}
