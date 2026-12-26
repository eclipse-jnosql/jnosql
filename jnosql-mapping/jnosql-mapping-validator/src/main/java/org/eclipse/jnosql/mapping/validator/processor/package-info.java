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
 * The standard Java annotation processor that runs the persistence validation rules at build time, and the readers
 * that adapt compiler elements to the rule model. Internal implementation; not part of the supported API.
 *
 * <p>The processor is registered through {@code META-INF/services/javax.annotation.processing.Processor}. Since
 * JDK 23 {@code javac} no longer discovers processors on the classpath, so enable it explicitly with
 * {@code -proc:full} or, with Maven, through {@code annotationProcessorPaths} of the compiler plugin:
 *
 * <pre>{@code
 * <annotationProcessorPaths>
 *     <path>
 *         <groupId>org.eclipse.jnosql.mapping</groupId>
 *         <artifactId>jnosql-mapping-validator</artifactId>
 *     </path>
 * </annotationProcessorPaths>
 * }</pre>
 *
 * <p>The mode is set with the compiler option {@code -Ajnosql.mapping.validation.mode=<mode>}:
 * {@code ERROR} (default) reports compiler errors, {@code WARN} reports compiler warnings and {@code OFF} skips
 * validation. Any other value is reported as a compiler error.
 */
package org.eclipse.jnosql.mapping.validator.processor;
