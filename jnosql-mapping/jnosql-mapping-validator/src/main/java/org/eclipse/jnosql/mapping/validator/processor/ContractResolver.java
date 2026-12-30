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

import org.eclipse.jnosql.mapping.validator.invocation.MethodContract;

import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.TypeElement;
import javax.lang.model.util.ElementFilter;
import javax.lang.model.util.Elements;
import javax.lang.model.util.Types;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Resolves the method the compiler binds an invocation to into a {@link MethodContract}. A contract whose declaring type
 * is not on the compilation classpath is unavailable, and an invocation matches a contract when it is bound to the
 * contract declaration or to a method that overrides it, which includes the redeclarations of every specialization.
 * The contract declarations are looked up once per compilation. Internal implementation; not part of the supported API.
 */
final class ContractResolver {

    private final Elements elements;
    private final Map<String, List<Declared>> byName = new HashMap<>();

    private record Declared(MethodContract contract, ExecutableElement declaration) {
    }

    ContractResolver(Elements elements, Types types, List<MethodContract> contracts) {
        this.elements = elements;
        contracts.forEach(contract -> declare(types, contract));
    }

    private void declare(Types types, MethodContract contract) {
        TypeElement type = elements.getTypeElement(contract.declaringType());
        if (type != null) {
            ElementFilter.methodsIn(type.getEnclosedElements()).stream()
                    .filter(method -> method.getSimpleName().contentEquals(contract.name()))
                    .filter(method -> erasures(types, method).equals(contract.parameterTypes()))
                    .findFirst()
                    .ifPresent(method -> byName.computeIfAbsent(contract.name(), name -> new ArrayList<>())
                            .add(new Declared(contract, method)));
        }
    }

    boolean isEmpty() {
        return byName.isEmpty();
    }

    /**
     * Resolves the contract of an invoked method, matching the methods the receiver type inherits that override a
     * declaration, even from a superclass that does not itself implement the API.
     */
    Optional<MethodContract> resolve(ExecutableElement invoked, Optional<TypeElement> receiver) {
        List<Declared> candidates = byName.get(invoked.getSimpleName().toString());
        if (candidates == null || !(invoked.getEnclosingElement() instanceof TypeElement owner)) {
            return Optional.empty();
        }
        TypeElement context = receiver.orElse(owner);
        return candidates.stream()
                .filter(candidate -> candidate.declaration().equals(invoked)
                        || elements.overrides(invoked, candidate.declaration(), context))
                .map(Declared::contract).findFirst();
    }

    private static List<String> erasures(Types types, ExecutableElement method) {
        return method.getParameters().stream().map(parameter -> types.erasure(parameter.asType()).toString()).toList();
    }
}
