/*
 *  Copyright (c) 2026 Contributors to the Eclipse Foundation
 *   All rights reserved. This program and the accompanying materials
 *   are made available under the terms of the Eclipse Public License v1.0
 *   and Apache License v2.0 which accompanies this distribution.
 *   The Eclipse Public License is available at http://www.eclipse.org/legal/epl-v10.html
 *   and the Apache License v2.0 is available at http://www.opensource.org/licenses/apache2.0.php.
 *
 *   You may elect to redistribute this code under either of these licenses.
 *
 *   Contributors:
 *
 *   Otavio Santana
 */
package org.eclipse.jnosql.mapping.validator.runtime;

import org.eclipse.jnosql.mapping.validator.model.AnnotationDeclaration;
import org.eclipse.jnosql.mapping.validator.model.EntityDeclaration;
import org.eclipse.jnosql.mapping.validator.model.InterfaceDeclaration;
import org.eclipse.jnosql.mapping.validator.model.MethodKind;
import org.eclipse.jnosql.mapping.validator.model.RepositoryDeclaration;
import org.eclipse.jnosql.mapping.validator.model.RepositoryMethod;
import org.eclipse.jnosql.mapping.validator.model.RepositoryParameter;
import org.eclipse.jnosql.mapping.validator.model.TypeDescriptor;
import org.eclipse.jnosql.mapping.validator.model.TypeSignature;

import java.lang.annotation.Annotation;
import java.lang.reflect.GenericArrayType;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.lang.reflect.TypeVariable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Adapts a loaded repository interface to the {@link RepositoryDeclaration} the repository rules validate, using only
 * {@code java.lang.reflect}. It extracts the same facts the compile-time processor extracts from compiler metadata, so
 * both report the same diagnostics for the same declaration, and it depends on no mapping implementation. A type it
 * cannot determine is described as unresolved so the rules defer.
 * Internal implementation; not part of the supported API.
 */
final class RepositoryClassReader {

    private static final String PROVIDER_QUERY = "org.eclipse.jnosql.mapping.ProviderQuery";
    private static final Set<String> BUILT_IN_INTERFACES = Set.of(
            "jakarta.data.repository.CrudRepository",
            "jakarta.data.repository.BasicRepository",
            "jakarta.data.repository.DataRepository",
            "org.eclipse.jnosql.mapping.NoSQLRepository");
    private static final List<String> LIBRARY_PREFIXES = List.of("java.", "javax.", "jakarta.");

    private final ClassDeclarationReader entities = new ClassDeclarationReader();

    RepositoryDeclaration read(Class<?> repository) {
        List<AnnotationDeclaration> annotations = annotations(repository);
        Map<String, List<AnnotationDeclaration>> types = new TreeMap<>();
        Map<String, EntityDeclaration> declarations = new TreeMap<>();
        List<RepositoryMethod> methods = methods(repository);
        referenced(repository).forEach(type -> {
            types.putIfAbsent(nameOf(type), annotations(type));
            read(type, declarations);
        });
        return new RepositoryDeclaration(nameOf(repository), provider(annotations),
                Arrays.stream(repository.getGenericInterfaces()).map(this::signature).toList(), annotations, methods,
                repository.isInterface(), types, hierarchy(repository), declarations);
    }

    private void read(Class<?> type, Map<String, EntityDeclaration> declarations) {
        if (isLibrary(type) || type.isInterface() || type.isAnnotation() || type.isEnum() || declarations.containsKey(nameOf(type))) {
            return;
        }
        declarations.put(nameOf(type), entities.read(type));
        entities.embeddedTypes(type).forEach(embeddable -> read(embeddable, declarations));
    }

    private static boolean isLibrary(Class<?> type) {
        return type.isPrimitive() || type.isArray() || LIBRARY_PREFIXES.stream().anyMatch(type.getName()::startsWith);
    }

    private static String provider(List<AnnotationDeclaration> annotations) {
        return AnnotationDeclaration.find(annotations, "jakarta.data.repository.Repository")
                .flatMap(repository -> repository.value("provider")).orElse("");
    }

