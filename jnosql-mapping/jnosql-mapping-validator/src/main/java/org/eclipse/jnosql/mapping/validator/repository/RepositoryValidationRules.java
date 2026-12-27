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

import org.eclipse.jnosql.mapping.validator.engine.ValidationRule;
import org.eclipse.jnosql.mapping.validator.model.RepositoryDeclaration;

import java.util.List;

/**
 * The repository declaration rules. Internal implementation; not part of the supported API.
 */
public final class RepositoryValidationRules {

    private RepositoryValidationRules() {
    }

    /**
     * Returns the rules that validate repositories belonging to Eclipse JNoSQL.
     *
     * @return the rules, which ignore foreign and undetermined repositories
     */
    public static List<ValidationRule<RepositoryDeclaration>> rules() {
        return List.of(new JNoSQLOwnedRules(List.of(new UnsupportedRepositoryDeclarationRule(),
                new ConflictingOperationAnnotationsRule(),
                new UnsupportedAbstractMethodRule(),
                new ConflictingInheritedContractsRule(),
                new BuiltInEntityArgumentRule(),
                new BuiltInIdentifierRule(),
                new ConflictingBuiltInInheritanceRule(),
                new BuiltInOverrideRule(),
                new MissingPrimaryEntityRule(),
                new InvalidMethodEntityRule(),
                new UnresolvedInheritedContractRule(),
                new LifecycleParameterCountRule(),
                new LifecycleEntityParameterRule(),
                new LifecycleReturnTypeRule(),
                UnsupportedModifiersRule.forLifecycle(),
                new LifecycleDeletionShapeRule(),
                new LifecycleDeletionReturnRule(),
                new ParameterDeletionReturnRule(),
                UnsupportedModifiersRule.forDeletion(),
                new UnresolvableBindingRule(),
                new UnknownBindingAttributeRule(),
                new ParameterTypeRule(),
                new UnsupportedByRule(),
                new ResultShapeRule(),
                new IsConstraintRule(),
                new TypedConstraintRule(),
                new RestrictionEntityRule(),
                new DerivedSyntaxRule(),
                new DerivedUnknownAttributeRule(),
                new DerivedUnknownOrderRule(),
                new DerivedParameterCountRule(),
                new DerivedOperandTypeRule(),
                new DerivedOperationRule(),
                new QuerySyntaxRule(),
                new QueryEntityRule(),
                new QueryUnknownAttributeRule(),
                new QueryBindingStyleRule(),
                new QueryBindingRule(),
                new QueryTypeRule(),
                new QueryMutationReturnRule(),
                new QuerySelectionRule(),
                new QueryParamRule(),
                new OrderAttributeRule(),
                new ModifierOperationRule(),
                new LimitRule(),
                new SelectionAttributeRule(),
                new SelectionPlacementRule(),
                new SpecialConflictRule(),
                new SpecialPlacementRule(),
                new RestrictionDeclarationRule())));
    }
}
