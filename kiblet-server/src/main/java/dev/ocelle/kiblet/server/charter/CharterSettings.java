// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.charter;

import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.server.access.BadSetting;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.core.env.Environment;

/** The settings of the add-on. A message about a wrong one never shows its value, because that can be the token. */
public record CharterSettings(URI address, Path tokenFile, List<ProjectId> projects) {

    private static final String ALL = "kiblet.charter";
    private static final String ADDRESS_NAME = ALL + ".address";
    private static final String TOKEN_FILE = ALL + ".token-file";
    private static final String PROJECTS_NAME = ALL + ".projects";

    /** Written without hyphens, dots and capital letters, as an environment variable can be. */
    private static final Map<String, String> NAMES =
            Map.of("address", ADDRESS_NAME, "tokenfile", TOKEN_FILE, "projects", PROJECTS_NAME);
    /** Spring gives {@code projects[0]} in this form. */
    private static final Pattern NUMBERED = Pattern.compile("projects\\.([0-9]+)");
    /** The ends of the names that Kubernetes sets for a Service, with a dot before them. */
    private static final Pattern OF_KUBERNETES = Pattern.compile(
            "\\.(service\\.(host|port)|port\\.[0-9]++\\.(tcp|udp|sctp)(\\.(proto|port|addr))?)\\z");
    private static final Pattern PORT_OF_KUBERNETES = Pattern.compile("(tcp|udp|sctp)://");
    /** This computer, in a form that needs no look-up. */
    private static final Pattern HERE = Pattern.compile(
            "localhost|\\[::1]|127(\\.(25[0-5]|2[0-4][0-9]|1[0-9][0-9]|[1-9]?[0-9])){3}", Pattern.CASE_INSENSITIVE);

    /** @return empty if no setting of the add-on is there */
    public static Optional<CharterSettings> read(Environment environment) {
        var binder = Binder.get(environment);
        // Spring passes over such a value if there are settings beside it.
        if (!bound(ALL, () -> binder.bind(ALL, String.class).orElse("")).isEmpty()) {
            throw new BadSetting(ALL + " must not have a value of its own. " + known());
        }
        var values = byName(bound(ALL, () ->
                binder.bind(ALL, Bindable.mapOf(String.class, String.class)).orElse(Map.of())));
        if (values.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new CharterSettings(address(needed(values, ADDRESS_NAME)),
                tokenFile(needed(values, TOKEN_FILE)), projects(values, binder)));
    }

    private static <T> T bound(String name, Supplier<T> bind) {
        try {
            return bind.get();
        } catch (RuntimeException _) {
            // Without the cause: Spring's message can hold the value.
            throw new BadSetting(name + " cannot be read. Look for a ${...} in a value, and for numbers of projects"
                    + " that do not go on from [0] one by one.");
        }
    }

    private static String known() {
        return "The settings are: " + String.join(", ", ADDRESS_NAME, TOKEN_FILE, PROJECTS_NAME) + ".";
    }

    /** By their full names, a numbered project as {@code kiblet.charter.projects[0]}. */
    private static Map<String, String> byName(Map<String, String> all) {
        var values = new HashMap<String, String>();
        all.forEach((key, value) -> {
            var plain = key.replace("-", "").toLowerCase(Locale.ROOT);
            if (isOfKubernetes("." + plain, value)) {
                return;
            }
            var number = NUMBERED.matcher(plain);
            var name = number.matches() ? PROJECTS_NAME + "[" + number.group(1) + "]"
                    : NAMES.get(plain.replace(".", ""));
            if (name == null) {
                // The name is not shown: it can be a token that was written in the wrong place.
                throw new BadSetting(ALL + " has a setting with a name that Kiblet does not know. " + known());
            }
            if (values.put(name, value) != null) {
                throw new BadSetting(name + " is set under two spellings.");
            }
        });
        return values;
    }

    /**
     * For a Service whose name begins like the settings. A plain number for a port is a mistake of the operator, and
     * is refused.
     */
    private static boolean isOfKubernetes(String name, String value) {
        return OF_KUBERNETES.matcher(name).find() || name.contains(".service.port.")
                || name.endsWith(".port") && PORT_OF_KUBERNETES.matcher(value).lookingAt();
    }

    private static String needed(Map<String, String> values, String name) {
        var value = values.getOrDefault(name, "");
        if (value.isBlank()) {
            throw missing(name);
        }
        return value;
    }

    private static BadSetting missing(String name) {
        return new BadSetting(name + " is missing.");
    }

    private static URI address(String text) {
        URI address;
        try {
            address = new URI(text);
        } catch (URISyntaxException _) {
            throw badAddress();
        }
        var host = address.getHost();
        if (host == null || address.getRawUserInfo() != null || address.getRawQuery() != null
                || address.getRawFragment() != null || address.getPort() == 0 || address.getPort() > 65_535
                || !"https".equalsIgnoreCase(address.getScheme())
                && !("http".equalsIgnoreCase(address.getScheme()) && HERE.matcher(host).matches())) {
            throw badAddress();
        }
        return address;
    }

    private static BadSetting badAddress() {
        return new BadSetting(ADDRESS_NAME + " must be an address with https://, or with http:// and localhost,"
                + " 127.0.0.1 or [::1], without a user, query or fragment.");
    }

    private static Path tokenFile(String text) {
        try {
            return Path.of(text);
        } catch (InvalidPathException _) {
            throw new BadSetting(TOKEN_FILE + " must be the name of a file.");
        }
    }

    private static List<ProjectId> projects(Map<String, String> values, Binder binder) {
        if (values.containsKey(PROJECTS_NAME)
                && values.keySet().stream().anyMatch(name -> name.startsWith(PROJECTS_NAME + "["))) {
            // Spring would pass over one of the two.
            throw new BadSetting(PROJECTS_NAME + " is there as one list and with numbers. Use one of the two.");
        }
        var names = bound(PROJECTS_NAME,
                () -> binder.bind(PROJECTS_NAME, Bindable.listOf(String.class)).orElse(List.of()));
        if (names.isEmpty()) {
            throw missing(PROJECTS_NAME);
        }
        // Spring takes the numbers of one place only, and a project of the other would be missing without a word.
        var numbered = values.keySet().stream().filter(name -> name.startsWith(PROJECTS_NAME + "[")).count();
        if (numbered > 0 && numbered != names.size()) {
            throw new BadSetting(PROJECTS_NAME + " has numbers in two places. Write all of them in one.");
        }
        var projects = new ArrayList<ProjectId>();
        for (var name : names) {
            var place = PROJECTS_NAME + ", entry " + (projects.size() + 1) + ", ";
            ProjectId project;
            try {
                project = new ProjectId(name);
            } catch (IllegalArgumentException _) {
                throw new BadSetting(place + "must be a project identifier: 1 to 63 characters, only a-z, 0-9 and"
                        + " hyphens, with a letter or digit first and last.");
            }
            if (projects.contains(project)) {
                throw new BadSetting(place + "is there twice.");
            }
            projects.add(project);
        }
        return List.copyOf(projects);
    }
}
