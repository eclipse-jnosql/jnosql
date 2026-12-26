/*
 *  Copyright (c) 2026 Contributors to the Eclipse Foundation
 *   All rights reserved. This program and the accompanying materials
 *  are made available under the terms of the Eclipse Public License 2.0
 * and Apache License v2.0 which accompanies this distribution.
 * The Eclipse Public License is available at https://www.eclipse.org/legal/epl-2.0
 * and the Apache License v2.0 is available at https://www.apache.org/licenses/LICENSE-2.0.
 * You may elect to redistribute this code under either of these licenses.
 *
 */
package org.eclipse.jnosql.communication.semistructured;

import org.eclipse.jnosql.communication.ParamValue;
import org.eclipse.jnosql.communication.TypeSupplier;
import org.eclipse.jnosql.communication.Value;
import org.eclipse.jnosql.communication.format.ParameterFormatter;
import org.eclipse.jnosql.communication.format.ReadableValue;

import java.util.Objects;

/**
 * A parameter captured at execution time. It delivers the bound value to the driver like any ordinary value, while
 * remembering the parameter name so that the readable form shows the name and never the value.
 */
final class BoundParameter implements Value, ReadableValue {

    private final String name;

    private final Value value;

    private BoundParameter(String name, Value value) {
        this.name = name;
        this.value = value;
    }

    static BoundParameter of(ParamValue parameter) {
        return new BoundParameter(parameter.getName(), Value.of(parameter.get()));
    }

    @Override
    public Object get() {
        return value.get();
    }

    @Override
    public <T> T get(Class<T> type) {
        return value.get(type);
    }

    @Override
    public <T> T get(TypeSupplier<T> supplier) {
        return value.get(supplier);
    }

    @Override
    public boolean isInstanceOf(Class<?> type) {
        return value.isInstanceOf(type);
    }

    @Override
    public boolean isNull() {
        return value.isNull();
    }

    @Override
    public String readable() {
        return ParameterFormatter.of(name);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        return o instanceof Value that && Objects.equals(value.get(), that.get());
    }

    @Override
    public int hashCode() {
        return value.hashCode();
    }

    @Override
    public String toString() {
        return readable();
    }
}
