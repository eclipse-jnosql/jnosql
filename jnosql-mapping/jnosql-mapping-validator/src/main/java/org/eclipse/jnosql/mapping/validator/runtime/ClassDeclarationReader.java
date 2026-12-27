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
package org.eclipse.jnosql.mapping.validator.runtime;

import jakarta.nosql.AttributeConverter;
import jakarta.nosql.Column;
import jakarta.nosql.Convert;
import jakarta.nosql.Converter;
import jakarta.nosql.DiscriminatorColumn;
import jakarta.nosql.DiscriminatorValue;
import jakarta.nosql.Embeddable;
import jakarta.nosql.Entity;
import jakarta.nosql.Id;
import jakarta.nosql.Inheritance;
import jakarta.nosql.MappedSuperclass;
import org.eclipse.jnosql.mapping.validator.model.AttributeDeclaration;
import org.eclipse.jnosql.mapping.validator.model.Compatibility;
import org.eclipse.jnosql.mapping.validator.model.ConstructorDeclaration;
import org.eclipse.jnosql.mapping.validator.model.ConverterDeclaration;
import org.eclipse.jnosql.mapping.validator.model.ConverterReference;
import org.eclipse.jnosql.mapping.validator.model.Embedding;
import org.eclipse.jnosql.mapping.validator.model.EntityDeclaration;
import org.eclipse.jnosql.mapping.validator.model.InheritanceNode;
import org.eclipse.jnosql.mapping.validator.model.ParameterDeclaration;
import org.eclipse.jnosql.mapping.validator.model.StaticMember;
import org.eclipse.jnosql.mapping.validator.model.TypeDescriptor;

import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import java.lang.reflect.GenericArrayType;
import java.lang.reflect.Modifier;
import java.lang.reflect.Parameter;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Adapts a loaded {@link Class} to the declarations the rules validate, using only {@code java.lang.reflect} and the
 * Jakarta NoSQL annotations. It is independent of the mapping metadata implementations. It only extracts facts, the
 * same ones the compile-time processor extracts, and defers on any type it cannot fully resolve.
 */
final class ClassDeclarationReader {

    EntityDeclaration read(Class<?> type) {
        boolean unsupported = type.isInterface() || type.isAnnotation() || type.isEnum();
        List<Class<?>> hierarchy = hierarchy(type);
        return new EntityDeclaration(nameOf(type), type.getSimpleName(), describe(type),
                type.isAnnotationPresent(Entity.class), type.isAnnotationPresent(MappedSuperclass.class),
                type.isAnnotationPresent(Embeddable.class), Modifier.isAbstract(type.getModifiers()), unsupported,
                isInner(type), type.isRecord(), attributes(hierarchy), staticMembers(hierarchy), constructors(type));
    }

    InheritanceNode node(Class<?> type) {
        String superclass = superclass(type).map(ClassDeclarationReader::nameOf).orElse(null);
        DiscriminatorValue value = type.getAnnotation(DiscriminatorValue.class);
        DiscriminatorColumn column = type.getAnnotation(DiscriminatorColumn.class);
        return new InheritanceNode(nameOf(type), type.getSimpleName(), superclass,
                type.isAnnotationPresent(Entity.class), Modifier.isAbstract(type.getModifiers()),
                type.isAnnotationPresent(Inheritance.class), value == null ? null : value.value(),
                column == null ? null : column.value());
    }

    Optional<Class<?>> superclass(Class<?> type) {
        return Optional.<Class<?>>ofNullable(type.getSuperclass()).filter(ClassDeclarationReader::isMapped);
    }

    List<Class<?>> embeddedTypes(Class<?> type) {
        return mappedFields(hierarchy(type)).map(Field::getType).filter(ClassDeclarationReader::isEmbeddable)
                .toList();
    }

    List<Class<?>> converterTypes(Class<?> type) {
        return Stream.concat(mappedFields(hierarchy(type)), staticFields(hierarchy(type)))
                .filter(field -> field.isAnnotationPresent(Convert.class))
                .<Class<?>>map(field -> field.getAnnotation(Convert.class).value()).toList();
    }

    ConverterDeclaration converter(Class<?> type) {
        Optional<Type[]> arguments = contract(type);
        Converter annotation = type.getAnnotation(Converter.class);
        return new ConverterDeclaration(nameOf(type), type.getSimpleName(), contractImplemented(type),
                argument(arguments, 0), argument(arguments, 1), annotation != null && annotation.autoApply(),
                isInner(type), type.isEnum());
    }

