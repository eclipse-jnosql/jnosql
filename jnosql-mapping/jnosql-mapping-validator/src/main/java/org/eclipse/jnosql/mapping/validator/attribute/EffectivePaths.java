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

import org.eclipse.jnosql.mapping.validator.model.AttributeDeclaration;
import org.eclipse.jnosql.mapping.validator.model.EntityDeclaration;
import org.eclipse.jnosql.mapping.validator.model.Embedding;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;

/**
 * Resolves the effective persistent paths of an owner, following the embedding conventions of the mapping:
 * the attributes of a flat embeddable share the namespace of the attribute that embeds it, under their own names,
 * and the attributes of a grouping embeddable live in a nested namespace named after the embedding attribute.
 * The traversal keeps the active embedding path, so it always terminates: a type that is already being
 * expanded is not expanded again, and a chain of flat attributes that returns to a type is reported as recursive.
 * An embeddable that is not known is not expanded, because an unknown fact is not a violation.
 * It depends only on declarations, not on the compiler, so repository and query validation can reuse it.
 * Internal implementation; not part of the supported API.
 */
public final class EffectivePaths {

    private final Map<String, EntityDeclaration> embeddables = new TreeMap<>();
    private final List<PersistentPath> paths = new ArrayList<>();
    private final Map<String, RecursiveEmbedding> recursions = new TreeMap<>();

    private record Frame(String type, String property, boolean flat) {
    }

    private EffectivePaths(Collection<EntityDeclaration> known) {
        known.stream().filter(EntityDeclaration::embeddable)
                .forEach(declaration -> embeddables.putIfAbsent(declaration.qualifiedName(), declaration));
    }

    /**
     * Resolves the paths of an owner.
     *
     * @param owner the entity or embeddable whose paths are resolved
     * @param known the known declarations, from which the embeddables are looked up
     * @return the resolved paths
     * @throws NullPointerException when an argument is {@code null}
     */
    public static EffectivePaths of(EntityDeclaration owner, Collection<EntityDeclaration> known) {
        Objects.requireNonNull(owner, "owner is required");
        Objects.requireNonNull(known, "known is required");
        EffectivePaths resolved = new EffectivePaths(known);
        Deque<Frame> active = new ArrayDeque<>();
        active.addLast(new Frame(owner.qualifiedName(), null, true));
        resolved.walk(owner, "", List.of(), false, active);
        return resolved;
    }

    /**
     * Returns the effective paths, in declaration order.
     *
     * @return the paths, including the group names
     */
    public List<PersistentPath> paths() {
        return List.copyOf(paths);
    }

    /**
     * Returns the chains of flat embedded attributes that never end, sorted by their types.
     *
     * @return the recursive embeddings
     */
    public List<RecursiveEmbedding> recursions() {
        return List.copyOf(recursions.values());
    }

    private void walk(EntityDeclaration declaration, String prefix, List<String> namespace, boolean flattened,
                      Deque<Frame> active) {
        Map<String, AttributeDeclaration> byProperty = new LinkedHashMap<>();
        declaration.attributes().forEach(attribute -> byProperty.putIfAbsent(attribute.property(), attribute));
        byProperty.values().forEach(attribute -> {
            String path = prefix.isEmpty() ? attribute.property() : prefix + "." + attribute.property();
            if (attribute.embedded()) {
                embed(attribute, path, namespace, flattened, active);
            } else {
                paths.add(new PersistentPath(path, attribute.name(), namespace, flattened, false));
            }
        });
    }

    private void embed(AttributeDeclaration attribute, String path, List<String> namespace, boolean flattened,
                       Deque<Frame> active) {
        Embedding embedding = attribute.embedding();
        EntityDeclaration target = embeddables.get(embedding.typeName());
        if (target == null) {
            return;
        }
        Frame edge = new Frame(embedding.typeName(), attribute.property(), !embedding.grouping());
        if (embedding.grouping()) {
            paths.add(new PersistentPath(path, attribute.name(), namespace, flattened, true));
        }
        if (loopsBack(active, edge)) {
            return;
        }
        List<String> inner = embedding.grouping() ? append(namespace, attribute.name()) : namespace;
        active.addLast(edge);
        walk(target, path, inner, !embedding.grouping(), active);
        active.removeLast();
    }

    private boolean loopsBack(Deque<Frame> active, Frame edge) {
        List<Frame> chain = new ArrayList<>(active);
        Optional<Frame> first = chain.stream().filter(frame -> frame.type().equals(edge.type())).findFirst();
        if (first.isEmpty()) {
            return false;
        }
        List<Frame> loop = new ArrayList<>(chain.subList(chain.indexOf(first.get()) + 1, chain.size()));
        loop.add(edge);
        if (loop.stream().allMatch(Frame::flat)) {
            List<String> types = new ArrayList<>();
            types.add(edge.type());
            loop.subList(0, loop.size() - 1).forEach(frame -> types.add(frame.type()));
            recursions.putIfAbsent(String.join(">", types), rotate(types, loop.stream().map(Frame::property).toList()));
        }
        return true;
    }

    private static RecursiveEmbedding rotate(List<String> types, List<String> properties) {
        int start = 0;
        for (int index = 1; index < types.size(); index++) {
            if (types.get(index).compareTo(types.get(start)) < 0) {
                start = index;
            }
        }
        List<String> rotatedTypes = new ArrayList<>(types.subList(start, types.size()));
        rotatedTypes.addAll(types.subList(0, start));
        List<String> rotatedProperties = new ArrayList<>(properties.subList(start, properties.size()));
        rotatedProperties.addAll(properties.subList(0, start));
        return new RecursiveEmbedding(rotatedTypes, rotatedProperties);
    }

    private static List<String> append(List<String> namespace, String name) {
        List<String> inner = new ArrayList<>(namespace);
        inner.add(name);
        return inner;
    }
}
