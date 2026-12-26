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
package org.eclipse.jnosql.communication.format;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

@DisplayName("The parameter formatter")
class ParameterFormatterTest {

    @Test
    @DisplayName("should prefix named and positional parameters")
    void shouldFormat() {
        assertThat(ParameterFormatter.named("name")).isEqualTo(":name");
        assertThat(ParameterFormatter.positional(1)).isEqualTo("?1");
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource({"name,:name", ":name,:name", "?1,?1"})
    @DisplayName("should not duplicate the prefix of a raw name")
    void shouldFormatRawName(String raw, String expected) {
        assertThat(ParameterFormatter.of(raw)).isEqualTo(expected);
    }

    @Test
    @DisplayName("should reject a null name")
    void shouldRejectNull() {
        assertThatNullPointerException().isThrownBy(() -> ParameterFormatter.named(null));
        assertThatNullPointerException().isThrownBy(() -> ParameterFormatter.of(null));
    }
}
