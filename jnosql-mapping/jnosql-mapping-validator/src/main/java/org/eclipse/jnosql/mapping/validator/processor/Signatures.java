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

import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.TypeElement;
import java.util.stream.Collectors;

/**
 * The readable constructor signature, shared by the reader that states it and the reporter that locates it.
 */
final class Signatures {

    private Signatures() {
    }

    static String of(ExecutableElement constructor) {
        TypeElement owner = (TypeElement) constructor.getEnclosingElement();
        return owner.getSimpleName() + constructor.getParameters().stream()
                .map(parameter -> parameter.asType().toString().replaceAll("(?:[a-z_][\\w$]*\\.)+", ""))
                .collect(Collectors.joining(", ", "(", ")"));
    }
}
