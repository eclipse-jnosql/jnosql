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

import org.eclipse.jnosql.mapping.validator.model.InheritanceNode;

import javax.lang.model.element.Modifier;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.TypeKind;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.util.Types;
import java.util.Optional;

import static org.eclipse.jnosql.mapping.validator.processor.Annotations.DISCRIMINATOR_COLUMN;
import static org.eclipse.jnosql.mapping.validator.processor.Annotations.DISCRIMINATOR_VALUE;
import static org.eclipse.jnosql.mapping.validator.processor.Annotations.ENTITY;
import static org.eclipse.jnosql.mapping.validator.processor.Annotations.INHERITANCE;
import static org.eclipse.jnosql.mapping.validator.processor.Annotations.MAPPED_SUPERCLASS;
import static org.eclipse.jnosql.mapping.validator.processor.Annotations.has;

/**
 * Adapts a {@link TypeElement} to the {@link InheritanceNode} the inheritance rules validate. It only extracts the
 * declared facts, so the defaults of the discriminator are resolved by the rules and not by the compiler adapter.
 */
final class InheritanceNodeReader {

    private final Types types;
    private final Annotations annotations;

    InheritanceNodeReader(Types types, Annotations annotations) {
        this.types = types;
        this.annotations = annotations;
    }

    InheritanceNode read(TypeElement type) {
        String superclass = superclass(type).map(parent -> parent.getQualifiedName().toString()).orElse(null);
        String value = has(type, DISCRIMINATOR_VALUE) ? annotations.text(type, DISCRIMINATOR_VALUE) : null;
        String column = has(type, DISCRIMINATOR_COLUMN) ? annotations.text(type, DISCRIMINATOR_COLUMN) : null;
        return new InheritanceNode(type.getQualifiedName().toString(), type.getSimpleName().toString(), superclass,
                has(type, ENTITY), type.getModifiers().contains(Modifier.ABSTRACT), has(type, INHERITANCE), value,
                column);
    }

    /**
     * Returns the direct superclass when it is a mapped type, the only superclasses that take part in a hierarchy.
     */
    Optional<TypeElement> superclass(TypeElement type) {
        TypeMirror superclass = type.getSuperclass();
        if (superclass.getKind() != TypeKind.DECLARED) {
            return Optional.empty();
        }
        return Optional.of((TypeElement) types.asElement(superclass)).filter(parent -> has(parent, ENTITY)
                || has(parent, MAPPED_SUPERCLASS) || has(parent, INHERITANCE));
    }
}
