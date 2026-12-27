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

/**
 * Whether a repository belongs to Eclipse JNoSQL, which decides if it is validated at all.
 */
enum RepositoryOwnership {
    /** The repository is confirmed to belong to Eclipse JNoSQL. */
    JNOSQL,
    /** The repository belongs to another persistence provider or is not a Jakarta Data repository. */
    FOREIGN,
    /** The available metadata is not enough to decide, so the repository is not validated yet. */
    UNDETERMINED
}
