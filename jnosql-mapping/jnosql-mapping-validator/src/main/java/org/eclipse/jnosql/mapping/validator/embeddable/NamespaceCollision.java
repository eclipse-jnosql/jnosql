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
package org.eclipse.jnosql.mapping.validator.embeddable;

import org.eclipse.jnosql.mapping.validator.attribute.EffectivePaths;
import org.eclipse.jnosql.mapping.validator.attribute.PersistentPath;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Distinct effective paths that resolve to the same name in the same storage namespace.
 * Collisions between direct attributes only are not included: they belong to the attribute rules.
 *
 * @param namespace the names of the groups that enclose the collision, empty for the owner namespace
 * @param name      the shared storage name
 * @param paths     the colliding paths, sorted by logical path
 */
record NamespaceCollision(List<String> namespace, String name, List<PersistentPath> paths) {

    static List<NamespaceCollision> of(EffectivePaths effective) {
        Map<String, List<PersistentPath>> byName = new TreeMap<>();
        effective.paths().forEach(path -> byName
                .computeIfAbsent(String.join(".", path.namespace()) + "\0" + path.storageName(),
                        key -> new ArrayList<>()).add(path));
        return byName.values().stream()
                .map(paths -> paths.stream().sorted(Comparator.comparing(PersistentPath::logicalPath)).distinct()
                        .toList())
                .filter(paths -> paths.size() > 1)
                .filter(paths -> paths.stream().anyMatch(path -> path.group() || path.flattened()))
                .map(paths -> new NamespaceCollision(paths.getFirst().namespace(), paths.getFirst().storageName(),
                        paths))
                .toList();
    }

    boolean involvesGroup() {
        return paths.stream().anyMatch(PersistentPath::group);
    }

    String describePaths() {
        List<String> logical = paths.stream().map(PersistentPath::logicalPath).toList();
        return logical.size() == 2 ? logical.getFirst() + " and " + logical.getLast()
                : String.join(", ", logical.subList(0, logical.size() - 1)) + " and " + logical.getLast();
    }

    String count() {
        return paths.size() == 2 ? "two" : "multiple";
    }
}
