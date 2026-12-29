// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.source.git;

import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.logging.Level;
import org.slf4j.ILoggerFactory;
import org.slf4j.IMarkerFactory;
import org.slf4j.Logger;
import org.slf4j.helpers.BasicMarkerFactory;
import org.slf4j.helpers.NOPMDCAdapter;
import org.slf4j.spi.MDCAdapter;
import org.slf4j.spi.SLF4JServiceProvider;

/**
 * Sends the warnings and errors of JGit to the log of the JDK, so that a test can look at both in one place. The
 * server keeps JGit at this level: below it, JGit logs every line of an answer.
 */
public final class LogOfLibraries implements SLF4JServiceProvider {

    @Override
    public ILoggerFactory getLoggerFactory() {
        return name -> (Logger) Proxy.newProxyInstance(Logger.class.getClassLoader(), new Class<?>[] {Logger.class},
                (proxy, method, arguments) -> log(name, method, arguments));
    }

    private static Object log(String name, Method method, Object[] arguments) {
        var isLogged = method.getName().matches("(isWarn|isError|warn|error).*");
        if (method.getReturnType() == boolean.class) {
            return isLogged;
        }
        if (method.getReturnType() == String.class) {
            return name;
        }
        if (isLogged) {
            var last = arguments[arguments.length - 1];
            java.util.logging.Logger.getLogger(name).log(Level.WARNING, Arrays.deepToString(arguments),
                    last instanceof Throwable thrown ? thrown : null);
        }
        return null;
    }

    @Override
    public IMarkerFactory getMarkerFactory() {
        return new BasicMarkerFactory();
    }

    @Override
    public MDCAdapter getMDCAdapter() {
        return new NOPMDCAdapter();
    }

    @Override
    public String getRequestedApiVersion() {
        return "2.0";
    }

    @Override
    public void initialize() {
        // Nothing to prepare.
    }
}
