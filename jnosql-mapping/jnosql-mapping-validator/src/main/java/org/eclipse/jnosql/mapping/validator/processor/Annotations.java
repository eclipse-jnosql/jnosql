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

import javax.lang.model.element.AnnotationMirror;
import javax.lang.model.element.AnnotationValue;
import javax.lang.model.element.Element;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.util.Elements;
import java.util.Optional;

/**
 * Reads annotations by qualified name, so the processor does not need the Jakarta NoSQL classes at runtime.
 * Attribute values come from the compiler, with defaults applied.
 */
final class Annotations {

    static final String ENTITY = "jakarta.nosql.Entity";
    static final String MAPPED_SUPERCLASS = "jakarta.nosql.MappedSuperclass";
    static final String EMBEDDABLE = "jakarta.nosql.Embeddable";
    static final String INHERITANCE = "jakarta.nosql.Inheritance";
    static final String DISCRIMINATOR_VALUE = "jakarta.nosql.DiscriminatorValue";
    static final String DISCRIMINATOR_COLUMN = "jakarta.nosql.DiscriminatorColumn";
    static final String ID = "jakarta.nosql.Id";
    static final String COLUMN = "jakarta.nosql.Column";
    static final String CONVERT = "jakarta.nosql.Convert";
    static final String CONVERTER = "jakarta.nosql.Converter";

    private final Elements elements;

    Annotations(Elements elements) {
        this.elements = elements;
    }

    static boolean has(Element element, String annotation) {
        return mirror(element, annotation).isPresent();
    }

    static Optional<AnnotationMirror> mirror(Element element, String annotation) {
        return element.getAnnotationMirrors().stream()
                .map(AnnotationMirror.class::cast)
                .filter(candidate -> ((TypeElement) candidate.getAnnotationType().asElement())
                        .getQualifiedName().contentEquals(annotation))
                .findFirst();
    }

    Optional<Object> value(Element element, String annotation, String attribute) {
        return mirror(element, annotation).flatMap(found -> elements.getElementValuesWithDefaults(found)
                .entrySet().stream()
                .filter(entry -> entry.getKey().getSimpleName().contentEquals(attribute))
                .map(entry -> entry.getValue())
                .map(AnnotationValue::getValue)
                .findFirst());
    }

    String text(Element element, String annotation) {
        return value(element, annotation, "value").map(Object::toString).orElse("");
    }

    Optional<TypeMirror> type(Element element, String annotation) {
        return value(element, annotation, "value").filter(TypeMirror.class::isInstance)
                .map(TypeMirror.class::cast);
    }
}
