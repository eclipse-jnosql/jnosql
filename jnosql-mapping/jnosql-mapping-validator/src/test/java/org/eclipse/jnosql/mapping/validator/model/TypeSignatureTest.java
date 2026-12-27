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
package org.eclipse.jnosql.mapping.validator.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("TypeSignature")
class TypeSignatureTest {

    private static final TypeSignature STRING = TypeSignature.of(TypeDescriptor.of("java.lang.String"));
    private static final TypeSignature PERSON = TypeSignature.of(TypeDescriptor.of("com.acme.Person"));

    @Test
    @DisplayName("Should keep nested generic arguments and render them")
    void shouldKeepNestedGenerics() {
        var list = TypeSignature.parameterized(TypeDescriptor.of("java.util.List"), List.of(PERSON));
        var map = TypeSignature.parameterized(TypeDescriptor.of("java.util.Map"), List.of(STRING, list));

        assertThat(map.isParameterized()).isTrue();
        assertThat(map.arguments()).containsExactly(STRING, list);
        assertThat(map.arguments().get(1).arguments()).containsExactly(PERSON);
        assertThat(map.displayName()).isEqualTo("Map<String, List<Person>>");
    }

    @Test
    @DisplayName("Should represent arrays by their component and dimensions")
    void shouldRepresentArrays() {
        var matrix = STRING.arrayOf().arrayOf();

        assertThat(matrix.isArray()).isTrue();
        assertThat(matrix.arrayDimensions()).isEqualTo(2);
        assertThat(matrix.type()).isEqualTo(STRING.type());
        assertThat(matrix.displayName()).isEqualTo("String[][]");
        assertThat(STRING.isArray()).isFalse();
    }

    @Test
    @DisplayName("Should keep primitives distinct from wrappers while erasing to the wrapper")
    void shouldKeepPrimitives() {
        var primitive = TypeSignature.primitive("long");
        var wrapper = TypeSignature.of(TypeDescriptor.of("java.lang.Long"));

        assertThat(primitive.primitive()).isTrue();
        assertThat(primitive.type()).isEqualTo(wrapper.type());
        assertThat(primitive).isNotEqualTo(wrapper);
        assertThat(primitive.displayName()).isEqualTo("long");
        assertThat(wrapper.displayName()).isEqualTo("Long");
        assertThat(TypeSignature.primitive("int").arrayOf().displayName()).isEqualTo("int[]");
        assertThat(TypeSignature.primitive("void").displayName()).isEqualTo("void");
    }

    @Test
    @DisplayName("Should be unresolved when the type or any argument is unresolved")
    void shouldTrackResolution() {
        var unknown = TypeSignature.of(TypeDescriptor.unresolved("T"));
        var list = TypeSignature.parameterized(TypeDescriptor.of("java.util.List"), List.of(unknown));

        assertThat(PERSON.isResolved()).isTrue();
        assertThat(unknown.isResolved()).isFalse();
        assertThat(list.isResolved()).isFalse();
        assertThat(TypeSignature.parameterized(TypeDescriptor.of("java.util.List"), List.of(PERSON)).isResolved()).isTrue();
        assertThat(list.displayName()).isEqualTo("List<T>");
    }

    @Test
    @DisplayName("Should copy its arguments")
    void shouldBeImmutable() {
        var arguments = new java.util.ArrayList<>(List.of(PERSON));
        var list = TypeSignature.parameterized(TypeDescriptor.of("java.util.List"), arguments);
        arguments.clear();

        assertThat(list.arguments()).containsExactly(PERSON);
        assertThatThrownBy(() -> list.arguments().clear()).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    @DisplayName("Should reject invalid declarations")
    void shouldRejectInvalid() {
        assertThatThrownBy(() -> TypeSignature.primitive("String")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new TypeSignature(STRING.type(), List.of(), -1, false)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new TypeSignature(STRING.type(), List.of(PERSON), 0, true)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> TypeSignature.of(null)).isInstanceOf(NullPointerException.class);
    }
}
