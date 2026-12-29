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
package org.eclipse.jnosql.mapping.validator.processor;

import org.eclipse.jnosql.mapping.validator.invocation.EntityContext;
import org.eclipse.jnosql.mapping.validator.invocation.EntityLookup;
import org.eclipse.jnosql.mapping.validator.invocation.StaticValue;
import org.eclipse.jnosql.mapping.validator.model.EntityDeclaration;
import org.eclipse.jnosql.mapping.validator.model.EntityNames;
import org.eclipse.jnosql.mapping.validator.query.PersistentAttributes;

import javax.lang.model.element.TypeElement;
import javax.lang.model.util.Elements;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.BiPredicate;
import java.util.function.Supplier;

import static org.eclipse.jnosql.mapping.validator.processor.Annotations.ENTITY;
import static org.eclipse.jnosql.mapping.validator.processor.Annotations.has;

/**
 * Provides the entity contexts of one compilation, each read once. A queried name is the logical entity name, which is
 * {@code @Entity(name)} or else the Java simple name. It resolves among the entities the calling class imports or
 * declares in its package, then among the entities of the current compilation; at each step the logical name wins over
 * the physical name {@code @Entity(value)} that the runtime lookup also accepts. No match, or several, is unresolved,
 * because the classpath is never scanned for a name.
 * Internal implementation; not part of the supported API.
 */
final class EntityContexts {

    private final Elements elements;
    private final EntityDeclarationReader reader;
    private final Supplier<Collection<EntityDeclaration>> compiled;
    private final Map<String, EntityContext> contexts = new HashMap<>();
    private final Map<String, EntityDeclaration> declarations = new HashMap<>();

    EntityContexts(Elements elements, EntityDeclarationReader reader, Supplier<Collection<EntityDeclaration>> compiled) {
        this.elements = elements;
        this.reader = reader;
        this.compiled = compiled;
    }

    EntityContext of(TypeElement type) {
        return contexts.computeIfAbsent(type.getQualifiedName().toString(), name -> read(type));
    }

    /**
     * Returns the lookup for a class declared in the package and importing the types, which are single-type imports.
     */
    EntityLookup visibleFrom(String packageName, Collection<String> imports) {
        Map<String, StaticValue<EntityContext>> resolved = new HashMap<>();
        Imported imported = new Imported(imports);
        return name -> resolved.computeIfAbsent(name, key -> resolve(packageName, imported.declarations(), key));
    }

    /**
     * The entities a compilation unit imports, read when its first query needs them.
     */
    private final class Imported {

        private final Collection<String> names;
        private List<EntityDeclaration> declarations;

        private Imported(Collection<String> names) {
            this.names = names;
        }

        private List<EntityDeclaration> declarations() {
            if (declarations == null) {
                declarations = names.stream().map(elements::getTypeElement).filter(Objects::nonNull)
                        .filter(type -> has(type, ENTITY)).map(EntityContexts.this::declaration).toList();
            }
            return declarations;
        }
    }

    private StaticValue<EntityContext> resolve(String packageName, List<EntityDeclaration> imported, String name) {
        List<EntityDeclaration> scoped = new ArrayList<>(imported);
        TypeElement local = elements.getTypeElement(packageName.isEmpty() ? name : packageName + "." + name);
        if (local != null && has(local, ENTITY) && imported.stream().noneMatch(declaration -> declaration.qualifiedName()
                .equals(local.getQualifiedName().toString()))) {
            scoped.add(declaration(local));
        }
        List<EntityDeclaration> found = matching(scoped, name, EntityNames::isLogical);
        if (found.isEmpty()) {
            found = matching(List.copyOf(compiled.get()), name, EntityNames::isLogical);
        }
        if (found.isEmpty()) {
            found = matching(scoped, name, EntityNames::isRegisteredAs);
        }
        if (found.isEmpty()) {
            found = matching(List.copyOf(compiled.get()), name, EntityNames::isRegisteredAs);
        }
        return found.size() == 1
                ? Optional.ofNullable(elements.getTypeElement(found.getFirst().qualifiedName())).map(this::of)
                        .map(StaticValue::of).orElseGet(StaticValue::unresolved)
                : StaticValue.unresolved();
    }

    private static List<EntityDeclaration> matching(List<EntityDeclaration> pool, String name,
                                                    BiPredicate<EntityNames, String> match) {
        return pool.stream().filter(declaration -> declaration.isEntity() && match.test(declaration.names(), name))
                .toList();
    }

    private EntityDeclaration declaration(TypeElement type) {
        return declarations.computeIfAbsent(type.getQualifiedName().toString(), key -> reader.read(type));
    }

    private EntityContext read(TypeElement type) {
        EntityDeclaration entity = declaration(type);
        Map<String, EntityDeclaration> embeddables = new TreeMap<>();
        collect(type, embeddables);
        return new EntityContext(entity, PersistentAttributes.of(entity, embeddables.values()));
    }

    private void collect(TypeElement type, Map<String, EntityDeclaration> embeddables) {
        reader.embeddedTypes(type).forEach(embeddable -> {
            if (!embeddables.containsKey(embeddable.getQualifiedName().toString())) {
                embeddables.put(embeddable.getQualifiedName().toString(), reader.read(embeddable));
                collect(embeddable, embeddables);
            }
        });
    }
}