    private ConverterReference reference(Type attributeType, Class<?> converter) {
        Optional<Type[]> arguments = contract(converter);
        TypeDescriptor entityType = argument(arguments, 0);
        Compatibility compatibility = entityType.isResolved()
                ? compatibility(attributeType, arguments.orElseThrow()[0]) : Compatibility.UNKNOWN;
        return new ConverterReference(nameOf(converter), converter.getSimpleName(), entityType, compatibility);
    }

    private static Compatibility compatibility(Type attributeType, Type converterInput) {
        if (!isDetermined(attributeType) || !isDetermined(converterInput)) {
            return Compatibility.UNKNOWN;
        }
        return boxed(raw(converterInput)).isAssignableFrom(boxed(raw(attributeType))) ? Compatibility.COMPATIBLE
                : Compatibility.INCOMPATIBLE;
    }

    private List<AttributeDeclaration> attributes(List<Class<?>> hierarchy) {
        return mappedFields(hierarchy).map(field -> attribute(field)).toList();
    }

    private List<StaticMember> staticMembers(List<Class<?>> hierarchy) {
        return staticFields(hierarchy)
                .filter(field -> mapped(field) || field.isAnnotationPresent(Convert.class))
                .map(field -> new StaticMember(field.getName(), mapped(field), field.isAnnotationPresent(Convert.class)))
                .toList();
    }

    private AttributeDeclaration attribute(Field field) {
        Id id = field.getAnnotation(Id.class);
        Column column = field.getAnnotation(Column.class);
        String idName = id == null ? "" : id.value();
        String columnName = column == null ? "" : column.value();
        String name = id != null ? or(idName, field.getName()) : or(columnName, field.getName());
        Convert convert = field.getAnnotation(Convert.class);
        ConverterReference converter = convert == null ? null : reference(field.getGenericType(), convert.value());
        return new AttributeDeclaration(field.getName(), name, describe(field.getGenericType()), id != null, idName,
                columnName, converter, embedding(field));
    }

    private static Embedding embedding(Field field) {
        if (field.isAnnotationPresent(Convert.class) || !isEmbeddable(field.getType())) {
            return null;
        }
        Embeddable embeddable = field.getType().getAnnotation(Embeddable.class);
        return new Embedding(nameOf(field.getType()), embeddable.value() == Embeddable.EmbeddableType.GROUPING);
    }

    private List<ConstructorDeclaration> constructors(Class<?> type) {
        return Arrays.stream(type.getDeclaredConstructors())
                .map(constructor -> new ConstructorDeclaration(signature(type, constructor.getParameters()),
                        parameters(constructor.getParameters(), type.isRecord())))
                .toList();
    }

    private List<ParameterDeclaration> parameters(Parameter[] parameters, boolean record) {
        return Arrays.stream(parameters).map(parameter -> parameter(parameter, record)).toList();
    }

    private ParameterDeclaration parameter(Parameter parameter, boolean record) {
        Id id = parameter.getAnnotation(Id.class);
        Column column = parameter.getAnnotation(Column.class);
        boolean mapped = id != null || column != null;
        String stated = id != null ? id.value() : column == null ? "" : column.value();
        String name = mapped ? or(stated, record ? parameter.getName() : "") : "";
        return new ParameterDeclaration(parameter.getName(), name, describe(parameter.getParameterizedType()),
                id != null, mapped, parameter.isAnnotationPresent(Convert.class));
    }

    private static String signature(Class<?> type, Parameter[] parameters) {
        return type.getSimpleName() + Arrays.stream(parameters)
                .map(parameter -> parameter.getParameterizedType().getTypeName().replaceAll("(?:[a-z_][\\w$]*\\.)+", ""))
                .collect(Collectors.joining(", ", "(", ")"));
    }

    private Stream<Field> mappedFields(List<Class<?>> hierarchy) {
        return hierarchy.stream().flatMap(type -> Arrays.stream(type.getDeclaredFields()))
                .filter(field -> !Modifier.isStatic(field.getModifiers()) && !field.isSynthetic())
                .filter(ClassDeclarationReader::mapped);
    }

    private Stream<Field> staticFields(List<Class<?>> hierarchy) {
        return hierarchy.stream().flatMap(type -> Arrays.stream(type.getDeclaredFields()))
                .filter(field -> Modifier.isStatic(field.getModifiers()) && !field.isSynthetic());
    }

