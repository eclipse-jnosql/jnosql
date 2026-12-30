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

import org.eclipse.jnosql.mapping.validator.model.MethodKind;
import org.eclipse.jnosql.mapping.validator.model.RepositoryDeclaration;
import org.eclipse.jnosql.mapping.validator.model.RepositoryMethod;
import org.eclipse.jnosql.mapping.validator.model.TypeSignature;
import org.eclipse.jnosql.mapping.validator.repository.EntityResolution.Status;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Infers the entities of a repository from its declared contracts, never from names. It distinguishes the primary
 * entity of the repository from the entity an individual method targets, so a repository may manage several entities.
 * Only types the reader resolved as Jakarta NoSQL entities are entities; scalars and projections never are.
 */
final class RepositoryEntities {

    private static final String FIND = "jakarta.data.repository.Find";
    private static final Set<String> CONTAINERS = Set.of("java.util.List", "java.util.Set", "java.util.Collection", "java.lang.Iterable",
            "java.util.Optional", "java.util.stream.Stream", "jakarta.data.page.Page", "jakarta.data.page.CursoredPage",
            "java.util.concurrent.CompletionStage", "java.util.concurrent.CompletableFuture");

    private final RepositoryDeclaration repository;
    private final EntityTypes types;
    private final GenericHierarchy hierarchy;
    private final EntityResolution primary;

    RepositoryEntities(RepositoryDeclaration repository, GenericHierarchy hierarchy) {
        this.repository = repository;
        this.types = new EntityTypes(repository.typeAnnotations());
        this.hierarchy = hierarchy;
        this.primary = resolvePrimary();
    }

    static RepositoryEntities of(RepositoryDeclaration repository) {
        return new RepositoryEntities(repository, GenericHierarchy.of(repository));
    }

    /**
     * Returns the primary entity of the repository, from its built-in interfaces or, failing that, unambiguously from
     * its lifecycle methods.
     *
     * @return the resolution
     */
    EntityResolution primary() {
        return primary;
    }

    /**
     * Returns the entity an operation targets.
     *
     * @param method      the repository method
     * @param querySource the explicit entity of an annotated query, which the query validation will supply later
     * @return the resolution
     */
    EntityResolution of(RepositoryMethod method, Optional<String> querySource) {
        return switch (RepositoryMethodClassifier.classify(repository, method)) {
            case LIFECYCLE -> operation(method);
            case PARAMETER_BASED -> targeted(method, method.annotation(FIND).flatMap(find -> find.value("value")).map(RepositoryEntities::className));
            case QUERY_BY_METHOD_NAME -> targeted(method, Optional.empty());
            case EXPLICIT_QUERY -> querySource.isPresent() ? targeted(method, querySource) : EntityResolution.of(Status.NOT_REQUIRED, "");
            default -> EntityResolution.of(Status.NOT_REQUIRED, "");
        };
    }

    /**
     * Returns the entity a method targets when its annotation does not name one, from its return type or else from the
     * primary entity of the repository.
     *
     * @param method the repository method
     * @return the resolution
     */
    EntityResolution inferred(RepositoryMethod method) {
        return targeted(method, Optional.empty());
    }

    /**
     * Returns the operands, special parameters and return type of a lifecycle or delete method, with the type
     * variables of the inherited interfaces substituted.
     *
     * @param method the repository method
     * @return the signature
     */
    LifecycleSignature signature(RepositoryMethod method) {
        List<TypeSignature> parameters = method.parameters().stream().map(parameter -> substituted(method, parameter.type())).toList();
        return new LifecycleSignature(parameters, substituted(method, method.returnType()), types);
    }

    private EntityResolution operation(RepositoryMethod method) {
        EntityResolution contribution = contribution(method);
        return contribution.status() == Status.NOT_REQUIRED ? primary : contribution;
    }

    private EntityResolution contribution(RepositoryMethod method) {
        boolean delete = OperationAnnotation.effectiveOn(method).filter(OperationAnnotation.DELETE::equals).isPresent();
        if (!delete) {
            return lifecycle(method);
        }
        return switch (signature(method).deletion()) {
            case PARAMETER_BASED -> EntityResolution.of(Status.NOT_REQUIRED, "");
            case UNDETERMINED -> EntityResolution.of(Status.UNRESOLVED, "deletion parameters");
            case LIFECYCLE -> lifecycle(method);
        };
    }

