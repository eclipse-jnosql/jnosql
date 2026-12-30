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
package org.eclipse.jnosql.mapping.validator.inheritance;

import org.eclipse.jnosql.mapping.validator.model.InheritanceCatalog;
import org.eclipse.jnosql.mapping.validator.model.InheritanceNode;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Resolves the discriminator namespaces of the known hierarchies. Independent hierarchies never share a
 * namespace, even when they reuse the same discriminator value.
 * Internal implementation; not part of the supported API.
 */
final class DiscriminatorNamespaces {

    private DiscriminatorNamespaces() {
    }

    static List<DiscriminatorNamespace> of(InheritanceCatalog catalog) {
        Objects.requireNonNull(catalog, "catalog is required");
        return catalog.nodes().stream()
                .filter(node -> node.inheritance() && node.entity())
                .sorted(Comparator.comparing(InheritanceNode::qualifiedName))
                .map(root -> new DiscriminatorNamespace(root, columnOf(root), membersOf(catalog, root)))
                .toList();
    }

    private static String columnOf(InheritanceNode root) {
        return root.discriminatorColumn() != null ? root.discriminatorColumn()
                : DiscriminatorNamespace.DEFAULT_COLUMN;
    }

    private static List<InheritanceNode> membersOf(InheritanceCatalog catalog, InheritanceNode root) {
        return catalog.nodes().stream()
                .filter(InheritanceNode::entity)
                .filter(node -> node.equals(root) || root.qualifiedName().equals(node.superclassName()))
                .sorted(Comparator.comparing(InheritanceNode::qualifiedName))
                .toList();
    }
}
