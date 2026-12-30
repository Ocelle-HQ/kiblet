// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server;

import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.source.LinkForm;
import dev.ocelle.kiblet.core.source.Source;
import dev.ocelle.kiblet.core.source.SourceKey;
import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.convert.DurationStyle;
import org.springframework.core.env.Environment;
import org.springframework.util.unit.DataSize;

/** The settings of the sources. */
record SourceSettings(List<Configured> sources, Path copies, long fetchSize, Duration fetchTime) {

    /**
     * One source.
     *
     * @param secret gives the key for reading, at every reading
     */
    record Configured(Source source, Optional<Supplier<String>> secret, Duration every) {}

    private static final String ALL_SOURCES = "kiblet.sources";
    private static final List<String> NAMES = List.of("name", "address", "branch", "folder", "project",
            "public-projects", "key", "key-file", "links", "every");
    /** A number, and after it the name of a setting. */
    private static final Pattern SETTING = Pattern.compile("([0-9]{1,4})\\.(.+)", Pattern.DOTALL);

    static SourceSettings read(Environment environment) {
        var binder = Binder.get(environment);
        // Spring passes over such a value if there are sources beside it.
        if (!value(binder, ALL_SOURCES).orElse("").isEmpty()) {
            throw new SettingsRefused(ALL_SOURCES + " must not have a value of its own. A source is set with "
                    + ALL_SOURCES + "[0].name and so on.");
        }
        var names = new HashSet<String>();
        var sources = new ArrayList<Configured>();
        numbered(binder).forEach((number, values) -> {
            var source = source(ALL_SOURCES + "[" + number + "].", values);
            if (!names.add(source.source().key().name())) {
                throw new SettingsRefused(ALL_SOURCES + "[" + number + "].name is the name of another source too.");
            }
            sources.add(source);
        });
        return new SourceSettings(List.copyOf(sources), copies(binder), fetchSize(binder), fetchTime(binder));
    }

    /** The values of each source by their names, the sources in the order of their numbers. */
    private static Map<Integer, Map<String, String>> numbered(Binder binder) {
        Map<String, String> all;
        try {
            all = binder.bind(ALL_SOURCES, Bindable.mapOf(String.class, String.class)).orElse(Map.of());
        } catch (RuntimeException e) {
            // Without the cause, as everywhere here: Spring's message can hold the value.
            throw unreadable(ALL_SOURCES);
        }
        var sources = new TreeMap<Integer, Map<String, String>>();
        all.forEach((key, value) -> {
            var setting = SETTING.matcher(key);
            if (!setting.matches()) {
                throw unknown(ALL_SOURCES);
            }
            var number = Integer.parseInt(setting.group(1));
            var name = NAMES.stream().filter(each -> plain(each).equals(plain(setting.group(2)))).findFirst()
                    .orElseThrow(() -> unknown(ALL_SOURCES + "[" + number + "]"));
            if (sources.computeIfAbsent(number, none -> new HashMap<>()).put(name, value) != null) {
                throw new SettingsRefused(ALL_SOURCES + "[" + number + "]." + name + " is set under two spellings.");
            }
        });
        return sources;
    }

    /** An environment variable has neither hyphens nor small letters. */
    private static String plain(String name) {
        return name.replace("-", "").replace(".", "").toLowerCase(Locale.ROOT);
    }

    /** The unknown name is not shown: it can be a key that was written in the wrong place. */
    private static SettingsRefused unknown(String place) {
        return new SettingsRefused(place + " has a setting with a name that Kiblet does not know. The names are: "
                + String.join(", ", NAMES) + ".");
    }

    private static Configured source(String at, Map<String, String> values) {
        var name = needed(at, values, "name");
        identifier(name, at + "name must have");
        var address = needed(at, values, "address");
        var branch = needed(at, values, "branch");
        var folder = needed(at, values, "folder");
        var project = needed(at, values, "project");
        var key = new SourceKey(name, address, branch, folder, project.equals("all")
                ? Optional.empty()
                : Optional.of(identifier(project, at + "project must be all or a project identifier of")));
        var publicProjects = values.getOrDefault("public-projects", "false");
        if (!publicProjects.equals("true") && !publicProjects.equals("false")) {
            throw new SettingsRefused(at + "public-projects must be true or false.");
        }
        return new Configured(new Source(key, publicProjects.equals("true"), links(at, values, address)),
                secret(at, values, address), every(at, values));
    }

    private static String needed(String at, Map<String, String> values, String name) {
        var value = values.getOrDefault(name, "");
        if (value.isBlank()) {
            throw new SettingsRefused(at + name + " is missing.");
        }
        return value;
    }

