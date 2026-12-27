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
package org.eclipse.jnosql.mapping.validator.query;

import org.eclipse.jnosql.mapping.validator.model.TypeDescriptor;
import org.eclipse.jnosql.mapping.validator.model.TypeSignature;

import java.util.Objects;

/**
 * An operand of a query condition: a value of a known type, such as a literal or a bound parameter, or another
 * persistent attribute. It is independent of where the query comes from. Internal implementation; not part of the
 * supported API.
 *
 * @param type      the type of the value, or the declared type of the attribute; unresolved when it is not known
 * @param attribute whether the operand is another persistent attribute rather than a value
 * @param converted whether the operand is a converted attribute, so its stored type may differ from its Java type
 */
public record QueryOperand(TypeSignature type, boolean attribute, boolean converted) {

    /**
     * Creates the operand.
     *
     * @throws NullPointerException when {@code type} is {@code null}
     */
    public QueryOperand {
        Objects.requireNonNull(type, "type is required");
    }

    /**
     * Creates an operand that is a value.
     *
     * @param type the type of the value
     * @return the operand
     */
    public static QueryOperand value(TypeSignature type) {
        return new QueryOperand(type, false, false);
    }

    /**
     * Creates an operand that is another attribute of the same entity.
     *
     * @param resolution the resolution of the attribute; an attribute that was not found has an unresolved type
     * @return the operand
     * @throws NullPointerException when the resolution is {@code null}
     */
    public static QueryOperand attribute(AttributeResolution resolution) {
        Objects.requireNonNull(resolution, "resolution is required");
        TypeDescriptor type = resolution.found() ? resolution.type() : TypeDescriptor.unresolved(resolution.name());
        return new QueryOperand(TypeSignature.of(type), true, resolution.converted());
    }
}
