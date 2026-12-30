// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.access;

import java.net.InetAddress;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;
import org.apache.catalina.util.NetMask;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;
import org.springframework.util.PlaceholderResolutionException;

/**
 * The operator's proxies, from the setting {@code kiblet.proxies}. Only they are believed about the address of a
 * visitor.
 */
@Component
@ConditionalOnWebApplication
final class Proxies {

    private static final String SETTING = "kiblet.proxies";
    private static final List<String> HEADERS_OF_TOMCAT = List.of("server.tomcat.remoteip.remote-ip-header",
            "server.tomcat.remoteip.protocol-header");
    /** No name, which would be looked up, and no short form of an IPv4 address such as 10.1. */
    private static final Pattern ENTRY = Pattern.compile(
            "([0-9]{1,3}(?:\\.[0-9]{1,3}){3}|[0-9A-Fa-f.]*:[0-9A-Fa-f:.]*)(?:/([0-9]{1,3}))?");

    private final List<NetMask> named;

    Proxies(Environment settings) {
        refuseOtherReaders(settings);
        var setting = value(settings, SETTING, "");
        named = setting.isBlank() ? List.of()
                : Arrays.stream(setting.split(",", -1)).map(String::strip).map(Proxies::network).toList();
    }

    private static String value(Environment settings, String name, String otherwise) {
        try {
            return settings.getProperty(name, otherwise);
        } catch (PlaceholderResolutionException e) {
            throw BadSetting.unresolved("The setting " + name);
        }
    }

    private static NetMask network(String entry) {
        var parts = ENTRY.matcher(entry);
        if (parts.matches()) {
            try {
                var address = InetAddress.ofLiteral(parts.group(1));
                var bits = address.getAddress().length * Byte.SIZE;
                var prefix = parts.group(2) == null ? bits : Integer.parseInt(parts.group(2));
                // With 0 every visitor could choose its address.
                if (prefix > 0 && prefix <= bits) {
                    return new NetMask(address.getHostAddress() + "/" + prefix);
                }
            } catch (IllegalArgumentException e) {
                // The message below says it.
            }
        }
        throw new BadSetting(SETTING + ": '" + entry + "' is not the address of a proxy, for example 192.0.2.7 or "
                + "2001:db8::7, or a network of them, for example 192.0.2.0/24.");
    }

    boolean contain(InetAddress address) {
        return named.stream().anyMatch(network -> network.matches(address));
    }

    /** Tomcat and Spring would put what a visitor wrote in the place of its address, before Kiblet looks at it. */
    private static void refuseOtherReaders(Environment settings) {
        var strategy = value(settings, "server.forward-headers-strategy", "none");
        if (!"none".equalsIgnoreCase(strategy) || HEADERS_OF_TOMCAT.stream()
                .anyMatch(header -> !value(settings, header, "").isBlank())) {
            throw new BadSetting("The settings server.tomcat.remoteip.* and server.forward-headers-strategy cannot be "
                    + "used with Kiblet. Name your proxies in " + SETTING + " instead.");
        }
    }
}
