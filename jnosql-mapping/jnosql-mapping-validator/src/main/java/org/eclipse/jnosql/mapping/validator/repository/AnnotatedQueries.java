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

import org.eclipse.jnosql.mapping.validator.model.EntityDeclaration;
import org.eclipse.jnosql.mapping.validator.model.EntityNameMatches;
import org.eclipse.jnosql.mapping.validator.model.EntityNameMatches.Match;
import org.eclipse.jnosql.mapping.validator.model.RepositoryDeclaration;
import org.eclipse.jnosql.mapping.validator.model.RepositoryMethod;
import org.eclipse.jnosql.mapping.validator.model.TypeSignature;
import org.eclipse.jnosql.mapping.validator.query.PersistentAttributes;
import org.eclipse.jnosql.mapping.validator.query.QueryStatement;
import org.eclipse.jnosql.mapping.validator.query.QueryStatementParser;
import org.eclipse.jnosql.mapping.validator.repository.EntityResolution.Status;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Selects the methods annotated with a standard {@code @Query} and prepares what their rules share. A vendor query
 * annotation is never read with the standard grammar, because such a method is classified as a provider operation. The
 * text is parsed once per repository, and the entity is the one the text names or else the one the method infers.
 */
final class AnnotatedQueries {

    private AnnotatedQueries() {
    }

    static List<AnnotatedQuery> of(RepositoryDeclaration repository) {
        RepositoryEntities entities = RepositoryEntities.of(repository);
        List<AnnotatedQuery> queries = new ArrayList<>();
        for (RepositoryMethod method : repository.methods()) {
            if (isStandardQuery(repository, method)) {
                text(method).ifPresent(text -> queries.add(query(repository, method, entities, QueryStatementParser.parse(text))));
            }
        }
        return queries;
    }

    private static boolean isStandardQuery(RepositoryDeclaration repository, RepositoryMethod method) {
        List<OperationAnnotation> operations = OperationAnnotation.declaredOn(method);
        return operations.size() == 1 && operations.get(0) == OperationAnnotation.QUERY
                && RepositoryMethodClassifier.classify(repository, method) == RepositoryMethodKind.EXPLICIT_QUERY;
    }

    private static Optional<String> text(RepositoryMethod method) {
        return method.annotation(OperationAnnotation.QUERY.annotation()).flatMap(query -> query.value("value")).filter(value -> !value.isBlank());
    }

    private static AnnotatedQuery query(RepositoryDeclaration repository, RepositoryMethod method, RepositoryEntities entities,
                                        QueryStatement statement) {
        EntityResolution resolution = statement.valid() ? resolve(repository, method, entities, statement)
                : EntityResolution.of(Status.UNRESOLVED, "the query is not valid");
        PersistentAttributes attributes = Optional.of(resolution).filter(EntityResolution::isResolved)
                .map(found -> repository.entities().get(found.entity()))
                .map(declaration -> PersistentAttributes.of(declaration, repository.entities().values()))
                .orElseGet(PersistentAttributes::unresolved);
        List<QueryBinding> bindings = new ArrayList<>();
        int position = 0;
        for (var parameter : method.parameters()) {
            TypeSignature type = entities.substituted(method, parameter.type());
            bindings.add(new QueryBinding(parameter, type, LifecycleSignature.isSpecial(type) ? 0 : ++position));
        }
        return new AnnotatedQuery(repository, method, statement, resolution, attributes, bindings,
                entities.substituted(method, method.returnType()));
    }

    private static EntityResolution resolve(RepositoryDeclaration repository, RepositoryMethod method, RepositoryEntities entities,
                                            QueryStatement statement) {
        if (!statement.hasEntity()) {
            return entities.inferred(method);
        }
        Match named = EntityNameMatches.find(statement.entity(), List.of(repository.entities().values()));
        if (named.kind() == Match.Kind.UNRESOLVED) {
            List<EntityDeclaration> qualified = repository.entities().values().stream()
                    .filter(declaration -> declaration.isEntity() && declaration.qualifiedName().equals(statement.entity()))
                    .toList();
            return qualified.size() == 1 ? EntityResolution.resolved(qualified.get(0).qualifiedName(), "named " + statement.entity())
                    : EntityResolution.of(Status.UNRESOLVED, statement.entity());
        }
        return switch (named.kind()) {
            case RESOLVED -> EntityResolution.resolved(named.entities().get(0).qualifiedName(), "named " + statement.entity());
            case AMBIGUOUS -> EntityResolution.of(Status.AMBIGUOUS, statement.entity());
            default -> EntityResolution.of(Status.UNRESOLVED, statement.entity());
        };
    }
}
