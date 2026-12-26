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
 * CNV-001: a converter must implement {@code jakarta.nosql.AttributeConverter}, and an auto-applied converter must
 * make its entity-side type determinable because it is selected by that type.
 */
final class ConverterContractRule implements ValidationRule<ConverterDeclaration> {

    static final String ID = "CNV-001";

    @Override
    public List<ValidationViolation> validate(ConverterDeclaration declaration) {
        if (!declaration.implementsContract()) {
            return List.of(ValidationViolation.of(ID, declaration.qualifiedName(),
                    "Converter " + declaration.simpleName() + " does not implement AttributeConverter.",
                    "Implement jakarta.nosql.AttributeConverter with its entity and database types."));
        }
        if (declaration.autoApply() && !declaration.entityType().isResolved()) {
            return List.of(ValidationViolation.of(ID, declaration.qualifiedName(),
                    "Converter " + declaration.simpleName() + " is auto-applied, but its entity-side type cannot"
                            + " be determined.",
                    "Declare the entity-side type argument of AttributeConverter, or disable autoApply."));
        }
        return List.of();
    }
}
