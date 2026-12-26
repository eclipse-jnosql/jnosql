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

import org.eclipse.jnosql.mapping.validator.model.InheritanceNode;

import java.util.List;

/**
 * The discriminator namespace of one hierarchy root: the root and its direct entity subtypes, which the mapping
 * tells apart by the effective discriminator column and value.
 * Internal implementation; not part of the supported API.
 *
 * @param root    the type that declares the inheritance annotation
 * @param column  the effective discriminator column, read from the root as the mapping does
 * @param members the known entity types of the namespace, sorted by qualified name
 */
record DiscriminatorNamespace(InheritanceNode root, String column, List<InheritanceNode> members) {

    /**
     * The default column, as stated by the discriminator column contract.
     */
    static final String DEFAULT_COLUMN = "dtype";

    /**
     * Resolves the effective value of a member: the explicit value, otherwise the simple class name.
     */
    String valueOf(InheritanceNode member) {
        return member.discriminatorValue() != null ? member.discriminatorValue() : member.simpleName();
    }

    /**
     * Returns the members that can be instantiated, the only ones whose values must be unique.
     */
    List<InheritanceNode> concreteMembers() {
        return members.stream().filter(InheritanceNode::isConcreteEntity).toList();
    }
}
