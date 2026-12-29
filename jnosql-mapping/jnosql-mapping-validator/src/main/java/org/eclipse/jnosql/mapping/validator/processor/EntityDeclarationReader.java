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
import org.eclipse.jnosql.mapping.validator.model.ConstructorDeclaration;
import org.eclipse.jnosql.mapping.validator.model.ConverterReference;
import org.eclipse.jnosql.mapping.validator.model.Embedding;
import org.eclipse.jnosql.mapping.validator.model.EntityDeclaration;
import org.eclipse.jnosql.mapping.validator.model.EntityNames;
import org.eclipse.jnosql.mapping.validator.model.ParameterDeclaration;
import org.eclipse.jnosql.mapping.validator.model.StaticMember;
import org.eclipse.jnosql.mapping.validator.model.TypeDescriptor;

import javax.lang.model.element.ElementKind;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.TypeElement;
import javax.lang.model.element.VariableElement;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.TypeKind;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.util.ElementFilter;
import javax.lang.model.util.Types;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.eclipse.jnosql.mapping.validator.processor.Annotations.COLUMN;
import static org.eclipse.jnosql.mapping.validator.processor.Annotations.CONVERT;
import static org.eclipse.jnosql.mapping.validator.processor.Annotations.EMBEDDABLE;
import static org.eclipse.jnosql.mapping.validator.processor.Annotations.ENTITY;
import static org.eclipse.jnosql.mapping.validator.processor.Annotations.ID;
import static org.eclipse.jnosql.mapping.validator.processor.Annotations.INHERITANCE;
import static org.eclipse.jnosql.mapping.validator.processor.Annotations.MAPPED_SUPERCLASS;
import static org.eclipse.jnosql.mapping.validator.processor.Annotations.has;

/**
 * Adapts a {@link TypeElement} to the {@link EntityDeclaration} the rules validate, using only the standard
 * compiler model. It only extracts facts: constructor selection, binding and compatibility decisions belong to the
 * rules, apart from the type information that only the compiler can resolve.
 */
final class EntityDeclarationReader {

    private final Types types;
    private final Annotations annotations;
    private final TypeDescriptors descriptors;
    private final ConverterReader converters;

    EntityDeclarationReader(Types types, Annotations annotations, TypeDescriptors descriptors,
                            ConverterReader converters) {
        this.types = types;
        this.annotations = annotations;
        this.descriptors = descriptors;
        this.converters = converters;
    }

    EntityDeclaration read(TypeElement type) {
        ElementKind kind = type.getKind();
        boolean unsupported = kind == ElementKind.INTERFACE || kind == ElementKind.ANNOTATION_TYPE
                || kind == ElementKind.ENUM;
        List<TypeElement> hierarchy = hierarchy(type);
        boolean record = kind == ElementKind.RECORD;
        return new EntityDeclaration(type.getQualifiedName().toString(), type.getSimpleName().toString(),
                describe(kind), has(type, ENTITY), has(type, MAPPED_SUPERCLASS), has(type, EMBEDDABLE),
                type.getModifiers().contains(Modifier.ABSTRACT), unsupported, ConverterReader.isInner(type), record,
                attributes(hierarchy), staticMembers(hierarchy), constructors(type, record), names(type));
    }

    private EntityNames names(TypeElement type) {
        String simple = type.getSimpleName().toString();
        boolean inheritedName = !has(type, INHERITANCE) && type.getSuperclass() instanceof DeclaredType parent
                && has(parent.asElement(), INHERITANCE);
        return new EntityNames(entityText(type, "name", simple), entityText(type, "value", simple), !inheritedName);
    }

