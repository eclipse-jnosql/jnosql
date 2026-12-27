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

import org.eclipse.jnosql.mapping.validator.model.AnnotationDeclaration;

import javax.lang.model.element.AnnotationMirror;
import javax.lang.model.element.AnnotationValue;
import javax.lang.model.element.Element;
import javax.lang.model.element.TypeElement;
import javax.lang.model.element.VariableElement;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.util.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * Reads the annotations of an element as {@link AnnotationDeclaration}s, by qualified name, so the processor needs
 * none of the annotation classes. The explicitly written values are kept, in the textual form the runtime reader
 * produces for the same declaration, and the repeatable containers are flattened into their annotations, in
 * declaration order. Internal implementation; not part of the supported API.
 */
final class DeclaredAnnotations {

    private static final String PROVIDER_QUERY = "org.eclipse.jnosql.mapping.ProviderQuery";

    private final Types types;

    DeclaredAnnotations(Types types) {
        this.types = types;
    }

    List<AnnotationDeclaration> of(Element element) {
        List<AnnotationDeclaration> declared = new ArrayList<>();
        for (AnnotationMirror mirror : element.getAnnotationMirrors()) {
            List<? extends AnnotationMirror> repeated = repeated(mirror);
            if (repeated.isEmpty()) {
                declared.add(declaration(mirror));
            } else {
                repeated.forEach(each -> declared.add(declaration(each)));
            }
        }
        return declared;
    }

    private static List<? extends AnnotationMirror> repeated(AnnotationMirror container) {
        TypeElement type = (TypeElement) container.getAnnotationType().asElement();
        if (!type.getSimpleName().contentEquals("List")) {
            return List.of();
        }
        return container.getElementValues().entrySet().stream()
                .filter(entry -> entry.getKey().getSimpleName().contentEquals("value"))
                .map(entry -> entry.getValue().getValue())
                .filter(List.class::isInstance)
                .flatMap(values -> ((List<?>) values).stream())
                .map(value -> ((AnnotationValue) value).getValue())
                .filter(AnnotationMirror.class::isInstance)
                .map(AnnotationMirror.class::cast)
                .toList();
    }

    private AnnotationDeclaration declaration(AnnotationMirror mirror) {
        TypeElement type = (TypeElement) mirror.getAnnotationType().asElement();
        Map<String, String> values = new TreeMap<>();
        mirror.getElementValues().forEach((key, value) -> values.put(key.getSimpleName().toString(), text(value.getValue())));
        boolean providerQuery = type.getAnnotationMirrors().stream().anyMatch(meta -> ((TypeElement) meta.getAnnotationType().asElement())
                .getQualifiedName().contentEquals(PROVIDER_QUERY));
        return new AnnotationDeclaration(type.getQualifiedName().toString(), values, providerQuery);
    }

    private String text(Object value) {
        if (value instanceof TypeMirror type) {
            return types.erasure(type) + ".class";
        }
        if (value instanceof VariableElement constant) {
            return constant.getSimpleName().toString();
        }
        if (value instanceof List<?> list) {
            return list.stream().map(item -> text(((AnnotationValue) item).getValue())).collect(Collectors.joining(", "));
        }
        return String.valueOf(value);
    }
}
