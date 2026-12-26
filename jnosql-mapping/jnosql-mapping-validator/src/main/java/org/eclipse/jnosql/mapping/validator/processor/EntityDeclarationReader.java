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
package org.eclipse.jnosql.mapping.validator.processor;

import org.eclipse.jnosql.mapping.validator.model.AttributeDeclaration;
import org.eclipse.jnosql.mapping.validator.model.EntityDeclaration;
import org.eclipse.jnosql.mapping.validator.model.ParameterDeclaration;
import org.eclipse.jnosql.mapping.validator.model.TypeDescriptor;

import javax.lang.model.element.AnnotationMirror;
import javax.lang.model.element.AnnotationValue;
import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.TypeElement;
import javax.lang.model.element.VariableElement;
import javax.lang.model.type.TypeKind;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.util.ElementFilter;
import javax.lang.model.util.Types;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Adapts a compiler {@link TypeElement} to the {@link EntityDeclaration} read by the rules. The Jakarta NoSQL
 * annotations are matched by qualified name, so the processor does not need them on its own classpath.
 * Attribute discovery follows the mapping contract: only fields annotated with {@code @Id} or {@code @Column}
 * are mapped, and the fields of superclasses annotated with {@code @MappedSuperclass} or {@code @Inheritance}
 * are inherited.
 */
final class EntityDeclarationReader {

    private static final String ENTITY = "jakarta.nosql.Entity";
    private static final String MAPPED_SUPERCLASS = "jakarta.nosql.MappedSuperclass";
    private static final String EMBEDDABLE = "jakarta.nosql.Embeddable";
    private static final String INHERITANCE = "jakarta.nosql.Inheritance";
    private static final String ID = "jakarta.nosql.Id";
    private static final String COLUMN = "jakarta.nosql.Column";
    private static final String CONVERT = "jakarta.nosql.Convert";

    private final Types types;

    EntityDeclarationReader(Types types) {
        this.types = types;
    }

    EntityDeclaration read(TypeElement type) {
        ElementKind kind = type.getKind();
        boolean unsupported = kind == ElementKind.INTERFACE || kind == ElementKind.ANNOTATION_TYPE
                || kind == ElementKind.ENUM;
        return new EntityDeclaration(type.getQualifiedName().toString(), type.getSimpleName().toString(),
                describe(kind), has(type, ENTITY), has(type, MAPPED_SUPERCLASS), has(type, EMBEDDABLE),
                type.getModifiers().contains(Modifier.ABSTRACT), unsupported, attributes(type),
                constructorParameters(type));
    }

    private static String describe(ElementKind kind) {
        return switch (kind) {
            case INTERFACE -> "an interface";
            case ANNOTATION_TYPE -> "an annotation type";
            case ENUM -> "an enum";
            case RECORD -> "a record";
            default -> "a class";
        };
    }

    private List<AttributeDeclaration> attributes(TypeElement type) {
        List<AttributeDeclaration> attributes = new ArrayList<>();
        Optional<TypeElement> current = Optional.of(type);
        Set<String> visited = new LinkedHashSet<>();
        while (current.isPresent() && visited.add(current.get().getQualifiedName().toString())) {
            ElementFilter.fieldsIn(current.get().getEnclosedElements()).stream()
                    .filter(field -> !field.getModifiers().contains(Modifier.STATIC))
                    .filter(field -> has(field, ID) || has(field, COLUMN))
                    .map(this::attribute)
                    .forEach(attributes::add);
            current = mappedSuperclass(current.get());
        }
        return attributes;
    }

    private Optional<TypeElement> mappedSuperclass(TypeElement type) {
        TypeMirror superclass = type.getSuperclass();
        if (superclass.getKind() != TypeKind.DECLARED) {
            return Optional.empty();
        }
        return Optional.of((TypeElement) types.asElement(superclass))
                .filter(parent -> has(parent, MAPPED_SUPERCLASS) || has(parent, INHERITANCE));
    }

    private AttributeDeclaration attribute(VariableElement field) {
        String property = field.getSimpleName().toString();
        String name = value(field, ID).or(() -> value(field, COLUMN)).filter(text -> !text.isBlank())
                .orElse(property);
        return new AttributeDeclaration(property, name, describe(field.asType()), has(field, ID),
                has(field, CONVERT));
    }

    private List<ParameterDeclaration> constructorParameters(TypeElement type) {
        List<ExecutableElement> candidates = ElementFilter.constructorsIn(type.getEnclosedElements()).stream()
                .filter(constructor -> constructor.getParameters().stream().anyMatch(this::isMapped))
                .toList();
        if (candidates.size() != 1) {
            return List.of();
        }
        boolean record = type.getKind() == ElementKind.RECORD;
        return candidates.getFirst().getParameters().stream().filter(this::isMapped)
                .map(parameter -> parameter(parameter, record)).toList();
    }

    private boolean isMapped(VariableElement parameter) {
        return has(parameter, ID) || has(parameter, COLUMN);
    }

    private ParameterDeclaration parameter(VariableElement parameter, boolean record) {
        String fallback = record ? parameter.getSimpleName().toString() : "";
        String name = value(parameter, ID).or(() -> value(parameter, COLUMN)).filter(text -> !text.isBlank())
                .orElse(fallback);
        return new ParameterDeclaration(name, describe(parameter.asType()), has(parameter, ID),
                has(parameter, CONVERT));
    }

    private TypeDescriptor describe(TypeMirror mirror) {
        TypeMirror boxed = mirror.getKind().isPrimitive() ? types.boxedClass(
                (javax.lang.model.type.PrimitiveType) mirror).asType() : mirror;
        TypeMirror erased = types.erasure(boxed);
        Set<String> supertypes = new LinkedHashSet<>();
        collect(erased, supertypes);
        return new TypeDescriptor(nameOf(erased), supertypes);
    }

    private void collect(TypeMirror mirror, Set<String> names) {
        if (names.add(nameOf(mirror))) {
            types.directSupertypes(mirror).forEach(parent -> collect(types.erasure(parent), names));
        }
    }

    private String nameOf(TypeMirror mirror) {
        Element element = types.asElement(mirror);
        return element instanceof TypeElement type ? type.getQualifiedName().toString() : mirror.toString();
    }

    private static boolean has(Element element, String annotation) {
        return mirror(element, annotation).isPresent();
    }

    private static Optional<AnnotationMirror> mirror(Element element, String annotation) {
        return element.getAnnotationMirrors().stream()
                .map(AnnotationMirror.class::cast)
                .filter(candidate -> ((TypeElement) candidate.getAnnotationType().asElement())
                        .getQualifiedName().contentEquals(annotation))
                .findFirst();
    }

    private static Optional<String> value(Element element, String annotation) {
        return mirror(element, annotation).flatMap(found -> found.getElementValues().entrySet().stream()
                .filter(entry -> entry.getKey().getSimpleName().contentEquals("value"))
                .map(entry -> entry.getValue())
                .map(AnnotationValue::getValue)
                .map(Object::toString)
                .findFirst());
    }
}
