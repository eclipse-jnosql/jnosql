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
 * Query semantics shared by repository validation and standalone query validation: resolving the names a query uses
 * against persistent attributes, the operator semantics, and the compatibility of operand types. It is independent of
 * repository declarations, query syntax, the compiler and reflection.
 * Internal implementation; not part of the supported API.
 */
package org.eclipse.jnosql.mapping.validator.query;