    private List<RepositoryMethod> methods(Class<?> repository) {
        List<Method> candidates = new ArrayList<>(Arrays.asList(repository.getMethods()));
        Arrays.stream(repository.getDeclaredMethods()).filter(method -> !candidates.contains(method)).forEach(candidates::add);
        return candidates.stream()
                .filter(method -> !method.isSynthetic() && !method.isBridge())
                .filter(method -> candidates.stream().noneMatch(other -> overrides(other, method)))
                .sorted(Comparator.comparing((Method method) -> method.getDeclaringClass().getName()).thenComparing(Method::getName)
                        .thenComparing(method -> method.toGenericString()))
                .map(this::method)
                .toList();
    }

    private static boolean overrides(Method candidate, Method method) {
        return candidate != method && candidate.getName().equals(method.getName())
                && candidate.getParameterCount() == method.getParameterCount()
                && candidate.getDeclaringClass() != method.getDeclaringClass()
                && method.getDeclaringClass().isAssignableFrom(candidate.getDeclaringClass())
                && sameParameters(candidate, method);
    }

    private static boolean sameParameters(Method candidate, Method method) {
        Class<?>[] candidates = candidate.getParameterTypes();
        Class<?>[] declared = method.getParameterTypes();
        Type[] generic = method.getGenericParameterTypes();
        for (int index = 0; index < declared.length; index++) {
            boolean variable = generic[index] instanceof TypeVariable<?>;
            if (!(variable ? declared[index].isAssignableFrom(candidates[index]) : declared[index].equals(candidates[index]))) {
                return false;
            }
        }
        return true;
    }

    private RepositoryMethod method(Method method) {
        List<RepositoryParameter> parameters = Arrays.stream(method.getParameters())
                .map(parameter -> new RepositoryParameter(parameter.getName(), signature(parameter.getParameterizedType()),
                        annotations(parameter.getAnnotations())))
                .toList();
        return new RepositoryMethod(method.getName(), signature(method.getGenericReturnType()), parameters, annotations(method),
                kind(method), nameOf(method.getDeclaringClass()));
    }

    private static MethodKind kind(Method method) {
        if (Modifier.isStatic(method.getModifiers())) {
            return MethodKind.STATIC;
        }
        if (Modifier.isPrivate(method.getModifiers())) {
            return MethodKind.PRIVATE;
        }
        return method.isDefault() ? MethodKind.DEFAULT : MethodKind.ABSTRACT;
    }

    private List<InterfaceDeclaration> hierarchy(Class<?> repository) {
        Map<String, InterfaceDeclaration> found = new TreeMap<>();
        collect(repository, found);
        return List.copyOf(found.values());
    }

    private void collect(Class<?> type, Map<String, InterfaceDeclaration> found) {
        for (Class<?> parent : type.getInterfaces()) {
            String name = nameOf(parent);
            if (!BUILT_IN_INTERFACES.contains(name) && !found.containsKey(name)) {
                found.put(name, interfaceOf(parent));
                collect(parent, found);
            }
        }
    }

    private InterfaceDeclaration interfaceOf(Class<?> parent) {
        return new InterfaceDeclaration(nameOf(parent), Arrays.stream(parent.getTypeParameters()).map(TypeVariable::getName).toList(),
                Arrays.stream(parent.getGenericInterfaces()).map(this::signature).toList());
    }

    private Set<Class<?>> referenced(Class<?> repository) {
        Set<Class<?>> classes = new LinkedHashSet<>();
        Arrays.stream(repository.getGenericInterfaces()).forEach(type -> types(type, classes));
        Stream.concat(Arrays.stream(repository.getMethods()), Arrays.stream(repository.getDeclaredMethods())).forEach(method -> {
            types(method.getGenericReturnType(), classes);
            Arrays.stream(method.getGenericParameterTypes()).forEach(type -> types(type, classes));
            jakarta.data.repository.Find find = method.getAnnotation(jakarta.data.repository.Find.class);
            if (find != null) {
                classes.add(find.value());
            }
        });
        classes.removeIf(Class::isPrimitive);
        return classes;
    }

