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
package org.eclipse.jnosql.mapping.validator.engine;

import org.eclipse.jnosql.mapping.validator.attribute.AttributeValidationRules;
import org.eclipse.jnosql.mapping.validator.config.ValidationMode;
import org.eclipse.jnosql.mapping.validator.constructor.ConstructorValidationRules;
import org.eclipse.jnosql.mapping.validator.converter.ConverterValidationRules;
import org.eclipse.jnosql.mapping.validator.embeddable.EmbeddableValidationRules;
import org.eclipse.jnosql.mapping.validator.entity.EntityValidationRules;
import org.eclipse.jnosql.mapping.validator.identifier.IdentifierValidationRules;
import org.eclipse.jnosql.mapping.validator.inheritance.InheritanceValidationRules;
import org.eclipse.jnosql.mapping.validator.model.ConverterCatalog;
import org.eclipse.jnosql.mapping.validator.model.ConverterDeclaration;
import org.eclipse.jnosql.mapping.validator.model.EmbeddingContext;
import org.eclipse.jnosql.mapping.validator.model.EntityDeclaration;
import org.eclipse.jnosql.mapping.validator.model.InheritanceCatalog;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * The engines that validate the persistence mapping declarations, composed once for a validation mode.
 * It is shared by the compile-time processor and the runtime validation, so both apply the same rules.
 * Internal implementation; not part of the supported API.
 *
 * @param entity      validates one entity, mapped superclass or embeddable declaration
 * @param converter   validates one converter declaration
 * @param catalog     validates the auto-applied converters together
 * @param inheritance validates the inheritance hierarchies
 * @param embedding   validates the paths an owner gets from its embeddables
 */
public record MappingEngines(ValidationEngine<EntityDeclaration> entity,
                             ValidationEngine<ConverterDeclaration> converter,
                             ValidationEngine<ConverterCatalog> catalog,
                             ValidationEngine<InheritanceCatalog> inheritance,
                             ValidationEngine<EmbeddingContext> embedding) {

    /**
     * Creates the engines of a mode.
     *
     * @param mode the validation mode
     * @return the engines
     * @throws NullPointerException when {@code mode} is {@code null}
     */
    public static MappingEngines of(ValidationMode mode) {
        Objects.requireNonNull(mode, "mode is required");
        List<ValidationRule<EntityDeclaration>> entityRules = new ArrayList<>(EntityValidationRules.rules());
        entityRules.addAll(IdentifierValidationRules.rules());
        entityRules.addAll(ConstructorValidationRules.rules());
        entityRules.addAll(AttributeValidationRules.rules());
        entityRules.addAll(ConverterValidationRules.usageRules());
        entityRules.addAll(EmbeddableValidationRules.declarationRules());
        return new MappingEngines(ValidationEngine.of(mode, entityRules),
                ValidationEngine.of(mode, ConverterValidationRules.declarationRules()),
                ValidationEngine.of(mode, ConverterValidationRules.catalogRules()),
                ValidationEngine.of(mode, InheritanceValidationRules.rules()),
                ValidationEngine.of(mode, EmbeddableValidationRules.contextRules()));
    }
}
