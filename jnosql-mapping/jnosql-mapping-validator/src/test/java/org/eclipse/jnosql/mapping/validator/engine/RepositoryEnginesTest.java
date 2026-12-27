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
package org.eclipse.jnosql.mapping.validator.engine;

import org.eclipse.jnosql.mapping.validator.config.ValidationMode;
import org.eclipse.jnosql.mapping.validator.model.RepositoryDeclaration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("RepositoryEngines")
class RepositoryEnginesTest {

    private static final RepositoryDeclaration REPOSITORY = new RepositoryDeclaration("com.acme.PersonRepository", "",
            List.of(), List.of(), List.of(), true, java.util.Map.of(), List.of(), java.util.Map.of());

    @ParameterizedTest
    @EnumSource(ValidationMode.class)
    @DisplayName("Should compose the engine for each validation mode")
    void shouldComposeForEachMode(ValidationMode mode) {
        var engines = RepositoryEngines.of(mode);

        assertThat(engines.repository().mode()).isEqualTo(mode);
        assertThat(engines.repository().isEnabled()).isEqualTo(mode != ValidationMode.OFF);
        assertThat(engines.repository().validate(REPOSITORY).isValid()).isTrue();
    }

    @Test
    @DisplayName("Should reject a missing mode")
    void shouldRejectNullMode() {
        assertThatThrownBy(() -> RepositoryEngines.of(null)).isInstanceOf(NullPointerException.class);
    }
}