    private static void types(Type type, Set<Class<?>> classes) {
        if (type instanceof Class<?> raw) {
            classes.add(raw.isArray() ? raw.getComponentType() : raw);
        } else if (type instanceof ParameterizedType parameterized) {
            types(parameterized.getRawType(), classes);
            Arrays.stream(parameterized.getActualTypeArguments()).forEach(argument -> types(argument, classes));
        } else if (type instanceof GenericArrayType array) {
            types(array.getGenericComponentType(), classes);
        }
    }

    TypeSignature signature(Type type) {
        if (type instanceof ParameterizedType parameterized) {
            return TypeSignature.parameterized(describe(parameterized.getRawType()),
                    Arrays.stream(parameterized.getActualTypeArguments()).map(this::signature).toList());
        }
        if (type instanceof GenericArrayType array) {
            TypeSignature component = signature(array.getGenericComponentType());
            return new TypeSignature(component.type(), component.arguments(), component.arrayDimensions() + 1, component.primitive());
        }
        if (type instanceof Class<?> raw && raw.isArray()) {
            TypeSignature component = signature(raw.getComponentType());
            return new TypeSignature(component.type(), component.arguments(), component.arrayDimensions() + 1, component.primitive());
        }
        if (type instanceof Class<?> raw && raw.isPrimitive()) {
            return TypeSignature.primitive(raw.getName());
        }
        return TypeSignature.of(describe(type));
    }

    private TypeDescriptor describe(Type type) {
        if (!(type instanceof Class<?> raw)) {
            return TypeDescriptor.unresolved(type.getTypeName());
        }
        Set<String> supertypes = new LinkedHashSet<>();
        supertypes(raw, supertypes);
        return new TypeDescriptor(nameOf(raw), supertypes);
    }

    private static void supertypes(Class<?> type, Set<String> names) {
        if (type != null && names.add(nameOf(type))) {
            supertypes(type.getSuperclass(), names);
            Arrays.stream(type.getInterfaces()).forEach(parent -> supertypes(parent, names));
        }
    }

    private static List<AnnotationDeclaration> annotations(java.lang.reflect.AnnotatedElement element) {
        return annotations(element.getAnnotations());
    }

    private static List<AnnotationDeclaration> annotations(Annotation[] declared) {
        List<AnnotationDeclaration> flattened = new ArrayList<>();
        for (Annotation annotation : declared) {
            Annotation[] repeated = repeated(annotation);
            if (repeated.length > 0) {
                Arrays.stream(repeated).forEach(each -> flattened.add(declaration(each)));
            } else {
                flattened.add(declaration(annotation));
            }
        }
        return flattened;
    }

    private static Annotation[] repeated(Annotation container) {
        try {
            Method value = container.annotationType().getDeclaredMethod("value");
            return value.getReturnType().isArray() && Annotation.class.isAssignableFrom(value.getReturnType().getComponentType())
                    && "List".equals(container.annotationType().getSimpleName()) ? (Annotation[]) value.invoke(container) : new Annotation[0];
        } catch (ReflectiveOperationException exception) {
            return new Annotation[0];
        }
    }

    private static AnnotationDeclaration declaration(Annotation annotation) {
        Map<String, String> values = new TreeMap<>();
        for (Method element : annotation.annotationType().getDeclaredMethods()) {
            try {
                Object value = element.invoke(annotation);
                if (!java.util.Objects.deepEquals(value, element.getDefaultValue())) {
                    values.put(element.getName(), text(value));
                }
            } catch (ReflectiveOperationException | RuntimeException exception) {
                values.put(element.getName(), "");
            }
        }
        boolean providerQuery = Arrays.stream(annotation.annotationType().getAnnotations())
                .anyMatch(meta -> PROVIDER_QUERY.equals(meta.annotationType().getName()));
        return new AnnotationDeclaration(nameOf(annotation.annotationType()), values, providerQuery);
    }

    private static String text(Object value) {
        if (value instanceof Class<?> type) {
            return nameOf(type) + ".class";
        }
        if (value instanceof Object[] array) {
            return Arrays.stream(array).map(RepositoryClassReader::text).collect(Collectors.joining(", "));
        }
        return String.valueOf(value);
    }

    private static String nameOf(Class<?> type) {
        return type.getCanonicalName() == null ? type.getName() : type.getCanonicalName();
    }
}
