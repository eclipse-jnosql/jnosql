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
package org.eclipse.jnosql.mapping.validator.repository;

import org.eclipse.jnosql.mapping.validator.model.InterfaceDeclaration;
import org.eclipse.jnosql.mapping.validator.model.RepositoryDeclaration;
import org.eclipse.jnosql.mapping.validator.model.TypeSignature;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The interfaces a repository inherits, with the type arguments of every interface substituted through indirect
 * inheritance. Built-in repository interfaces are leaves. An interface that the reader could not resolve makes the
 * hierarchy {@link #complete() incomplete}, so facts that could come from it are deferred.
 *
 * @param builtIns the built-in repository interfaces reached, each with its substituted type arguments
 * @param reached  the resolved generic interfaces reached, by name
 * @param complete whether every inherited interface was resolved
 */
record GenericHierarchy(List<TypeSignature> builtIns, Map<String, Reached> reached, boolean complete) {

    static final Set<String> BUILT_IN_INTERFACES = Set.of(
            "jakarta.data.repository.CrudRepository",
            "jakarta.data.repository.BasicRepository",
            "jakarta.data.repository.DataRepository",
            "org.eclipse.jnosql.mapping.NoSQLRepository");

    /**
     * A resolved interface reached from the repository.
     *
     * @param typeParameters the names of the type parameters of the interface
     * @param bindings the type arguments by type parameter name
     * @param raw      whether a generic interface was inherited without type arguments
     */
    record Reached(List<String> typeParameters, Map<String, TypeSignature> bindings, boolean raw) {
    }

    static GenericHierarchy of(RepositoryDeclaration repository) {
        Map<String, InterfaceDeclaration> declarations = repository.hierarchy().stream()
                .collect(Collectors.toMap(InterfaceDeclaration::name, Function.identity(), (first, second) -> first));
        List<TypeSignature> builtIns = new ArrayList<>();
        Map<String, Reached> reached = new HashMap<>();
        Set<String> visited = new HashSet<>();
        boolean complete = true;
        Deque<TypeSignature> pending = new ArrayDeque<>(repository.interfaces());
        while (!pending.isEmpty()) {
            TypeSignature current = pending.poll();
            String name = current.type().name();
            if (!visited.add(current.displayName())) {
                continue;
            }
            if (BUILT_IN_INTERFACES.contains(name)) {
                builtIns.add(current);
            } else if (declarations.containsKey(name)) {
                InterfaceDeclaration declaration = declarations.get(name);
                Reached node = reach(declaration, current);
                reached.putIfAbsent(name, node);
                declaration.interfaces().forEach(parent -> pending.add(substitute(parent, node.bindings())));
            } else {
                complete = false;
            }
        }
        return new GenericHierarchy(builtIns, Map.copyOf(reached), complete);
    }

    static TypeSignature substitute(TypeSignature signature, Map<String, TypeSignature> bindings) {
        if (signature.isParameterized()) {
            List<TypeSignature> arguments = signature.arguments().stream().map(argument -> substitute(argument, bindings)).toList();
            return new TypeSignature(signature.type(), arguments, signature.arrayDimensions(), signature.primitive());
        }
        TypeSignature bound = bindings.get(signature.type().name());
        if (bound == null || signature.type().isResolved()) {
            return signature;
        }
        TypeSignature result = bound;
        for (int dimension = 0; dimension < signature.arrayDimensions(); dimension++) {
            result = result.arrayOf();
        }
        return result;
    }

    private static Reached reach(InterfaceDeclaration declaration, TypeSignature use) {
        List<String> parameters = declaration.typeParameters();
        boolean raw = !parameters.isEmpty() && use.arguments().size() != parameters.size();
        Map<String, TypeSignature> bindings = new HashMap<>();
        if (!raw) {
            for (int index = 0; index < parameters.size(); index++) {
                bindings.put(parameters.get(index), use.arguments().get(index));
            }
        }
        return new Reached(parameters, Map.copyOf(bindings), raw);
    }
}
