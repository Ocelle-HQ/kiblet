// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.ocelle.kiblet.server.access.RealPort;
import java.time.Duration;
import org.apache.catalina.connector.Connector;
import org.apache.catalina.core.StandardContext;
import org.apache.coyote.AbstractProtocol;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.context.LifecycleProperties;
import org.springframework.boot.tomcat.TomcatWebServer;
import org.springframework.boot.tomcat.servlet.TomcatServletWebServerFactory;
import org.springframework.boot.web.server.servlet.context.ServletWebServerApplicationContext;
import org.springframework.context.ApplicationContext;
import org.springframework.mock.env.MockEnvironment;

/** Only the numbers. Whether the memory is enough shows only when a server of its own runs out of it. */
class ConnectionsTest extends RealPort {

    @Autowired
    private ServletWebServerApplicationContext context;

    private static TomcatWebServer server(ApplicationContext context) {
        return (TomcatWebServer) ((ServletWebServerApplicationContext) context).getWebServer();
    }

    static int in(ApplicationContext context) {
        return ((AbstractProtocol<?>) server(context).getTomcat().getConnector().getProtocolHandler())
                .getMaxConnections();
    }

    @Test
    void theyFollowTheMemory() {
        assertEquals(341, Connections.in(256L << 20, false));
        assertEquals(682, Connections.in(512L << 20, false));
        assertEquals(8191, Connections.in((6L << 30) - 1, false));
        assertEquals(8192, Connections.in(6L << 30, false));
        assertEquals(8192, Connections.in(Long.MAX_VALUE, false));
        assertEquals(1, Connections.in(1, false));
    }

    @Test
    void withSourcesHalfOfTheMemoryIsLeftForThem() {
        assertEquals(170, Connections.in(256L << 20, true));
        assertEquals(8191, Connections.in((12L << 30) - 1, true));
        assertEquals(8192, Connections.in(12L << 30, true));
        assertEquals(1, Connections.in(1, true));
    }

    /** {@link AccessConfigurationTest} has a server whose operator sets them. */
    @Test
    void theyReachTomcat() {
        assertEquals(Connections.in(Runtime.getRuntime().maxMemory(), false), in(context));
    }

    @Test
    void aSourceInTheSettingsHalvesThem() {
        var settings = new MockEnvironment().withProperty("kiblet.sources[0].name", "team")
                .withProperty("kiblet.sources[0].address", "https://git.example/team.git")
                .withProperty("kiblet.sources[0].branch", "main").withProperty("kiblet.sources[0].folder", "docs")
                .withProperty("kiblet.sources[0].project", "all");
        var factory = new TomcatServletWebServerFactory();
        var connector = new Connector();

        new Connections(settings).customize(factory);
        factory.getConnectorCustomizers().forEach(customizer -> customizer.customize(connector));

        assertEquals(Connections.in(Runtime.getRuntime().maxMemory(), true),
                ((AbstractProtocol<?>) connector.getProtocolHandler()).getMaxConnections());
    }

    /** Containers are killed after 10 seconds. */
    @Test
    void whoHoldsARequestHoldsUpTheStopForFiveSeconds() {
        assertEquals(Duration.ofSeconds(5), context.getBean(LifecycleProperties.class).getTimeoutPerShutdownPhase());
        var application = (StandardContext) server(context).getTomcat().getHost().findChildren()[0];
        assertEquals(100, application.getUnloadDelay());
    }
}
