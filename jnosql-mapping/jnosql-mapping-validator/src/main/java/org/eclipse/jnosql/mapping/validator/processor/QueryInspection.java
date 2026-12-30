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
package org.eclipse.jnosql.mapping.validator.processor;

import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.util.JavacTask;
import com.sun.source.util.TaskEvent;
import com.sun.source.util.TaskListener;
import com.sun.source.util.TreePath;
import com.sun.source.util.Trees;
import org.eclipse.jnosql.mapping.validator.engine.QueryEngines;
import org.eclipse.jnosql.mapping.validator.invocation.EntityLookup;
import org.eclipse.jnosql.mapping.validator.invocation.MethodContract;
import org.eclipse.jnosql.mapping.validator.invocation.QueryInvocation;

import javax.annotation.processing.ProcessingEnvironment;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Inspects the persistence method invocations of the classes the compiler has analyzed, which is when method signatures
 * and receiver types are resolved, including in classes that declare no persistence annotation. Each class is scanned
 * once, and the diagnostics are attached to the argument that is invalid. It needs a {@code javac} compilation that
 * analyzes the classes, so it does nothing with {@code -proc:only} or another compiler.
 * Internal implementation; not part of the supported API.
 */
final class QueryInspection implements TaskListener {

    private final Trees trees;
    private final ProcessingEnvironment environment;
    private final List<MethodContract> contracts;
    private final EntityContexts contexts;
    private final QueryEngines engines;
    private final DiagnosticReporter reporter;
    private final Set<String> scanned = new HashSet<>();
    private ContractResolver resolver;

    private QueryInspection(Trees trees, ProcessingEnvironment environment, List<MethodContract> contracts,
                            EntityContexts contexts, QueryEngines engines, DiagnosticReporter reporter) {
        this.trees = trees;
        this.environment = environment;
        this.contracts = contracts;
        this.contexts = contexts;
        this.engines = engines;
        this.reporter = reporter;
    }

    /**
     * Registers the inspection with the running compilation. It is not registered when the validation is disabled, there is
     * nothing to validate, or the compiler is not {@code javac}.
     */
    static void register(ProcessingEnvironment environment, List<MethodContract> contracts, EntityContexts contexts,
                         QueryEngines engines, DiagnosticReporter reporter) {
        if (!engines.invocation().isEnabled()) {
            return;
        }
        try {
            JavacTask task = JavacTask.instance(environment);
            task.addTaskListener(new QueryInspection(Trees.instance(task), environment, contracts, contexts, engines, reporter));
        } catch (IllegalArgumentException notJavac) {
            // Query inspection needs the javac tree API; the entity and repository validation does not.
        }
    }

    @Override
    public void finished(TaskEvent event) {
        if (event.getKind() != TaskEvent.Kind.ANALYZE || event.getTypeElement() == null
                || !scanned.add(event.getTypeElement().getQualifiedName().toString())) {
            return;
        }
        if (resolver == null) {
            resolver = new ContractResolver(environment.getElementUtils(), environment.getTypeUtils(), contracts);
        }
        TreePath path = trees.getPath(event.getTypeElement());
        if (!resolver.isEmpty() && path != null) {
            CompilationUnitTree unit = event.getCompilationUnit();
            new InvocationScanner(trees, resolver, contexts, visibleFrom(unit),
                    event.getTypeElement().getQualifiedName().toString(),
                    (argument, invocation) -> validate(unit, argument, invocation)).scan(path, null);
        }
    }

    private EntityLookup visibleFrom(CompilationUnitTree unit) {
        String packageName = unit.getPackageName() == null ? "" : unit.getPackageName().toString();
        List<String> imports = unit.getImports().stream().filter(item -> !item.isStatic())
                .map(item -> item.getQualifiedIdentifier().toString()).filter(name -> !name.endsWith(".*")).toList();
        return contexts.visibleFrom(packageName, imports);
    }

    private void validate(CompilationUnitTree unit, TreePath argument, QueryInvocation invocation) {
        var violations = engines.invocation().validate(invocation).violations();
        if (!violations.isEmpty()) {
            String location = unit.getSourceFile().getName() + ":" + trees.getSourcePositions()
                    .getStartPosition(unit, argument.getLeaf());
            reporter.report(violations, location,
                    (kind, message) -> trees.printMessage(kind, message, argument.getLeaf(), unit));
        }
    }
}
