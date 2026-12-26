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

import org.eclipse.jnosql.mapping.validator.model.TypeDescriptor;

import javax.lang.model.element.Element;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.PrimitiveType;
import javax.lang.model.type.TypeKind;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.util.Types;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Describes compiler types as {@link TypeDescriptor}s: erased, with primitives boxed and every supertype named.
 * An unresolved compiler type is described as unresolved so the rules defer.
 */
final class TypeDescriptors {

    private final Types types;

    TypeDescriptors(Types types) {
        this.types = types;
    }

    TypeDescriptor describe(TypeMirror mirror) {
        if (mirror.getKind() == TypeKind.ERROR) {
            return TypeDescriptor.unresolved(mirror.toString());
        }
        TypeMirror boxed = mirror.getKind().isPrimitive() ? types.boxedClass((PrimitiveType) mirror).asType()
                : mirror;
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
}