    private String entityText(TypeElement type, String attribute, String fallback) {
        return annotations.value(type, ENTITY, attribute).map(Object::toString).filter(text -> !text.isBlank())
                .orElse(fallback);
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

    private List<TypeElement> hierarchy(TypeElement type) {
        List<TypeElement> hierarchy = new ArrayList<>();
        Set<String> visited = new LinkedHashSet<>();
        Optional<TypeElement> current = Optional.of(type);
        while (current.isPresent() && visited.add(current.get().getQualifiedName().toString())) {
            hierarchy.add(current.get());
            current = mappedSuperclass(current.get());
        }
        return hierarchy;
    }

    private Optional<TypeElement> mappedSuperclass(TypeElement type) {
        TypeMirror superclass = type.getSuperclass();
        if (superclass.getKind() != TypeKind.DECLARED) {
            return Optional.empty();
        }
        return Optional.of((TypeElement) types.asElement(superclass))
                .filter(parent -> has(parent, MAPPED_SUPERCLASS) || has(parent, INHERITANCE));
    }

    private List<AttributeDeclaration> attributes(List<TypeElement> hierarchy) {
        return hierarchy.stream().flatMap(type -> ElementFilter.fieldsIn(type.getEnclosedElements()).stream())
                .filter(field -> !field.getModifiers().contains(Modifier.STATIC))
                .filter(field -> has(field, ID) || has(field, COLUMN))
                .map(field -> attribute(field, hierarchy.getFirst()))
                .toList();
    }

    private List<StaticMember> staticMembers(List<TypeElement> hierarchy) {
        return hierarchy.stream().flatMap(type -> ElementFilter.fieldsIn(type.getEnclosedElements()).stream())
                .filter(field -> field.getModifiers().contains(Modifier.STATIC))
                .filter(field -> has(field, ID) || has(field, COLUMN) || has(field, CONVERT))
                .map(field -> new StaticMember(field.getSimpleName().toString(), has(field, ID) || has(field, COLUMN),
                        has(field, CONVERT)))
                .toList();
    }

    private AttributeDeclaration attribute(VariableElement field, TypeElement owner) {
        String property = field.getSimpleName().toString();
        String idName = annotations.text(field, ID);
        String columnName = annotations.text(field, COLUMN);
        String name = has(field, ID) ? or(idName, property) : or(columnName, property);
        ConverterReference converter = annotations.type(field, CONVERT)
                .filter(mirror -> mirror.getKind() == TypeKind.DECLARED)
                .map(mirror -> converters.reference(memberType(owner, field), mirror)).orElse(null);
        return new AttributeDeclaration(property, name, descriptors.describe(memberType(owner, field)), has(field, ID),
                idName, columnName, converter, embedding(field).map(this::embedding).orElse(null));
    }

    /**
     * Returns the embeddable types of the mapped fields of the hierarchy, so that they can be resolved by owners.
     */
    List<TypeElement> embeddedTypes(TypeElement type) {
        return hierarchy(type).stream().flatMap(parent -> ElementFilter.fieldsIn(parent.getEnclosedElements()).stream())
                .filter(field -> !field.getModifiers().contains(Modifier.STATIC))
                .filter(field -> has(field, ID) || has(field, COLUMN))
                .flatMap(field -> embedding(field).stream())
                .toList();
    }

    /**
     * Indicates whether a mapped field has a type the compiler cannot resolve yet, such as one generated later.
     */
    boolean hasUnresolvedFieldTypes(TypeElement type) {
        return hierarchy(type).stream().flatMap(parent -> ElementFilter.fieldsIn(parent.getEnclosedElements()).stream())
                .filter(field -> !field.getModifiers().contains(Modifier.STATIC))
                .filter(field -> has(field, ID) || has(field, COLUMN))
                .anyMatch(field -> field.asType().getKind() == TypeKind.ERROR);
    }

    private Embedding embedding(TypeElement embeddable) {
        return new Embedding(embeddable.getQualifiedName().toString(),
                "GROUPING".equals(annotations.text(embeddable, EMBEDDABLE)));
    }

    private Optional<TypeElement> embedding(VariableElement field) {
        if (has(field, CONVERT) || field.asType().getKind() != TypeKind.DECLARED) {
            return Optional.empty();
        }
        return Optional.ofNullable(types.asElement(field.asType())).filter(TypeElement.class::isInstance)
                .map(TypeElement.class::cast)
                .filter(target -> has(target, EMBEDDABLE) && !has(target, ENTITY));
    }

    private TypeMirror memberType(TypeElement owner, VariableElement field) {
        return owner.asType() instanceof DeclaredType declared ? types.asMemberOf(declared, field) : field.asType();
    }

    private static String or(String value, String fallback) {
        return value.isBlank() ? fallback : value;
    }

    private List<ConstructorDeclaration> constructors(TypeElement type, boolean record) {
        return ElementFilter.constructorsIn(type.getEnclosedElements()).stream()
                .map(constructor -> new ConstructorDeclaration(Signatures.of(constructor),
                        parameters(constructor, record)))
                .toList();
    }

    private List<ParameterDeclaration> parameters(ExecutableElement constructor, boolean record) {
        return constructor.getParameters().stream().map(parameter -> parameter(parameter, record)).toList();
    }

    private ParameterDeclaration parameter(VariableElement parameter, boolean record) {
        boolean mapped = has(parameter, ID) || has(parameter, COLUMN);
        String javaName = parameter.getSimpleName().toString();
        String stated = has(parameter, ID) ? annotations.text(parameter, ID) : annotations.text(parameter, COLUMN);
        String name = mapped ? or(stated, record ? javaName : "") : "";
        TypeDescriptor type = descriptors.describe(parameter.asType());
        return new ParameterDeclaration(javaName, name, type, has(parameter, ID), mapped, has(parameter, CONVERT));
    }
}
