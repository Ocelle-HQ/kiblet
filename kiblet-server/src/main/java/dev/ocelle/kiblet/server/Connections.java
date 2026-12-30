// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server;

import dev.ocelle.kiblet.server.access.BadSetting;
import org.apache.catalina.core.StandardContext;
import org.apache.coyote.AbstractProtocol;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.tomcat.servlet.TomcatServletWebServerFactory;
import org.springframework.boot.web.server.WebServerFactoryCustomizer;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/**
 * As many connections as the memory can hold when each of them sends all but the last character of its content. If
 * the memory runs out, a thread of Tomcat can die, and then {@link KibletServer} ends the process. HTTP/2 would undo
 * this, because one connection of it carries 100 requests, so the server does not start with it.
 */
@Component
@ConditionalOnWebApplication
final class Connections implements WebServerFactoryCustomizer<TomcatServletWebServerFactory> {

    private static final String SETTING = "server.tomcat.max-connections";
    /** The largest content takes half of it. The rest is for what the requests need when all of it is there. */
    private static final long MEMORY_FOR_ONE = 768L * 1024;
    /** What Tomcat takes by itself. */
    private static final int MOST = 8192;

    private final boolean isSet;
    private final boolean hasSources;

    Connections(Environment settings) {
        isSet = settings.containsProperty(SETTING);
        hasSources = !SourceSettings.read(settings).sources().isEmpty();
    }

    /** A reading of a source uses the same memory, so with sources half of it is theirs. */
    static int in(long memory, boolean hasSources) {
        return (int) Math.clamp((hasSources ? memory / 2 : memory) / MEMORY_FOR_ONE, 1, MOST);
    }

    @Override
    public void customize(TomcatServletWebServerFactory server) {
        if (server.getHttp2() != null && server.getHttp2().isEnabled()) {
            throw new BadSetting("Kiblet cannot be started with server.http2.enabled. A proxy before it can speak "
                    + "HTTP/2 to the outside.");
        }
        // Requests that are held have had their time when the server stops. By itself Tomcat gives them 2 seconds more,
        // and containers are often killed after 10. With hundreds of waiting calls a stop can still take up to 12. Not 0,
        // which would wait for ever.
        server.addContextCustomizers(context -> ((StandardContext) context).setUnloadDelay(100));
        if (!isSet) {
            server.addConnectorCustomizers(connector -> ((AbstractProtocol<?>) connector.getProtocolHandler())
                    .setMaxConnections(in(Runtime.getRuntime().maxMemory(), hasSources)));
        }
    }
}
