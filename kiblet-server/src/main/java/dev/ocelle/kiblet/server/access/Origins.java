// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.access;

import jakarta.servlet.http.HttpServletRequest;
import java.time.InstantSource;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.env.PropertyResolver;
import org.springframework.http.HttpHeaders;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.util.PlaceholderResolutionException;
import org.springframework.web.cors.CorsConfiguration;

/** The web pages of approving apps, from the setting {@code kiblet.origins}. */
final class Origins {

    private static final String SETTING = "kiblet.origins";

    private static final Logger LOG = LoggerFactory.getLogger(Origins.class);
    private static final int SHOWN = 100;

    private static final Pattern VALID = Pattern.compile(
            "[a-z][a-z0-9+.-]*://([a-z0-9_-]+(\\.[a-z0-9_-]+)*+|\\[[0-9a-f:.]+])(:[1-9][0-9]{0,4})?");
    /** A browser leaves the usual port out, so with it an entry would never fit. */
    private static final Pattern USUAL_PORT = Pattern.compile("http:.*:80|https:.*:443");

    private final Set<String> named;
    private final Seldom warning;

    /** @param setting origins with a comma between them, or nothing */
    Origins(String setting, InstantSource clock) {
        warning = new Seldom(clock);
        named = setting.isBlank() ? Set.of() : new LinkedHashSet<>(
                Arrays.stream(setting.split(",", -1)).map(String::strip).map(Origins::checked).toList());
    }

    static Origins from(PropertyResolver settings, InstantSource clock) {
        try {
            return new Origins(settings.getProperty(SETTING, ""), clock);
        } catch (PlaceholderResolutionException e) {
            throw BadSetting.unresolved("The setting " + SETTING);
        }
    }

    private static String checked(String entry) {
        if (!VALID.matcher(entry).matches() || USUAL_PORT.matcher(entry).matches()) {
            throw new BadSetting(SETTING + ": '" + entry + "' is not the origin of a web page as a browser sends it, "
                    + "for example https://app.example or http://127.0.0.1:5173. It has a scheme, a host, and a port "
                    + "if that is not the usual one, all in small letters, and nothing after them.");
        }
        return entry;
    }

    /**
     * Also when it equals the address that the request was sent to: a page can pretend to have that one. The browser
     * shows such a page only a network error, so the log says why if naming the page would help.
     */
    boolean refuses(HttpServletRequest request, RequestMatcher withoutPages) {
        var sent = Collections.list(request.getHeaders(HttpHeaders.ORIGIN));
        if (sent.isEmpty()) {
            return false;
        }
        if (sent.size() > 1 || withoutPages.matches(request)) {
            return true;
        }
        var origin = sent.getFirst();
        var isNamed = named.contains(origin);
        if (!isNamed && warning.isTime()) {
            LOG.warn("The web page '{}' was refused, because the setting kiblet.origins does not name it. If it is "
                    + "your app, name it there and start the server again.",
                    origin.substring(0, Math.min(origin.length(), SHOWN)).replaceAll("[^ -~]", "?"));
        }
        return !isNamed;
    }

    /** What a named page may do. Empty without one, because Spring's support for it changes every answer. */
    Optional<CorsConfiguration> forNamedPages() {
        if (named.isEmpty()) {
            return Optional.empty();
        }
        var allowed = new CorsConfiguration();
        allowed.setAllowedOrigins(List.copyOf(named));
        allowed.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE"));
        allowed.setAllowedHeaders(List.of(HttpHeaders.AUTHORIZATION, HttpHeaders.CONTENT_TYPE));
        allowed.setExposedHeaders(List.of(HttpHeaders.RETRY_AFTER));
        return Optional.of(allowed);
    }
}