    private List<Class<?>> hierarchy(Class<?> type) {
        List<Class<?>> hierarchy = new ArrayList<>();
        Optional<Class<?>> current = Optional.of(type);
        while (current.isPresent() && !hierarchy.contains(current.get())) {
            hierarchy.add(current.get());
            current = superclass(current.get()).filter(parent -> !parent.isAnnotationPresent(Entity.class)
                    || parent.isAnnotationPresent(MappedSuperclass.class) || parent.isAnnotationPresent(Inheritance.class));
        }
        return hierarchy;
    }

    private static boolean isMapped(Class<?> type) {
        return type.isAnnotationPresent(Entity.class) || type.isAnnotationPresent(MappedSuperclass.class)
                || type.isAnnotationPresent(Inheritance.class);
    }

    private static boolean isEmbeddable(Class<?> type) {
        return type.isAnnotationPresent(Embeddable.class) && !type.isAnnotationPresent(Entity.class);
    }

    private static boolean mapped(Field field) {
        return field.isAnnotationPresent(Id.class) || field.isAnnotationPresent(Column.class);
    }

    private static boolean isInner(Class<?> type) {
        return type.isMemberClass() && !Modifier.isStatic(type.getModifiers());
    }

    private static String describe(Class<?> type) {
        if (type.isInterface()) {
            return "an interface";
        }
        if (type.isAnnotation()) {
            return "an annotation type";
        }
        if (type.isEnum()) {
            return "an enum";
        }
        return type.isRecord() ? "a record" : "a class";
    }

    private static String nameOf(Class<?> type) {
        return type.getCanonicalName() == null ? type.getName() : type.getCanonicalName();
    }

    private static String or(String value, String fallback) {
        return value.isBlank() ? fallback : value;
    }

    private TypeDescriptor describe(Type type) {
        if (!isDetermined(type)) {
            return TypeDescriptor.unresolved(type.getTypeName());
        }
        Class<?> raw = boxed(raw(type));
        Set<String> supertypes = new LinkedHashSet<>();
        collect(raw, supertypes);
        return new TypeDescriptor(nameOf(raw), supertypes);
    }

    private void collect(Class<?> type, Set<String> names) {
        if (type == null || !names.add(nameOf(type))) {
            return;
        }
        collect(type.getSuperclass(), names);
        Arrays.stream(type.getInterfaces()).forEach(parent -> collect(parent, names));
    }

    private TypeDescriptor argument(Optional<Type[]> arguments, int index) {
        return arguments.filter(found -> found.length > index && isDetermined(found[index]))
                .map(found -> describe(found[index])).orElseGet(() -> TypeDescriptor.unresolved("?"));
    }

    private static boolean contractImplemented(Class<?> type) {
        return AttributeConverter.class.isAssignableFrom(type);
    }

    private static Optional<Type[]> contract(Class<?> type) {
        if (type == null || !AttributeConverter.class.isAssignableFrom(type)) {
            return Optional.empty();
        }
        return Stream.concat(Arrays.stream(type.getGenericInterfaces()), Stream.ofNullable(type.getGenericSuperclass()))
                .map(ClassDeclarationReader::contract).flatMap(Optional::stream).findFirst();
    }

    private static Optional<Type[]> contract(Type type) {
        if (type instanceof ParameterizedType parameterized && parameterized.getRawType() == AttributeConverter.class) {
            return Optional.of(parameterized.getActualTypeArguments());
        }
        return contract(type instanceof ParameterizedType parameterized ? (Class<?>) parameterized.getRawType()
                : type instanceof Class<?> raw ? raw : null);
    }

    private static boolean isDetermined(Type type) {
        if (type instanceof Class<?>) {
            return true;
        }
        if (type instanceof ParameterizedType parameterized) {
            return Arrays.stream(parameterized.getActualTypeArguments()).allMatch(ClassDeclarationReader::isDetermined);
        }
        return type instanceof GenericArrayType array && isDetermined(array.getGenericComponentType());
    }

    private static Class<?> raw(Type type) {
        if (type instanceof ParameterizedType parameterized) {
            return (Class<?>) parameterized.getRawType();
        }
        if (type instanceof GenericArrayType array) {
            return raw(array.getGenericComponentType()).arrayType();
        }
        return (Class<?>) type;
    }

    private static Class<?> boxed(Class<?> type) {
        return type.isPrimitive() ? MethodType.methodType(type).wrap().returnType() : type;
    }
}
