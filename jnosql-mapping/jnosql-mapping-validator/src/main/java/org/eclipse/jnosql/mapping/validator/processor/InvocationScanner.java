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

import com.sun.source.tree.MemberSelectTree;
import com.sun.source.tree.MethodInvocationTree;
import com.sun.source.tree.Tree;
import com.sun.source.util.TreePath;
import com.sun.source.util.TreePathScanner;
import com.sun.source.util.Trees;
import org.eclipse.jnosql.mapping.validator.invocation.EntityContext;
import org.eclipse.jnosql.mapping.validator.invocation.EntityLookup;
import org.eclipse.jnosql.mapping.validator.invocation.MethodContract;
import org.eclipse.jnosql.mapping.validator.invocation.MethodContract.Role;
import org.eclipse.jnosql.mapping.validator.invocation.QueryInvocation;
import org.eclipse.jnosql.mapping.validator.invocation.StaticValue;

import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.TypeElement;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Walks the method invocations of one analyzed class once and reports the ones that match a method contract, with
 * what the compiler knows about them. The entity a direct fluent chain establishes is resolved once per invocation and
 * shared by the calls that follow it, so a chain is never traversed again. Only direct chains are followed: a receiver
 * that is a variable, a helper method or any other expression leaves the entity unresolved.
 * Internal implementation; not part of the supported API.
 */
final class InvocationScanner extends TreePathScanner<Void, Void> {

    private final Trees trees;
    private final ContractResolver contracts;
    private final StaticValues values;
    private final EntityContexts contexts;
    private final EntityLookup lookup;
    private final String subject;
    private final Visitor visitor;
    private final Map<Tree, Chain> chains = new IdentityHashMap<>();

    /**
     * Receives an inspected invocation and the path of the argument it describes, which is where a diagnostic belongs.
     */
    @FunctionalInterface
    interface Visitor {
        void visit(TreePath argument, QueryInvocation invocation);
    }

    private record Chain(Optional<MethodContract> contract, StaticValue<TypeElement> entity) {
    }

    InvocationScanner(Trees trees, ContractResolver contracts, EntityContexts contexts, EntityLookup lookup, String subject,
                      Visitor visitor) {
        this.trees = trees;
        this.contracts = contracts;
        this.values = new StaticValues(trees);
        this.contexts = contexts;
        this.lookup = lookup;
        this.subject = subject;
        this.visitor = visitor;
    }

    @Override
    public Void visitMethodInvocation(MethodInvocationTree node, Void unused) {
        TreePath path = getCurrentPath();
        Chain chain = chain(path);
        chain.contract().ifPresent(contract -> argument(path, contract)
                .ifPresent(argument -> visitor.visit(argument, invocation(contract, chain, argument))));
        return super.visitMethodInvocation(node, unused);
    }

    private QueryInvocation invocation(MethodContract contract, Chain chain, TreePath argument) {
        StaticValue<String> text = contract.role() == Role.ENTITY_ENTRY ? StaticValue.unresolved() : values.text(argument);
        StaticValue<EntityContext> entity = chain.entity().value().map(contexts::of)
                .map(StaticValue::of).orElseGet(StaticValue::unresolved);
        return new QueryInvocation(subject, contract.role(), text, entity, lookup);
    }

    private Chain chain(TreePath path) {
        Chain known = chains.get(path.getLeaf());
        if (known != null) {
            return known;
        }
        MethodInvocationTree invocation = (MethodInvocationTree) path.getLeaf();
        Optional<MethodContract> contract = trees.getElement(new TreePath(path, invocation.getMethodSelect()))
                instanceof ExecutableElement method ? contracts.resolve(method) : Optional.empty();
        Chain chain = new Chain(contract, entity(path, invocation, contract));
        chains.put(invocation, chain);
        return chain;
    }

    private StaticValue<TypeElement> entity(TreePath path, MethodInvocationTree invocation, Optional<MethodContract> contract) {
        if (contract.filter(found -> found.role() == Role.ENTITY_ENTRY).isPresent()) {
            return argument(path, contract.get()).map(values::entity).orElseGet(StaticValue::unresolved);
        }
        if (invocation.getMethodSelect() instanceof MemberSelectTree select
                && select.getExpression() instanceof MethodInvocationTree receiver) {
            return chain(new TreePath(new TreePath(path, select), receiver)).entity();
        }
        return StaticValue.unresolved();
    }

    private static Optional<TreePath> argument(TreePath path, MethodContract contract) {
        var arguments = ((MethodInvocationTree) path.getLeaf()).getArguments();
        return contract.argument() < arguments.size()
                ? Optional.of(new TreePath(path, arguments.get(contract.argument()))) : Optional.empty();
    }
}
