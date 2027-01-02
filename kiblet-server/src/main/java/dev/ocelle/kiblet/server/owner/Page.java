// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.owner;

import dev.ocelle.kiblet.server.problem.Problem;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.ToLongFunction;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** A part of a list. {@code next} is for {@code after}, and null on the last page. */
record Page<T>(List<T> items, String next) {

    /** A page ends before its texts have more, but it has at least one entry. */
    static final int MOST_CHARACTERS = 1_000_000;

    private static final int LIMIT_IF_NONE_IS_SENT = 20;
    private static final int MOST_ENTRIES = 100;
    private static final Pattern DIGITS = Pattern.compile("[0-9]{1,3}");

    /**
     * Where an entry stands in its list: by the number, then by the text. No two entries of a list share it. The next
     * page begins after the place of the last entry, so an entry that leaves the list between two pages moves no other
     * one out of sight. Not so for the search: there the place is only the number of the hit, and a change between two
     * pages can move it.
     */
    record Place(long number, String text) {

        static final Comparator<Place> ORDER =
                Comparator.comparingLong(Place::number).thenComparing(Place::text);

        private String mark(String digest) {
            return Base64.getUrlEncoder().withoutPadding()
                    .encodeToString((digest + " " + number + " " + text).getBytes(StandardCharsets.UTF_8));
        }

        /** Only the very text that {@link #mark} writes, so nothing else passes for a place in this list. */
        private static Place of(String mark, String digest) {
            try {
                var parts = new String(Base64.getUrlDecoder().decode(mark), StandardCharsets.UTF_8).split(" ", 3);
                if (parts.length == 3) {
                    var place = new Place(Long.parseLong(parts[1]), parts[2]);
                    if (place.mark(digest).equals(mark)) {
                        return place;
                    }
                }
            } catch (IllegalArgumentException e) {
                // The same answer as for any other text.
            }
            throw Problem.badRequest();
        }
    }

    /**
     * @param list which list this is, with its filters: a mark of another one would pass over entries unseen
     * @param all every entry of the list, in any order
     * @param characters how much text an entry has
     * @param after as it was sent, or null for the first page
     * @param limit as it was sent, or null
     */
    static <T> Page<T> of(String list, Stream<T> all, Function<T, Place> place, ToLongFunction<T> characters,
            String after, String limit) {
        var most = limit(limit);
        var digest = digest(list);
        var last = after == null ? null : Place.of(after, digest);
        var rest = all.filter(entry -> last == null || Place.ORDER.compare(place.apply(entry), last) > 0)
                .sorted(Comparator.comparing(place, Place.ORDER)).toList();
        return first(rest, most, digest, place, characters);
    }

    /**
     * A page of a list that the store cuts, the newest first: a place is minus the number of its entry.
     *
     * @param list as in {@link #of}
     * @param store gives the entries with a number below the named one, if one is named, the newest first and at most
     *     so many
     * @param number the number of an entry, which grows with each new one and never changes
     */
    static <T> Page<T> newestFirst(String list, BiFunction<Optional<Long>, Integer, List<T>> store,
            ToLongFunction<T> number, ToLongFunction<T> characters, String after, String limit) {
        return cut(list, (last, most) -> store.apply(last.map(place -> -place.number()), most),
                entry -> new Place(-number.applyAsLong(entry), ""), characters, after, limit);
    }

    /**
     * A page of a list of which only the first entries are asked for.
     *
     * @param list as in {@link #of}
     * @param source gives the entries behind the named place, if one is named, in the order of {@link Place#ORDER} and
     *     at most so many
     */
    static <T> Page<T> cut(String list, BiFunction<Optional<Place>, Integer, List<T>> source,
            Function<T, Place> place, ToLongFunction<T> characters, String after, String limit) {
        var asked = asked(list, after, limit);
        return asked.page(source.apply(asked.last(), asked.wanted()), place, characters);
    }

    /**
     * What was asked of a list of which only the first entries are read.
     *
     * @param last the entry with this place was the last of the page before, if there was one
     */
    record Asked(String digest, Optional<Place> last, int most) {

        /** One more than fits, to know whether a page follows. */
        int wanted() {
            return most + 1;
        }

        /** @param found the entries behind the last one in their order, at most as many as wanted */
        <T> Page<T> page(List<T> found, Function<T, Place> place, ToLongFunction<T> characters) {
            return first(found, most, digest, place, characters);
        }
    }

    /** @param list as in {@link #of} */
    static Asked asked(String list, String after, String limit) {
        var most = limit(limit);
        var digest = digest(list);
        return new Asked(digest, Optional.ofNullable(after).map(mark -> Place.of(mark, digest)), most);
    }

    /** The first page of what is left of a list, in its order. */
    private static <T> Page<T> first(List<T> rest, int most, String digest, Function<T, Place> place,
            ToLongFunction<T> characters) {
        var end = 0;
        var length = 0L;
        while (end < Math.min(most, rest.size())) {
            length += characters.applyAsLong(rest.get(end));
            if (end > 0 && length > MOST_CHARACTERS) {
                break;
            }
            end++;
        }
        // A copy: a part of the list would keep the texts of all entries while the page waits for the store.
        return new Page<>(List.copyOf(rest.subList(0, end)),
                end < rest.size() ? place.apply(rest.get(end - 1)).mark(digest) : null);
    }

    <R> Page<R> map(Function<T, R> shape) {
        return new Page<>(items.stream().map(shape).toList(), next);
    }

    /** Short, however long a filter is. */
    private static String digest(String list) {
        try {
            var whole = MessageDigest.getInstance("SHA-256").digest(list.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(whole, 0, 8);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("every Java has SHA-256", e);
        }
    }

    private static int limit(String sent) {
        if (sent == null) {
            return LIMIT_IF_NONE_IS_SENT;
        }
        // Only the usual digits: parseInt also takes a sign and the digits of other scripts.
        if (DIGITS.matcher(sent).matches()) {
            var limit = Integer.parseInt(sent);
            if (limit >= 1 && limit <= MOST_ENTRIES) {
                return limit;
            }
        }
        throw Problem.badRequest();
    }
}
