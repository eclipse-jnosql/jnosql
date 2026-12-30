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

import org.eclipse.jnosql.mapping.validator.model.AnnotationDeclaration;
import org.eclipse.jnosql.mapping.validator.model.RepositoryDeclaration;
import org.eclipse.jnosql.mapping.validator.model.RepositoryMethod;
import org.eclipse.jnosql.mapping.validator.model.TypeSignature;

import java.util.List;
import java.util.stream.Stream;

/**
 * Decides the {@link RepositoryOwnership} of a repository from its provider and its entity, mirroring the supported
 * repositories of the reflection mapping without depending on it. An explicit Eclipse JNoSQL provider confirms the
 * ownership. Otherwise the repository must accept any provider and work with a {@code jakarta.nosql.Entity}.
 */
final class RepositoryOwnershipResolver {

    static final String REPOSITORY = "jakarta.data.repository.Repository";
    static final String PROVIDER = "Eclipse_JNoSQL";
    static final String ENTITY = "jakarta.nosql.Entity";

    private RepositoryOwnershipResolver() {
    }

    static RepositoryOwnership resolve(RepositoryDeclaration repository) {
        if (repository.annotation(REPOSITORY).isEmpty()) {
            return RepositoryOwnership.FOREIGN;
        }
        if (!repository.hasProvider()) {
            return resolveByEntity(repository);
        }
        return PROVIDER.equalsIgnoreCase(repository.provider()) ? RepositoryOwnership.JNOSQL : RepositoryOwnership.FOREIGN;
    }

    private static RepositoryOwnership resolveByEntity(RepositoryDeclaration repository) {
        List<String> candidates = entityCandidates(repository);
        if (candidates.isEmpty()) {
            return RepositoryOwnership.UNDETERMINED;
        }
        boolean allKnown = true;
        for (String candidate : candidates) {
            List<AnnotationDeclaration> annotations = repository.typeAnnotations().get(candidate);
            if (annotations == null) {
                allKnown = false;
            } else if (AnnotationDeclaration.find(annotations, ENTITY).isPresent()) {
                return RepositoryOwnership.JNOSQL;
            }
        }
        return allKnown ? RepositoryOwnership.FOREIGN : RepositoryOwnership.UNDETERMINED;
    }

    private static List<String> entityCandidates(RepositoryDeclaration repository) {
        if (!repository.interfaces().isEmpty() && !repository.interfaces().get(0).arguments().isEmpty()) {
            return List.of(repository.interfaces().get(0).arguments().get(0).type().name());
        }
        return repository.methods().stream()
                .filter(method -> method.declaringType().equals(repository.name()))
                .flatMap(RepositoryOwnershipResolver::signatureTypes)
                .map(RepositoryOwnershipResolver::unwrap)
                .map(signature -> signature.type().name())
                .distinct()
                .toList();
    }

    private static Stream<TypeSignature> signatureTypes(RepositoryMethod method) {
        return Stream.concat(Stream.of(method.returnType()), method.parameters().stream().map(parameter -> parameter.type()));
    }

    private static TypeSignature unwrap(TypeSignature signature) {
        return signature.isParameterized() ? signature.arguments().get(0) : signature;
    }
}
