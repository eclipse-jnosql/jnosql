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
package org.eclipse.jnosql.mapping.validator.converter;

import org.eclipse.jnosql.mapping.validator.diagnostic.ValidationViolation;
import org.eclipse.jnosql.mapping.validator.engine.ValidationRule;
import org.eclipse.jnosql.mapping.validator.model.ConverterDeclaration;

import java.util.List;

/**
 * CNV-006: a converter is obtained as a CDI bean or constructed by the mapping. Only declarations that neither can
 * provide are reported: non-static inner classes and enums. Visibility and constructor shape are never
 * reported, because a CDI-managed converter needs no public no-argument constructor and the runtime resolution
 * is unknown at compile time.
 */
final class UnusableConverterRule implements ValidationRule<ConverterDeclaration> {

    static final String ID = "CNV-006";

    @Override
    public List<ValidationViolation> validate(ConverterDeclaration declaration) {
        if (!declaration.innerClass() && !declaration.enumType()) {
            return List.of();
        }
        String kind = declaration.enumType() ? "an enum" : "a non-static inner class";
        return List.of(ValidationViolation.of(ID, declaration.qualifiedName(),
                "Converter " + declaration.simpleName() + " is " + kind + ", so it can neither be managed nor"
                        + " constructed.",
                "Declare the converter as a static or top-level class."));
    }
}
