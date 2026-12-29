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
import org.eclipse.jnosql.mapping.validator.query.PersistentAttributes;

import javax.lang.model.element.TypeElement;
import javax.lang.model.util.Elements;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Supplier;
import java.util.stream.Stream;

/**
 * Provides the entity contexts of one compilation, each read once. A queried name resolves like a Java simple name from
 * the calling class: through its single-type imports, then its package, then to the only entity of the current
 * compilation that declares it. Anything else is unresolved, because the classpath is never scanned for a name.
 * Internal implementation; not part of the supported API.
 */
final class EntityContexts {

    private final Elements elements;
    private final EntityDeclarationReader reader;
    private final Supplier<Collection<EntityDeclaration>> compiled;
    private final Map<String, EntityContext> contexts = new HashMap<>();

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
        return name -> resolved.computeIfAbsent(name, key -> resolve(packageName, imports, key));
    }

    private StaticValue<EntityContext> resolve(String packageName, Collection<String> imports, String name) {
        String local = packageName.isEmpty() ? name : packageName + "." + name;
        Stream<String> scoped = Stream.concat(imports.stream().filter(type -> type.endsWith("." + name)), Stream.of(local));
        return scoped.map(elements::getTypeElement).filter(Objects::nonNull).findFirst()
                .or(() -> uniqueCompiled(name)).map(this::of).filter(context -> context.entity().isEntity())
                .map(StaticValue::of).orElseGet(StaticValue::unresolved);
    }

    private Optional<TypeElement> uniqueCompiled(String name) {
        List<EntityDeclaration> named = compiled.get().stream()
                .filter(declaration -> declaration.isEntity() && declaration.simpleName().equals(name)).toList();
        return named.size() == 1 ? Optional.ofNullable(elements.getTypeElement(named.get(0).qualifiedName())) : Optional.empty();
    }

    private EntityContext read(TypeElement type) {
        EntityDeclaration entity = reader.read(type);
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
