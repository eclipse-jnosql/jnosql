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
package org.eclipse.jnosql.mapping.validator.converter;

import org.eclipse.jnosql.mapping.validator.engine.ValidationRule;
import org.eclipse.jnosql.mapping.validator.model.ConverterCatalog;
import org.eclipse.jnosql.mapping.validator.model.ConverterDeclaration;
import org.eclipse.jnosql.mapping.validator.model.EntityDeclaration;

import java.util.List;

/**
 * The converter rules, selected explicitly by the context they validate. Internal implementation; not part of the
 * supported API.
 */
public final class ConverterValidationRules {

    private ConverterValidationRules() {
    }

    /**
     * Returns the rules of a converter declaration: CNV-001 and CNV-006.
     *
     * @return the unmodifiable rules
     */
    public static List<ValidationRule<ConverterDeclaration>> declarationRules() {
        return List.of(new ConverterContractRule(), new UnusableConverterRule());
    }

    /**
     * Returns the rules of converters used by an entity: CNV-002 and CNV-005.
     *
     * @return the unmodifiable rules
     */
    public static List<ValidationRule<EntityDeclaration>> usageRules() {
        return List.of(new IncompatibleConverterInputRule(), new UnsupportedConverterMemberRule());
    }

    /**
     * Returns the rules that compare converters with each other: CNV-004.
     *
     * @return the unmodifiable rules
     */
    public static List<ValidationRule<ConverterCatalog>> catalogRules() {
        return List.of(new ConflictingConvertersRule());
    }
}
