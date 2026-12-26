/*
 *  Copyright (c) 2026 Contributors to the Eclipse Foundation
 *   All rights reserved. This program and the accompanying materials
 *  are made available under the terms of the Eclipse Public License 2.0
 * and Apache License v2.0 which accompanies this distribution.
 * The Eclipse Public License is available at https://www.eclipse.org/legal/epl-2.0
 * and the Apache License v2.0 is available at https://www.apache.org/licenses/LICENSE-2.0.
 * You may elect to redistribute this code under either of these licenses.
 *
 */
package org.eclipse.jnosql.communication.query;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("The readable representation of query values")
class QueryValueRepresentationTest {

    @Test
    @DisplayName("should show literals the way they are written in a query")
    void shouldShowLiterals() {
        assertThat(StringQueryValue.of("Otavio")).hasToString("'Otavio'");
        assertThat(StringQueryValue.of("O'Neil")).hasToString("'O''Neil'");
        assertThat(NumberQueryValue.of(100)).hasToString("100");
        assertThat(NumberQueryValue.of(10.5)).hasToString("10.5");
        assertThat(BooleanQueryValue.TRUE).hasToString("TRUE");
        assertThat(BooleanQueryValue.FALSE).hasToString("FALSE");
        assertThat(NullQueryValue.INSTANCE).hasToString("NULL");
    }

    @Test
    @DisplayName("should show an enum by its qualified constant")
    void shouldShowEnum() {
        assertThat(EnumQueryValue.of(TimeUnit.DAYS)).hasToString("java.util.concurrent.TimeUnit.DAYS");
    }

    @Test
    @DisplayName("should keep an attribute path distinct from a string literal")
    void shouldShowPath() {
        assertThat(QueryPath.of("minimumStock")).hasToString("minimumStock");
        assertThat(QueryPath.of("address.city")).hasToString("address.city");
        assertThat(StringQueryValue.of("minimumStock")).hasToString("'minimumStock'");
    }

    @ParameterizedTest
    @EnumSource(TemporalQueryValue.class)
    @DisplayName("should show a temporal expression as its keywords without resolving the clock")
    void shouldShowTemporal(TemporalQueryValue value) {
        assertThat(value.toString()).isEqualTo(value.name().replace('_', ' '));
    }

    @Test
    @DisplayName("should keep the name of the temporal constants")
    void shouldKeepTemporalName() {
        assertThat(TemporalQueryValue.LOCAL_DATE).hasToString("LOCAL DATE");
        assertThat(TemporalQueryValue.LOCAL_DATETIME).hasToString("LOCAL DATETIME");
        assertThat(TemporalQueryValue.LOCAL_TIME).hasToString("LOCAL TIME");
        assertThat(TemporalQueryValue.valueOf("LOCAL_DATE")).isSameAs(TemporalQueryValue.LOCAL_DATE);
    }
}
