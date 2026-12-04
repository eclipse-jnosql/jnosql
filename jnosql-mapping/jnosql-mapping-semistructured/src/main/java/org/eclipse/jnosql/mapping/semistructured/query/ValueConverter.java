/*
 *  Copyright (c) 2025 Contributors to the Eclipse Foundation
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
package org.eclipse.jnosql.mapping.semistructured.query;

import org.eclipse.jnosql.communication.Value;
import org.eclipse.jnosql.mapping.core.Converters;
import org.eclipse.jnosql.mapping.metadata.FieldMetadata;

/**
 * Converts a literal compared with a stored attribute into the form written to the database. Only literals
 * are converted here: any other expression is handled by {@link RestrictionExpressionConverter}.
 */
enum ValueConverter {

    INSTANCE;

    /**
     * Applies the attribute converter of the field when there is one, otherwise reads the literal as the attribute type.
     */
    static Object literal(Object value, Class<?> attributeType, Converters converters, FieldMetadata fieldMetadata) {
        if (fieldMetadata != null && fieldMetadata.converter().isPresent()) {
            var attributeConverter = converters.get(fieldMetadata);
            return attributeConverter.convertToDatabaseColumn(value);
        }
        return Value.of(value).get(attributeType);
    }
}
