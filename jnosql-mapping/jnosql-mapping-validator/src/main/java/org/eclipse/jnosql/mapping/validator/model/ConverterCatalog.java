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
package org.eclipse.jnosql.mapping.validator.model;

import java.util.List;

/**
 * The auto-applied converters known to a compilation, the context of the rules that compare converters with each
 * other. Internal implementation; not part of the supported API.
 *
 * @param autoApplied the converters declared with {@code autoApply = true}
 */
public record ConverterCatalog(List<ConverterDeclaration> autoApplied) {

    /**
     * Creates the catalog.
     *
     * @throws NullPointerException when {@code autoApplied} is {@code null}
     */
    public ConverterCatalog {
        autoApplied = List.copyOf(autoApplied);
    }
}
