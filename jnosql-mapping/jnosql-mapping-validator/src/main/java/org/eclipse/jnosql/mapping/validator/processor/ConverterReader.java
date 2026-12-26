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

import org.eclipse.jnosql.mapping.validator.model.Compatibility;
import org.eclipse.jnosql.mapping.validator.model.ConverterDeclaration;
import org.eclipse.jnosql.mapping.validator.model.ConverterReference;
import org.eclipse.jnosql.mapping.validator.model.TypeDescriptor;

import javax.lang.model.element.ElementKind;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.NestingKind;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.TypeKind;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.util.Types;
import java.util.List;
import java.util.Optional;

/**
 * Adapts converter classes to the validation model. The effective entity-side and database-side types come from
 * the compiler supertype substitution, so inherited and generic converters are resolved without reflection or
 * class loading, and a converter is never instantiated.
 */
final class ConverterReader {

    private static final String CONTRACT = "jakarta.nosql.AttributeConverter";

    private final Types types;
    private final Annotations annotations;
    private final TypeDescriptors descriptors;

    ConverterReader(Types types, Annotations annotations, TypeDescriptors descriptors) {
        this.types = types;
        this.annotations = annotations;
        this.descriptors = descriptors;
    }

    ConverterDeclaration read(TypeElement converter) {
        Optional<DeclaredType> contract = contract(converter.asType());
        List<? extends TypeMirror> arguments = contract.map(DeclaredType::getTypeArguments).orElse(List.of());
        boolean autoApply = annotations.value(converter, Annotations.CONVERTER, "autoApply")
                .map(Boolean.TRUE::equals).orElse(false);
        return new ConverterDeclaration(converter.getQualifiedName().toString(),
                converter.getSimpleName().toString(), contract.isPresent(), argument(arguments, 0),
                argument(arguments, 1), autoApply, isInner(converter), converter.getKind() == ElementKind.ENUM);
    }

    ConverterReference reference(TypeMirror attributeType, TypeMirror converterType) {
        TypeElement converter = (TypeElement) types.asElement(converterType);
        List<? extends TypeMirror> arguments = contract(converterType).map(DeclaredType::getTypeArguments)
                .orElse(List.of());
        TypeDescriptor entityType = argument(arguments, 0);
        Compatibility compatibility = !entityType.isResolved() || arguments.isEmpty() ? Compatibility.UNKNOWN
                : compatibility(attributeType, arguments.getFirst());
        return new ConverterReference(converter.getQualifiedName().toString(),
                converter.getSimpleName().toString(), entityType, compatibility);
    }

    static boolean isInner(TypeElement type) {
        return type.getNestingKind() == NestingKind.MEMBER && !type.getModifiers().contains(Modifier.STATIC);
    }

    private Compatibility compatibility(TypeMirror attributeType, TypeMirror converterEntityType) {
        if (!isDetermined(attributeType) || !isDetermined(converterEntityType)) {
            return Compatibility.UNKNOWN;
        }
        boolean assignable = types.isAssignable(attributeType, converterEntityType)
                || types.isAssignable(converterEntityType, attributeType);
        return assignable ? Compatibility.COMPATIBLE : Compatibility.INCOMPATIBLE;
    }

    private TypeDescriptor argument(List<? extends TypeMirror> arguments, int index) {
        if (arguments.size() <= index || !isDetermined(arguments.get(index))) {
            return TypeDescriptor.unresolved("?");
        }
        return descriptors.describe(arguments.get(index));
    }

    private static boolean isDetermined(TypeMirror mirror) {
        return switch (mirror.getKind()) {
            case DECLARED -> ((DeclaredType) mirror).getTypeArguments().stream()
                    .allMatch(ConverterReader::isDetermined);
            case ARRAY -> isDetermined(((javax.lang.model.type.ArrayType) mirror).getComponentType());
            default -> mirror.getKind().isPrimitive();
        };
    }

    private Optional<DeclaredType> contract(TypeMirror type) {
        if (type.getKind() != TypeKind.DECLARED) {
            return Optional.empty();
        }
        if (((TypeElement) types.asElement(type)).getQualifiedName().contentEquals(CONTRACT)) {
            return Optional.of((DeclaredType) type);
        }
        return types.directSupertypes(type).stream().map(this::contract).flatMap(Optional::stream).findFirst();
    }
}
