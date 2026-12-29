// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.source;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Finds which records a sentence names (section 3.3 of the contract). It gives the words of the sentence, in which
 * a name of a record is one word.
 */
final class Names {

    /** RECORD: names a record of the source. UNKNOWN: names a number or file that is none. MARK: one sign. */
    enum Kind { TEXT, NUMBER, MARK, RECORD, UNKNOWN }

    /** {@code text} is in small letters. {@code number} is -1 if there is none or if it is too large. */
    record Word(Kind kind, String text, int number, boolean sure) {

        boolean is(String... texts) {
            return (kind == Kind.TEXT || kind == Kind.MARK) && List.of(texts).contains(text);
        }

        /** Whether this is the name of a record other than "self". */
        boolean isOther(int self) {
            return kind == Kind.RECORD && number != self;
        }
    }

    private static final String HYPHENS = "-\u2010\u2011\u2012\u2013\u2014#_";
    private static final LinkForm FILE = new LinkForm("{file}");

    /** Paths are compared in the form that a link has, so that no "%XX" must be decoded. */
    private final Map<String, Integer> numbers = new HashMap<>();
    private final Set<String> paths = new TreeSet<>();
    private final Map<String, Set<Integer>> stems = new HashMap<>();
    /** The folder of each record. */
    private final Map<Integer, String> folders = new HashMap<>();
    /** What a link to a record may have as its whole text: the title, also without its number, or the file name. */
    private final Map<Integer, Set<String>> titles = new HashMap<>();
    /** The folder that holds all files, with a "/" at its end if it has a name. */
    private final String folder;

    /** {@code files} are the paths of all files, also of those that are no record. */
    Names(Collection<String> files, Map<Integer, Page> pages, Map<Integer, RecordReader.Adr> records) {
        files.forEach(file -> paths.add(encoded(file)));
        pages.forEach((number, page) -> {
            var path = encoded(page.file());
            numbers.put(path, number);
            stems.computeIfAbsent(stem(path), s -> new TreeSet<>()).add(number);
            folders.put(number, path.substring(0, Math.max(0, path.lastIndexOf('/'))));
            var title = Inline.withoutHidden(Sentences.normal(records.get(number).title()));
            titles.put(number, new HashSet<>(List.of(title, title.substring(title.indexOf(':') + 1).strip(),
                    page.file().substring(page.file().lastIndexOf('/') + 1))));
        });
        folder = paths.stream().map(path -> path.substring(0, path.lastIndexOf('/') + 1))
                .reduce(Names::common).orElse("");
    }

    private static String common(String one, String other) {
        int same = 0;
        for (int i = 0; i < Math.min(one.length(), other.length()) && one.charAt(i) == other.charAt(i); i++) {
            if (one.charAt(i) == '/') {
                same = i + 1;
            }
        }
        return one.substring(0, same);
    }

    /** The words of a sentence in the record "self". */
    List<Word> words(int self, Sentences.Sentence sentence) {
        var words = new ArrayList<Word>();
        int at = 0;
        for (var link : sentence.links()) {
            read(sentence.text().substring(at, link.start()), true, words);
            link(self, sentence.text().substring(link.start(), link.end()), link.target(), words);
            at = link.end();
        }
        read(sentence.text().substring(at), true, words);
        return words;
    }

    private void read(String text, boolean sure, List<Word> words) {
        int i = 0;
        while (i < text.length()) {
            char c = text.charAt(i);
            int from = i++;
            if (Character.isLetter(c)) {
                var word = new StringBuilder().append(c);
                // "superseded_by" is one word.
                while (i < text.length() && (Character.isLetter(text.charAt(i)) || text.charAt(i) == '_'
                        && i + 1 < text.length() && Character.isLetter(text.charAt(i + 1)))) {
                    word.append(text.charAt(i));
                    i++;
                }
                words.add(new Word(Kind.TEXT, lower(word.toString()), -1, false));
            } else if (isDigit(c)) {
                while (i < text.length() && isDigit(text.charAt(i))) {
                    i++;
                }
                boolean whole = i == text.length() || !Character.isLetterOrDigit(text.charAt(i));
                number(number(text.substring(from, i)), whole, sure, words);
            } else if (!Inline.isGap(c)) {
                words.add(new Word(Kind.MARK, String.valueOf(c), -1, false));
            }
        }
    }

    private static String lower(String text) {
        return text.toLowerCase(Locale.ROOT);
    }

    static boolean isDigit(char c) {
        return c >= '0' && c <= '9';
    }

    /** Without zeros at the start; -1 if there are more than nine digits. */
    static int number(String digits) {
        int from = 0;
        while (from < digits.length() - 1 && digits.charAt(from) == '0') {
            from++;
        }
        return digits.length() - from > 9 ? -1 : Integer.parseInt(digits, from, digits.length(), 10);
    }

    /** With "ADR" before it, also "ADR-" and "ADR #", the number names a record. */
    private void number(int number, boolean whole, boolean sure, List<Word> words) {
        int adr = words.size() - 1;
        while (adr >= 0 && words.size() - adr <= 2 && words.get(adr).kind() == Kind.MARK
                && HYPHENS.contains(words.get(adr).text())) {
            adr--;
        }
        if (adr >= 0 && words.get(adr).is("adr")) {
            words.subList(adr, words.size()).clear();
            words.add(whole ? name(number, sure) : name(-1, false));
        } else {
            words.add(new Word(Kind.NUMBER, "", number, false));
        }
    }