    private EntityResolution lifecycle(RepositoryMethod method) {
        Optional<TypeSignature> operand = method.parameters().stream().map(parameter -> substituted(method, parameter.type()))
                .filter(type -> !LifecycleSignature.isSpecial(type)).findFirst();
        if (operand.isEmpty()) {
            return EntityResolution.of(Status.UNRESOLVED, "no parameter");
        }
        TypeSignature type = unwrap(operand.get());
        return switch (types.kindOf(type)) {
            case ENTITY -> EntityResolution.resolved(type.type().name(), "parameter " + type.displayName());
            case OTHER -> EntityResolution.of(Status.INVALID, "parameter type " + type.displayName() + " is not a Jakarta NoSQL entity");
            case UNKNOWN -> EntityResolution.of(Status.UNRESOLVED, "parameter type " + type.displayName());
        };
    }

    private EntityResolution targeted(RepositoryMethod method, Optional<String> explicit) {
        TypeSignature returned = unwrap(substituted(method, method.returnType()));
        EntityTypes.Kind returnKind = types.kindOf(returned);
        if (explicit.isPresent()) {
            return explicit(explicit.get(), returned, returnKind);
        }
        return switch (returnKind) {
            case ENTITY -> EntityResolution.resolved(returned.type().name(), "return type " + returned.displayName());
            case UNKNOWN -> EntityResolution.of(Status.UNRESOLVED, "return type " + returned.displayName());
            case OTHER -> primary;
        };
    }

    private EntityResolution explicit(String declared, TypeSignature returned, EntityTypes.Kind returnKind) {
        return switch (types.kindOfName(declared)) {
            case OTHER -> EntityResolution.of(Status.INVALID, declared + " is not a Jakarta NoSQL entity");
            case UNKNOWN -> EntityResolution.of(Status.UNRESOLVED, declared);
            case ENTITY -> returnKind == EntityTypes.Kind.ENTITY && !returned.type().name().equals(declared)
                    ? EntityResolution.of(Status.CONTRADICTORY, "declares " + declared + " but returns " + returned.displayName())
                    : EntityResolution.resolved(declared, "declared " + declared);
        };
    }

    private EntityResolution resolvePrimary() {
        Set<String> entities = new LinkedHashSet<>();
        boolean unresolved = !hierarchy.complete();
        for (TypeSignature builtIn : hierarchy.builtIns()) {
            Optional<TypeSignature> entity = builtIn.arguments().stream().findFirst();
            if (entity.isPresent() && types.kindOf(entity.get()) == EntityTypes.Kind.ENTITY) {
                entities.add(entity.get().type().name());
            } else {
                unresolved = true;
            }
        }
        if (hierarchy.builtIns().isEmpty()) {
            for (RepositoryMethod method : repository.methods()) {
                EntityResolution resolution = method.kind() == MethodKind.ABSTRACT
                        && RepositoryMethodClassifier.classify(repository, method) == RepositoryMethodKind.LIFECYCLE
                        ? contribution(method) : EntityResolution.of(Status.NOT_REQUIRED, "");
                if (resolution.isResolved()) {
                    entities.add(resolution.entity());
                } else if (resolution.status() == Status.UNRESOLVED) {
                    unresolved = true;
                }
            }
        }
        return summarize(entities, unresolved);
    }

    private static EntityResolution summarize(Set<String> entities, boolean unresolved) {
        if (unresolved) {
            return EntityResolution.of(Status.UNRESOLVED, "");
        }
        return switch (entities.size()) {
            case 0 -> EntityResolution.of(Status.MISSING, "");
            case 1 -> EntityResolution.resolved(entities.iterator().next(), "primary entity");
            default -> EntityResolution.of(Status.AMBIGUOUS, String.join(" and ", entities));
        };
    }

    TypeSignature substituted(RepositoryMethod method, TypeSignature signature) {
        GenericHierarchy.Reached reached = hierarchy.reached().get(method.declaringType());
        return reached == null ? signature : GenericHierarchy.substitute(signature, reached.bindings());
    }

    static TypeSignature unwrap(TypeSignature signature) {
        if (signature.isArray()) {
            return unwrap(new TypeSignature(signature.type(), signature.arguments(), 0, signature.primitive()));
        }
        if (CONTAINERS.contains(signature.type().name()) && !signature.arguments().isEmpty()) {
            return unwrap(signature.arguments().get(0));
        }
        return signature;
    }

    private static String className(String value) {
        return value.endsWith(".class") ? value.substring(0, value.length() - ".class".length()) : value;
    }
}
