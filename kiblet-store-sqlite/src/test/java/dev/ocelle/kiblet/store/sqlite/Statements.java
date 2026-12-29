// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.sqlite;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;

/** Wraps connections: notes every statement, and can do something just before or just after one. */
final class Statements implements UnaryOperator<Connection> {

    /** The exit code of a process that {@link #halt} ended. */
    static final int HALTED = 77;

    interface Step {
        /** Statements are numbered from 1. */
        void at(int number, String sql) throws SQLException;
    }

    private final List<String> seen = new ArrayList<>();
    private Step before = (number, sql) -> {};
    private Step after = (number, sql) -> {};
    private boolean closeFails;

    Statements before(Step step) {
        before = step;
        return this;
    }

    Statements after(Step step) {
        after = step;
        return this;
    }

    /** Fails at the statement with this number. */
    static Step fail(int target) {
        return (number, sql) -> {
            if (number == target) {
                throw new SQLException("made to fail: " + sql);
            }
        };
    }

    /** Fails at every statement with this text. */
    static Step fail(String target) {
        return (number, sql) -> {
            if (sql.equals(target)) {
                throw new SQLException("made to fail: " + sql);
            }
        };
    }

    /** Ends the process at the statement with this number, as a kill would. */
    static Step halt(int target) {
        return (number, sql) -> {
            if (number == target) {
                Runtime.getRuntime().halt(HALTED);
            }
        };
    }

    /** Counts from 1 again and does nothing more at any statement. */
    void restart() {
        seen.clear();
        before = (number, sql) -> {};
        after = (number, sql) -> {};
    }

    /** The next close of a connection fails and leaves it open. */
    void failClose() {
        closeFails = true;
    }

    List<String> seen() {
        return List.copyOf(seen);
    }

    @Override
    public Connection apply(Connection real) {
        return proxy(Connection.class, (method, arguments) -> switch (method.getName()) {
            case "createStatement" -> watched(Statement.class, real.createStatement(), null);
            case "prepareStatement" -> {
                var sql = (String) arguments[0];
                yield watched(PreparedStatement.class, real.prepareStatement(sql), sql);
            }
            case "close" -> {
                if (closeFails) {
                    closeFails = false;
                    throw new SQLException("made to fail: close");
                }
                yield call(method, real, arguments);
            }
            default -> call(method, real, arguments);
        });
    }

    private <T> T watched(Class<T> type, T real, String prepared) {
        return proxy(type, (method, arguments) -> {
            if (!method.getName().startsWith("execute")) {
                return call(method, real, arguments);
            }
            var sql = prepared == null ? (String) arguments[0] : prepared;
            seen.add(sql);
            var number = seen.size();
            before.at(number, sql);
            var result = call(method, real, arguments);
            after.at(number, sql);
            return result;
        });
    }

    private interface Call {
        Object with(Method method, Object[] arguments) throws Throwable;
    }

    private static <T> T proxy(Class<T> type, Call call) {
        return type.cast(Proxy.newProxyInstance(Statements.class.getClassLoader(), new Class<?>[] {type},
                (self, method, arguments) -> call.with(method, arguments)));
    }

    private static Object call(Method method, Object target, Object[] arguments) throws Throwable {
        try {
            return method.invoke(target, arguments);
        } catch (InvocationTargetException e) {
            throw e.getCause();
        }
    }
}
