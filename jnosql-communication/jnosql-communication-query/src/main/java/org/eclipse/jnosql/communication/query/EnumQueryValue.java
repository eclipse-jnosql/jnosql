/*
 *  Copyright (c) 2024 Contributors to the Eclipse Foundation
 *  All rights reserved. This program and the accompanying materials
 *  are made available under the terms of the Eclipse Public License 2.0
 *  and Apache License v2.0 which accompanies this distribution.
 *  The Eclipse Public License is available at https://www.eclipse.org/legal/epl-2.0
 *  and the Apache License v2.0 is available at https://www.apache.org/licenses/LICENSE-2.0.
 *  You may elect to redistribute this code under either of these licenses.
 *  Contributors:
 *  Otavio Santana
 */
package org.eclipse.jnosql.communication.query;

import org.eclipse.jnosql.communication.format.LiteralFormatter;


/**
 * Query value wrapper for enum values.
 *
 * @param value the enum value
 */
public record EnumQueryValue(Enum<?> value) implements QueryValue<Enum<?>> {

    @Override
    public Enum<?> get() {
        return value;
    }

    @Override
    public String toString() {
        return LiteralFormatter.format(value);
    }

    @Override
    public ValueType type() {
        return ValueType.ENUM;
    }

    /**
     * Creates an enum query value.
     *
     * @param value the enum value
     * @return the query value
     */
    public static EnumQueryValue of(Enum<?> value) {
        return new EnumQueryValue(value);
    }

}