    private static ProjectId identifier(String text, String wrong) {
        try {
            return new ProjectId(text);
        } catch (IllegalArgumentException e) {
            throw new SettingsRefused(wrong + " 1 to 63 characters, only a-z, 0-9 and hyphens, with a letter or digit"
                    + " first and last.");
        }
    }

    private static Optional<LinkForm> links(String at, Map<String, String> values, String address) {
        var form = values.get("links");
        if (form == null) {
            return onGithub(address).map(LinkForm::new);
        }
        if (!form.contains("{revision}") || !form.contains("{file}")) {
            throw new SettingsRefused(at + "links must hold {revision} and {file}.");
        }
        return Optional.of(new LinkForm(form));
    }

    private static Optional<String> onGithub(String address) {
        URI uri;
        try {
            uri = new URI(address);
        } catch (URISyntaxException e) {
            // The git module says what is wrong with the address.
            return Optional.empty();
        }
        if (!"https".equals(uri.getScheme()) || !"github.com".equalsIgnoreCase(uri.getHost())) {
            return Optional.empty();
        }
        var path = uri.getRawPath().replaceFirst("/$", "").replaceFirst("\\.git$", "");
        return Optional.of("https://github.com" + path + "/blob/{revision}/{file}");
    }

    private static Optional<Supplier<String>> secret(String at, Map<String, String> values, String address) {
        var key = values.get("key");
        var file = values.get("key-file");
        if (key == null && file == null) {
            return Optional.empty();
        }
        var name = at + (file == null ? "key" : "key-file");
        if (key != null && file != null) {
            throw new SettingsRefused(name + " cannot be set together with " + at + "key.");
        }
        if (!address.startsWith("https://")) {
            throw new SettingsRefused(name + " is only for an address with https://.");
        }
        if ((key == null ? file : key).isBlank()) {
            throw new SettingsRefused(name + " is empty.");
        }
        if (key != null) {
            var text = key.strip();
            return Optional.of(() -> text);
        }
        return Optional.of(keyIn(path(file, name)));
    }

    /** Read at every reading, so that a new key needs no restart. */
    private static Supplier<String> keyIn(Path file) {
        return () -> {
            try {
                return Files.readString(file).strip();
            } catch (IOException e) {
                // Without the cause: it names the file, and a key may be written where that name belongs.
                throw new KeyFileNotReadable();
            }
        };
    }

    private static Duration every(String at, Map<String, String> values) {
        var wrong = at + "every must be a time of at least 1 minute, for example 5m.";
        var every = duration(values.getOrDefault("every", "5m"), wrong);
        if (every.compareTo(Duration.ofMinutes(1)) < 0) {
            throw new SettingsRefused(wrong);
        }
        return every;
    }

    private static Path copies(Binder binder) {
        var name = "kiblet.source-copies";
        var folder = value(binder, name).orElse("kiblet-sources");
        // An empty path would be the working folder.
        if (folder.isBlank()) {
            throw new SettingsRefused(name + " must be the name of a folder.");
        }
        return path(folder, name);
    }

    private static long fetchSize(Binder binder) {
        var name = "kiblet.source-fetch.size";
        var wrong = name + " must be a size above 0, for example 200MB.";
        try {
            var bytes = DataSize.parse(value(binder, name).orElse("200MB")).toBytes();
            // A copy may be twice as large.
            if (bytes > 0 && bytes <= Long.MAX_VALUE / 2) {
                return bytes;
            }
        } catch (IllegalArgumentException | ArithmeticException e) {
            throw new SettingsRefused(wrong);
        }
        throw new SettingsRefused(wrong);
    }

    private static Duration fetchTime(Binder binder) {
        var name = "kiblet.source-fetch.time";
        var wrong = name + " must be a time above 0, for example 5m.";
        var time = duration(value(binder, name).orElse("5m"), wrong);
        if (!time.isPositive()) {
            throw new SettingsRefused(wrong);
        }
        return time;
    }

    private static Duration duration(String text, String wrong) {
        try {
            return DurationStyle.detectAndParse(text);
        } catch (IllegalArgumentException | ArithmeticException e) {
            throw new SettingsRefused(wrong);
        }
    }

    private static Path path(String text, String name) {
        try {
            return Path.of(text);
        } catch (InvalidPathException e) {
            throw new SettingsRefused(name + " must be the name of a " + (name.endsWith("file") ? "file." : "folder."));
        }
    }

    private static Optional<String> value(Binder binder, String name) {
        try {
            return Optional.ofNullable(binder.bind(name, String.class).orElse(null));
        } catch (RuntimeException e) {
            throw unreadable(name);
        }
    }

    private static SettingsRefused unreadable(String name) {
        return new SettingsRefused(name + " cannot be read. Look for a ${...} in a value, and for a value given to the"
                + " whole group.");
    }
}
