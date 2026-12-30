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
import java.util.Objects;

/**
 * The hierarchy types known to a compilation, the context of the rules that compare the types of one hierarchy.
 * It only holds what has been seen so far: types that are compiled elsewhere or generated later are not part of
 * it, so a rule can only judge the known members. Internal implementation; not part of the supported API.
 *
 * @param nodes        the known types, with their inheritance facts
 * @param declarations the known entity declarations, which provide the effective attributes of each type
 */
public record InheritanceCatalog(List<InheritanceNode> nodes, List<EntityDeclaration> declarations) {

    /**
     * Creates the catalog.
     *
     * @throws NullPointerException when a list is {@code null}
     */
    public InheritanceCatalog {
        nodes = List.copyOf(Objects.requireNonNull(nodes, "nodes is required"));
        declarations = List.copyOf(Objects.requireNonNull(declarations, "declarations is required"));
    }
}
