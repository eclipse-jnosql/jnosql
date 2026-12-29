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
package org.eclipse.jnosql.mapping.validator.invocation;

import org.eclipse.jnosql.mapping.validator.invocation.MethodContract.Role;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Invocation model")
class InvocationModelTest {

    @Test
    @DisplayName("Should keep resolved and unresolved static values apart")
    void shouldRepresentStaticValues() {
        assertThat(StaticValue.of("name").value()).contains("name");
        assertThat(StaticValue.unresolved().value()).isEmpty();
    }

    @Test
    @DisplayName("Should provide the contracts of the three roles")
    void shouldProvideStandardContracts() {
        assertThat(MethodContracts.standard()).extracting(MethodContract::role).contains(Role.values());
    }

    @Test
    @DisplayName("Should reject a contract without a parameter list")
    void shouldRejectInvalidContract() {
        assertThatThrownBy(() -> new MethodContract("a.B", "m", null, Role.QUERY_TEXT, 0))
                .isInstanceOf(NullPointerException.class);
        assertThat(List.of(Role.values())).hasSize(3);
    }
}
