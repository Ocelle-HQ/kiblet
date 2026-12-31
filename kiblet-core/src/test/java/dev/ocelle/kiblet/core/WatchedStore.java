// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import dev.ocelle.kiblet.core.store.Store;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.function.Consumer;
import java.util.function.Function;

/** A store that tells a test each question asked of its views, so that the test can note, change or refuse it. */
final class WatchedStore {

    /** Runs before each call of a view, with its name and arguments. The arguments can be changed. */
    @FunctionalInterface
    interface Watch {
        void before(String question, Object[] arguments);
    }

    private WatchedStore() {}

    static Store of(Store inner, Watch watch) {
        return (Store) proxy(Store.class, (_, method, arguments) -> {
            if (arguments != null && arguments.length == 2) {
                var asked = arguments[1];
                arguments[1] = (Function<Object, Object>) view ->
                        called(Function.class, "apply", asked, watched(view, watch));
            }
            return invoked(inner, method, arguments);
        });
    }

    /** As the store does it, to the consumer that a question has as its argument. */
    static void give(Object consumer, Object value) {
        called(Consumer.class, "accept", consumer, value);
    }

    /** The type arguments of a function are not known here. */
    private static Object called(Class<?> type, String name, Object on, Object argument) {
        try {
            return invoked(on, type.getMethod(name, Object.class), argument);
        } catch (RuntimeException | Error thrown) {
            throw thrown;
        } catch (Throwable thrown) {
            throw new AssertionError(thrown);
        }
    }

    private static Object watched(Object view, Watch watch) {
        return proxy(view.getClass().getInterfaces()[0], (_, method, arguments) -> {
            var sent = arguments == null ? new Object[0] : arguments;
            watch.before(method.getName(), sent);
            return invoked(view, method, sent);
        });
    }

    private static Object proxy(Class<?> type, InvocationHandler handler) {
        return Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, handler);
    }

    private static Object invoked(Object on, Method method, Object... arguments) throws Throwable {
        try {
            return method.invoke(on, arguments);
        } catch (InvocationTargetException e) {
            throw e.getCause();
        }
    }
}
