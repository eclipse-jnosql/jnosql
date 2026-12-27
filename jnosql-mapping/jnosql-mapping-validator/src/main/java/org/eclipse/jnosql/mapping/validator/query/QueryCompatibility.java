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

/**
 * The outcome of a semantic check of a query. {@link #UNDETERMINED} is used when the declared types do not allow a
 * conclusion, for example when a type is unresolved, converted or generic, so the rules defer instead of reporting a
 * speculative violation. Internal implementation; not part of the supported API.
 */
public enum QueryCompatibility {
    /** The operation and the operands are valid for the attribute. */
    COMPATIBLE,
    /** The attribute and the operands are known and cannot be used together. */
    INCOMPATIBLE,
    /** Nothing can be concluded from the available metadata. */
    UNDETERMINED
}
