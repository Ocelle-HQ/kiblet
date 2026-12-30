// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.access;

import dev.ocelle.kiblet.server.problem.Problem;
import jakarta.servlet.http.HttpServletRequest;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.util.Collections;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.core.MethodParameter;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Gives an address a {@link Visitor} as a parameter. It must stand before the content: then a proxy that is not set up
 * is answered before the content is read.
 */
@Component
@ConditionalOnWebApplication
public final class Visitors implements HandlerMethodArgumentResolver, WebMvcConfigurer {

    /**
     * @param place where wrong passwords are counted
     * @param isMaybeAProxy it asks from this computer or from a named proxy, so many visitors can share the place
     */
    public record Visitor(Waits.Place place, boolean isMaybeAProxy) {}

    private static final Waits.Place LOOPBACK = new Waits.Place.Address("loopback");
    private static final Waits.Place NO_ADDRESS = new Waits.Place.Address("no address");
    private static final Pattern WITH_PORT = Pattern.compile("([^:]+|\\[.*]):[0-9]{1,5}");
    private static final String FORWARDED_FOR = "X-Forwarded-For";
    private static final int NETWORK_BYTES = 8;

    private final Proxies proxies;

    Visitors(Proxies proxies) {
        this.proxies = proxies;
    }

    /** Never looks up a name. Some proxies add the port. */
    static Optional<InetAddress> address(String text) {
        var parts = WITH_PORT.matcher(text);
        try {
            return Optional.of(InetAddress.ofLiteral(parts.matches() ? parts.group(1) : text));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    Visitor visitor(HttpServletRequest request) {
        return sender(request)
                .map(address -> new Visitor(place(address), address.isLoopbackAddress() || proxies.contain(address)))
                .orElse(new Visitor(NO_ADDRESS, false));
    }

    /** Empty if what should be the address is none. */
    private Optional<InetAddress> sender(HttpServletRequest request) {
        var lines = Collections.list(request.getHeaders(FORWARDED_FOR));
        var sender = address(request.getRemoteAddr());
        if (lines.isEmpty() && request.getHeader("Forwarded") == null) {
            return sender;
        }
        if (sender.filter(proxies::contain).isEmpty()
                || lines.stream().allMatch(line -> line.replace(',', ' ').isBlank())) {
            throw Problem.proxySetting();
        }
        // Each proxy adds at the end, so what is left of the first one that is not named can be invented.
        for (var entry : List.of(String.join(",", lines).split(",", -1)).reversed()) {
            sender = address(entry.strip());
            if (sender.filter(proxies::contain).isEmpty()) {
                return sender;
            }
        }
        return sender;
    }

    private static Waits.Place place(InetAddress address) {
        if (address.isLoopbackAddress()) {
            // A program on this computer can choose any of them.
            return LOOPBACK;
        }
        // One visitor with IPv6 usually has a whole /64 network.
        return new Waits.Place.Address(address instanceof Inet4Address ? address.getHostAddress()
                : HexFormat.of().formatHex(address.getAddress(), 0, NETWORK_BYTES));
    }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(this);
    }

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return parameter.getParameterType() == Visitor.class;
    }

    @Override
    public Object resolveArgument(MethodParameter parameter, ModelAndViewContainer container, NativeWebRequest request,
            WebDataBinderFactory binders) {
        return visitor(request.getNativeRequest(HttpServletRequest.class));
    }
}
