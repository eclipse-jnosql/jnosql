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
import org.eclipse.jnosql.mapping.validator.attribute.RecursiveEmbedding;
import org.eclipse.jnosql.mapping.validator.diagnostic.ValidationViolation;
import org.eclipse.jnosql.mapping.validator.engine.ValidationRule;
import org.eclipse.jnosql.mapping.validator.model.EmbeddingContext;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

/**
 * EMB-009: a chain of flat embedded attributes that leads back to a type would flatten without end, so its
 * metadata is unrepresentable. Only chains made exclusively of flat attributes are reported: a chain that crosses a
 * grouping attribute is finite data, and repeated non-recursive use of an embeddable is not a chain at all.
 * The same chain is reported once, whichever owner reaches it.
 */
final class RecursiveEmbeddingRule implements ValidationRule<EmbeddingContext> {

    static final String ID = "EMB-009";

    @Override
    public List<ValidationViolation> validate(EmbeddingContext context) {
        return EffectivePaths.of(context.owner(), context.known()).recursions().stream()
                .map(RecursiveEmbeddingRule::violation).toList();
    }

    private static ValidationViolation violation(RecursiveEmbedding recursion) {
        List<String> steps = new ArrayList<>(IntStream.range(0, recursion.types().size())
                .mapToObj(index -> simpleName(recursion.types().get(index)) + "." + recursion.properties().get(index))
                .toList());
        steps.add(simpleName(recursion.types().getFirst()));
        return new ValidationViolation(ID, recursion.types().getFirst(), recursion.properties().getFirst(),
                "Embeddable " + simpleName(recursion.types().getFirst())
                        + " is embedded recursively through flat mappings: " + String.join(" -> ", steps) + ".",
                "Break the recursion or use the grouping embedding.");
    }

    private static String simpleName(String qualifiedName) {
        return qualifiedName.substring(qualifiedName.lastIndexOf('.') + 1);
    }
}
