// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.turbo.TurboFilter;
import ch.qos.logback.core.spi.FilterReply;
import org.slf4j.LoggerFactory;
import org.slf4j.Marker;

/**
 * Drops all that JGit logs, whatever the settings say. At debug it writes what a host answers, and a host can write
 * the key that it got into an answer. Its errors have a stack trace at every reading, and Kiblet itself says once
 * that a source cannot be read. A level in the settings could not do this: a setting that names a logger more exactly
 * would win.
 */
final class QuietJGit extends TurboFilter {

    static void install() {
        var context = (LoggerContext) LoggerFactory.getILoggerFactory();
        if (context.getTurboFilterList().stream().noneMatch(QuietJGit.class::isInstance)) {
            var filter = new QuietJGit();
            filter.start();
            context.addTurboFilter(filter);
        }
    }

    @Override
    public FilterReply decide(Marker marker, Logger logger, Level level, String format, Object[] params,
            Throwable thrown) {
        return logger.getName().startsWith("org.eclipse.jgit") ? FilterReply.DENY : FilterReply.NEUTRAL;
    }
}
