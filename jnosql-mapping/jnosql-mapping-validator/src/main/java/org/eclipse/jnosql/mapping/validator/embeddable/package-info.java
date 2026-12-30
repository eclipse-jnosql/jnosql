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
 * Embeddable rules (EMB-001 to EMB-004 and EMB-007 to EMB-009). Declaration rules validate an embeddable once;
 * context rules validate the effective paths of each owner, because the same embeddable can be valid in one owner
 * and collide in another. Constructor, attribute and converter violations of an embeddable are reported by the
 * shared rules under their own identifiers (EMB-005, EMB-006 and EMB-010 add no diagnostics of their own).
 * Internal implementation; not part of the supported API.
 */
package org.eclipse.jnosql.mapping.validator.embeddable;
