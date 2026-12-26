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
/**
 * Inheritance and discriminator rules (INH-001 to INH-003), which validate the effective hierarchy: the discriminator
 * namespace of a hierarchy root, its effective column and value defaults, and the types known so far.
 * A hierarchy is only validated as far as it is visible to the compiler, so a collision with a subtype that is
 * compiled elsewhere or generated later can only be reported once that subtype becomes known.
 * Internal implementation; not part of the supported API.
 */
package org.eclipse.jnosql.mapping.validator.inheritance;
