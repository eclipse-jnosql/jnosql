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
package org.eclipse.jnosql.mapping.validator.attribute;

import java.util.List;
import java.util.Objects;

/**
 * One effective persistent path of an owner, which keeps the logical Java path apart from the storage name and the
 * storage namespace it occupies. It is independent of the compiler and of any query language.
 * Internal implementation; not part of the supported API.
 *
 * @param logicalPath the Java property path from the owner, such as {@code address.city}
 * @param storageName the effective mapped name within the namespace; a group occupies its own name
 * @param namespace   the names of the groups that enclose the path, empty for the owner namespace
 * @param flattened   whether the path reaches its namespace through a flat embedded attribute
 * @param group       whether the path is the name of a group rather than a persistent value
 */
public record PersistentPath(String logicalPath, String storageName, List<String> namespace, boolean flattened,
                             boolean group) {

    /**
     * Creates the path.
     *
     * @throws NullPointerException when an argument is {@code null}
     */
    public PersistentPath {
        Objects.requireNonNull(logicalPath, "logicalPath is required");
        Objects.requireNonNull(storageName, "storageName is required");
        namespace = List.copyOf(Objects.requireNonNull(namespace, "namespace is required"));
    }

    /**
     * Returns the property of the owner that introduces the path.
     *
     * @return the first segment of the logical path
     */
    public String property() {
        int dot = logicalPath.indexOf('.');
        return dot < 0 ? logicalPath : logicalPath.substring(0, dot);
    }
}
