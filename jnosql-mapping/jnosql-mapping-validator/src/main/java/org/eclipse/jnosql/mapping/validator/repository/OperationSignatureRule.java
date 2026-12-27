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

import org.eclipse.jnosql.mapping.validator.diagnostic.ValidationViolation;
import org.eclipse.jnosql.mapping.validator.engine.ValidationRule;
import org.eclipse.jnosql.mapping.validator.model.RepositoryDeclaration;
import org.eclipse.jnosql.mapping.validator.model.RepositoryMethod;

import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * The shared skeleton of the rules that inspect the signature of a lifecycle or delete operation. A rule selects the
 * methods whose single effective operation annotation it covers, and reports at most one violation per method.
 * Methods with several operation annotations are left to the conflicting operation rule.
 */
abstract class OperationSignatureRule implements ValidationRule<RepositoryDeclaration> {

    static final Set<OperationAnnotation> LIFECYCLE = Set.of(OperationAnnotation.INSERT, OperationAnnotation.UPDATE, OperationAnnotation.SAVE);
    static final Set<OperationAnnotation> DELETION = Set.of(OperationAnnotation.DELETE);

    private final String id;
    private final Set<OperationAnnotation> operations;

    OperationSignatureRule(String id, Set<OperationAnnotation> operations) {
        this.id = id;
        this.operations = operations;
    }

    abstract Optional<Finding> inspect(LifecycleSignature signature, RepositoryMethod method, OperationAnnotation operation);

    @Override
    public List<ValidationViolation> validate(RepositoryDeclaration repository) {
        RepositoryEntities entities = RepositoryEntities.of(repository);
        return repository.methods().stream()
                .filter(method -> RepositoryMethodClassifier.classify(repository, method) == RepositoryMethodKind.LIFECYCLE)
                .filter(method -> OperationAnnotation.declaredOn(method).size() == 1)
                .filter(method -> operations.contains(OperationAnnotation.declaredOn(method).get(0)))
                .map(method -> violation(repository, method, entities))
                .flatMap(Optional::stream)
                .toList();
    }

    private Optional<ValidationViolation> violation(RepositoryDeclaration repository, RepositoryMethod method, RepositoryEntities entities) {
        OperationAnnotation operation = OperationAnnotation.declaredOn(method).get(0);
        return inspect(entities.signature(method), method, operation).map(finding -> new ValidationViolation(id, repository.name(),
                method.signature(), "Method " + method.signature() + " annotated with " + operation.simpleName() + " " + finding.problem() + ".",
                finding.action()));
    }

    /**
     * What a rule found wrong with a method.
     *
     * @param problem the problem, completing the sentence "Method m ..."
     * @param action  the recommended corrective action
     */
    record Finding(String problem, String action) {
    }
}
