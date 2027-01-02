// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import static java.util.stream.Collectors.toMap;
import static java.util.stream.Collectors.toSet;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Pattern;

/**
 * The rules that apply to a {@link Work}, and what of the work could not be used. Sections 1 and 2 of the contract
 * {@code kitty-specs/kiblet-agents-01MB0V5J/contracts/choosing.md}. A list that could not be used counts as not
 * named, so more rules are given, never fewer.
 *
 * @param kinds the kinds of work of the project
 * @param kindsNotNamed why the kinds of the work count as not named; empty also if none were sent
 * @param filesNotNamed the same for the files
 * @param rules in the order of {@link ProjectDesk#rules}
 * @param exceptions how many exceptions count now, by the version of a rule in {@code rules}; a version without one is
 *     not in it
 */
public record Applying(Set<WorkKind> kinds, Optional<NotNamed> kindsNotNamed, Optional<NotNamed> filesNotNamed,
        List<GivenRule> rules, Map<VersionId, Integer> exceptions) {

    private static final int MAX_KINDS = 50;
    private static final int MAX_FILES = 200;
    private static final int MAX_FILE_CHARACTERS = 1_000;
    private static final int MAX_PARTS = 50;
    /** As in {@code A.java(42)} and {@code A.java[L42]}. In a pattern, {@code [0-9]} means something else. */
    private static final Pattern PLACE = Pattern.compile("[(\\[][lL]?\\d[\\dlL-]*[)\\]]$");
    private static final int SHOWN = 3;
    private static final int SHOWN_CHARACTERS = 200;

    /** Why a list counts as not named. */
    public sealed interface NotNamed {

        record TooMany(int limit) implements NotNamed {}

        /**
         * Kinds that are not on the project's list, or files that cannot be used.
         *
         * @param first the first three of them as sent, each cut after 200 characters
         * @param count how many there are
         */
        record Unusable(List<String> first, int count) implements NotNamed {

            public Unusable {
                first = List.copyOf(first);
            }
        }
    }

    public Applying {
        kinds = Set.copyOf(kinds);
        Objects.requireNonNull(kindsNotNamed, "kindsNotNamed");
        Objects.requireNonNull(filesNotNamed, "filesNotNamed");
        rules = List.copyOf(rules);
        exceptions = Map.copyOf(exceptions);
    }

    static Applying of(Work work, Set<WorkKind> kinds, List<GivenRule> rules) {
        var known = kinds.stream().map(WorkKind::value).collect(toSet());
        var kindsNotNamed = judge(work.kinds(), MAX_KINDS, known::contains);
        var filesNotNamed = judge(work.files(), MAX_FILES, Applying::isUsable);
        Set<String> namedKinds = kindsNotNamed.isPresent() ? Set.of() : Set.copyOf(work.kinds());
        List<PathPattern.Target> files = filesNotNamed.isPresent()
                ? List.of()
                : work.files().stream().map(PathPattern.Target::of).toList();
        var applying = rules.stream().filter(rule -> applies(rule.content(), known, namedKinds, files)).toList();
        return new Applying(kinds, kindsNotNamed, filesNotNamed, applying, Map.of());
    }

    /** With those of these numbers that are of one of the rules. */
    Applying with(Map<VersionId, Integer> given) {
        var ofTheRules = rules.stream().map(GivenRule::version).filter(given::containsKey)
                .collect(toMap(version -> version, given::get));
        return new Applying(kinds, kindsNotNamed, filesNotNamed, rules, ofTheRules);
    }

    private static Optional<NotNamed> judge(List<String> entries, int limit, Predicate<String> isUsable) {
        if (entries.size() > limit) {
            return Optional.of(new NotNamed.TooMany(limit));
        }
        var unusable = entries.stream().filter(isUsable.negate()).toList();
        if (unusable.isEmpty()) {
            return Optional.empty();
        }
        var first = unusable.stream().limit(SHOWN).map(Applying::cut).toList();
        return Optional.of(new NotNamed.Unusable(first, unusable.size()));
    }

    /** Never inside a character: it counts code points. */
    private static String cut(String entry) {
        if (entry.codePointCount(0, entry.length()) <= SHOWN_CHARACTERS) {
            return entry;
        }
        return entry.substring(0, entry.offsetByCodePoints(0, SHOWN_CHARACTERS));
    }

    private static boolean isUsable(String file) {
        if (file.codePointCount(0, file.length()) > MAX_FILE_CHARACTERS || isPattern(file)
                || file.indexOf(',') >= 0) {
            return false;
        }
        var path = file.endsWith("/") ? file.substring(0, file.length() - 1) : file;
        // A pattern for *.java would miss such an entry.
        return !PathPattern.isUnclear(path) && !PLACE.matcher(path).find() && !isInBrackets(path)
                && path.split("/", -1).length <= MAX_PARTS && isPathOfARule(path);
    }

    /** As a whole, as in {@code (src/A.java)}. A folder can be {@code (group)}, so only with a / or . in it. */
    private static boolean isInBrackets(String path) {
        var open = 0;
        for (var index = 0; index < path.length(); index++) {
            var character = path.charAt(index);
            if (character == '(' || character == '[') {
                open++;
            } else if (character == ')' || character == ']') {
                open--;
            }
            if (open == 0) {
                return index > 0 && index == path.length() - 1 && (path.contains("/") || path.contains("."));
            }
        }
        return false;
    }

    /** Comparing two patterns could hide a rule. A {@code \} is no separator of parts here. */
    private static boolean isPattern(String file) {
        return file.chars().anyMatch(character -> "\\*?{".indexOf(character) >= 0);
    }

    /** Whether the core accepts it as a path of a rule: no empty part, {@code .} or {@code ..}, no such character. */
    private static boolean isPathOfARule(String path) {
        try {
            TextRules.check(new Content("text", "reason", null, new Reach.AllProjects(), Set.of(), Set.of(path),
                    List.of()));
            return true;
        } catch (Refused _) {
            return false;
        }
    }

    private static boolean applies(Content content, Set<String> known, Set<String> named,
            List<PathPattern.Target> files) {
        var kinds = content.kinds().stream().map(WorkKind::value).toList();
        var paths = content.paths();
        return (kinds.isEmpty() && paths.isEmpty())
                || (!kinds.isEmpty() && kindsSayYes(kinds, known, named))
                || (!paths.isEmpty() && filesSayYes(paths, files));
    }

    /** A kind that is not on the project's list cannot be judged. */
    private static boolean kindsSayYes(List<String> kinds, Set<String> known, Set<String> named) {
        return named.isEmpty() || kinds.stream().anyMatch(named::contains) || !known.containsAll(kinds);
    }

    private static boolean filesSayYes(Set<String> paths, List<PathPattern.Target> files) {
        if (files.isEmpty()) {
            return true;
        }
        var pattern = PathPattern.of(paths);
        return files.stream().anyMatch(pattern::matches);
    }
}
