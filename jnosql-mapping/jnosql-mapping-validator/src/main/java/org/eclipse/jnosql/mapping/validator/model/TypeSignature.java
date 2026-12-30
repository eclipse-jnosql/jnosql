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

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * A type as it is written in a declaration, keeping what {@link TypeDescriptor} erases: the type arguments, the array
 * dimensions and whether the type is a primitive. The erased type is still a {@link TypeDescriptor}, so primitives are
 * represented by their wrapper there and compare equal to it. Internal implementation; not part of the supported API.
 *
 * @param type            the erased type, or its component type for an array
 * @param arguments       the type arguments, in order; empty when the type is not parameterized
 * @param arrayDimensions the number of array dimensions, zero when the type is not an array
 * @param primitive       whether the type, or the component of an array, is a Java primitive or {@code void}
 */
public record TypeSignature(TypeDescriptor type, List<TypeSignature> arguments, int arrayDimensions, boolean primitive) {

    private static final Map<String, String> PRIMITIVES = Map.ofEntries(
            Map.entry("boolean", "java.lang.Boolean"), Map.entry("byte", "java.lang.Byte"),
            Map.entry("short", "java.lang.Short"), Map.entry("int", "java.lang.Integer"),
            Map.entry("long", "java.lang.Long"), Map.entry("float", "java.lang.Float"),
            Map.entry("double", "java.lang.Double"), Map.entry("char", "java.lang.Character"),
            Map.entry("void", "java.lang.Void"));

    /**
     * Creates the signature.
     *
     * @throws NullPointerException     when {@code type} or {@code arguments} is {@code null}
     * @throws IllegalArgumentException when the dimensions are negative or a primitive has type arguments
     */
    public TypeSignature {
        Objects.requireNonNull(type, "type is required");
        arguments = List.copyOf(Objects.requireNonNull(arguments, "arguments is required"));
        if (arrayDimensions < 0) {
            throw new IllegalArgumentException("arrayDimensions must not be negative");
        }
        if (primitive && !arguments.isEmpty()) {
            throw new IllegalArgumentException("a primitive type cannot have type arguments");
        }
    }

    /**
     * Creates the signature of a type without type arguments.
     *
     * @param type the erased type
     * @return the signature
     */
    public static TypeSignature of(TypeDescriptor type) {
        return new TypeSignature(type, List.of(), 0, false);
    }

    /**
     * Creates the signature of a parameterized type, such as {@code List<Person>}.
     *
     * @param type      the erased type
     * @param arguments the type arguments, in order
     * @return the signature
     */
    public static TypeSignature parameterized(TypeDescriptor type, List<TypeSignature> arguments) {
        return new TypeSignature(type, arguments, 0, false);
    }

    /**
     * Creates the signature of a primitive type or {@code void}.
     *
     * @param keyword the Java keyword, such as {@code long} or {@code void}
     * @return the signature, whose erased type is the wrapper
     * @throws IllegalArgumentException when the keyword is not a primitive type
     */
    public static TypeSignature primitive(String keyword) {
        String wrapper = PRIMITIVES.get(keyword);
        if (wrapper == null) {
            throw new IllegalArgumentException(keyword + " is not a primitive type");
        }
        return new TypeSignature(TypeDescriptor.of(wrapper), List.of(), 0, true);
    }

    /**
     * Creates the signature of an array whose component is this type.
     *
     * @return a signature with one more array dimension
     */
    public TypeSignature arrayOf() {
        return new TypeSignature(type, arguments, arrayDimensions + 1, primitive);
    }

    /**
     * Indicates whether the type is an array.
     *
     * @return {@code true} when there is at least one array dimension
     */
    public boolean isArray() {
        return arrayDimensions > 0;
    }

    /**
     * Indicates whether the type is a parameterized type, such as {@code List<Person>}.
     *
     * @return {@code true} when there are type arguments
     */
    public boolean isParameterized() {
        return !arguments.isEmpty();
    }

    /**
     * Indicates whether the type and, recursively, all its type arguments are known.
     *
     * @return {@code false} when any of them was created as unresolved
     */
    public boolean isResolved() {
        return type.isResolved() && arguments.stream().allMatch(TypeSignature::isResolved);
    }

    /**
     * Returns the type as written with simple names, for diagnostics, such as {@code Map<String, List<Person>>[]}.
     *
     * @return the readable type
     */
    public String displayName() {
        String base = primitive ? keyword() : type.simpleName();
        String generics = arguments.isEmpty() ? "" : arguments.stream().map(TypeSignature::displayName)
                .collect(Collectors.joining(", ", "<", ">"));
        return base + generics + "[]".repeat(arrayDimensions);
    }

    private String keyword() {
        return PRIMITIVES.entrySet().stream().filter(entry -> entry.getValue().equals(type.name()))
                .map(Map.Entry::getKey).findFirst().orElseThrow();
    }
}