    private Word name(int number, boolean sure) {
        return folders.containsKey(number) ? new Word(Kind.RECORD, "", number, sure)
                : new Word(Kind.UNKNOWN, "", -1, false);
    }

    /**
     * A sure link is one name. Any other is its text with the names in it. What only the target names stands
     * behind this text, and also before it, as in "superseded by [the new rule](3.md)". Not before a text that
     * speaks of a replacement itself, as in "[superseded by the new rule](3.md)".
     */
    private void link(int self, String text, String target, List<Word> words) {
        var inside = new ArrayList<Word>();
        read(text, false, inside);
        var path = target.substring(0, end(target));
        var file = path.isEmpty() || isAbsolute(path) ? "" : resolved(self, path);
        var number = numbers.get(file);
        if (number != null && path.equals(target) && target.indexOf('\\') < 0 && isOnly(number, text, inside)) {
            words.add(name(number, true));
            return;
        }
        var named = new LinkedHashSet<Word>();
        if (number != null) {
            named.add(name(number, false));
        } else {
            if (paths.contains(file) || file.startsWith(folder) && file.endsWith(".md")) {
                named.add(name(-1, false));
            }
            byItsForm(target, path, named);
        }
        inside.forEach(named::remove);
        if (!inside.isEmpty() && inside.stream().noneMatch(Replacements::isChange)) {
            words.addAll(named);
        }
        words.addAll(inside);
        words.addAll(named);
    }

    /** Where the path of a target ends. */
    private static int end(String target) {
        int end = 0;
        while (end < target.length() && target.charAt(end) != '#' && target.charAt(end) != '?') {
            end++;
        }
        return end;
    }

    /** A web address, or a path from the root of a site. */
    private static boolean isAbsolute(String path) {
        int colon = path.indexOf(':');
        int slash = path.indexOf('/');
        return slash == 0 || colon >= 0 && (slash < 0 || colon < slash);
    }

    /** Whether the text of a link is only the number, the title or the file name of the record it leads to. */
    private boolean isOnly(int number, String text, List<Word> inside) {
        var known = titles.get(number);
        return inside.size() == 1 && inside.getFirst().number() == number
                || !inside.isEmpty() && (known.contains(text) || known.contains(Sentences.normal(text)));
    }

    /** The records whose number or file name a target has that does not lead to a file of the source. */
    private void byItsForm(String target, String path, Set<Word> named) {
        var inside = new ArrayList<Word>();
        read(Inline.withoutHidden(target), false, inside);
        inside.stream().filter(w -> w.kind() == Kind.RECORD || w.kind() == Kind.UNKNOWN).forEach(named::add);
        int to = path.length();
        while (to > 0 && path.charAt(to - 1) == '/') {
            to--;
        }
        var stem = stem(decoded(path.substring(0, to)));
        stems.getOrDefault(stem, Set.of()).forEach(number -> named.add(name(number, false)));
        int digits = 0;
        while (digits < stem.length() && isDigit(stem.charAt(digits))) {
            digits++;
        }
        if (digits > 0 && stem.startsWith("-", digits) && folders.containsKey(number(stem.substring(0, digits)))) {
            named.add(name(number(stem.substring(0, digits)), false));
        }
    }

    /** The file name without ".md" or ".html". */
    private static String stem(String path) {
        var name = path.substring(path.lastIndexOf('/') + 1);
        int end = name.endsWith(".md") ? name.length() - 3 : name.endsWith(".html") ? name.length() - 5 : name.length();
        return name.substring(0, end);
    }

    /** The path from the root of the repository, or one that is no file if it leads out of it. */
    private String resolved(int self, String path) {
        var file = new StringBuilder(folders.get(self));
        for (var part : decoded(path).split("/")) {
            if (part.equals("..")) {
                if (file.isEmpty()) {
                    return "";
                }
                file.setLength(Math.max(0, file.lastIndexOf("/")));
            } else if (!part.isEmpty() && !part.equals(".")) {
                file.append(file.isEmpty() ? "" : "/").append(part);
            }
        }
        return file.toString();
    }

    private static String encoded(String path) {
        return FILE.link("", path);
    }

    /** A path as it is written in a link, in the form of {@link #encoded}. */
    private static String decoded(String written) {
        var path = new StringBuilder();
        int from = 0;
        for (int i = 0; i < written.length(); i++) {
            boolean octet = written.charAt(i) == '%' && i + 2 < written.length()
                    && Character.digit(written.charAt(i + 1), 16) >= 0
                    && Character.digit(written.charAt(i + 2), 16) >= 0;
            if (octet || written.charAt(i) == '\\') {
                path.append(encoded(written.substring(from, i)));
                if (octet) {
                    int value = Integer.parseInt(written, i + 1, i + 3, 16);
                    path.append(value < 0x80 ? encoded(String.valueOf((char) value))
                            : written.substring(i, i + 3).toUpperCase(Locale.ROOT));
                    i += 2;
                }
                from = i + 1;
            }
        }
        return path.append(encoded(written.substring(from))).toString();
    }
}
