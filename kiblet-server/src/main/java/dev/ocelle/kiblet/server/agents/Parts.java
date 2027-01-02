// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.agents;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;

/**
 * Divides a long answer. Nothing is kept for the next part: the value for it is made of what is shown, so the parts
 * together are the whole, or the agent is told that they are not.
 */
final class Parts {

    private static final int MOST = 20_000;
    private static final int MOST_IN_ALL = 24_000;
    /** The sentences that are added here are shorter. */
    private static final int ADDED = 300;

    private final String tool;
    private final List<String> entries;
    /** Of each entry, so that one is made again only when it is shown. */
    private final int[] lengths;
    private final int room;
    private final String fingerprint;

    private Parts(String tool, String head, List<String> entries) {
        this.tool = tool;
        this.entries = entries;
        // With an unusually long head, less goes into a part, and there are more of them.
        room = Math.min(MOST, MOST_IN_ALL - ADDED - head.length());
        lengths = new int[entries.size()];
        fingerprint = fingerprint();
    }

    /**
     * Each entry begins on a new line and is never divided. The entries are not joined, and a list can make them when
     * they are asked for.
     *
     * @param tool what the agent calls for the next part
     * @param head stands before every part
     * @param more the value from the last answer, or null for the first part
     */
    static String of(String tool, String head, List<String> entries, String more) {
        return head + new Parts(tool, head, entries).part(more);
    }

    private String part(String more) {
        var from = more == null ? 0 : placeOf(more);
        var to = endFrom(from);
        var part = new StringBuilder();
        if (more != null && from == 0) {
            part.append("\nThis has changed since your last call, or the arguments are different. "
                    + "Here is the beginning again.");
        }
        entries.subList(from, to).forEach(entry -> part.append('\n').append(entry));
        if (from > 0 || to < entries.size()) {
            part.append("\n\nEntries ").append(from + 1).append(" to ").append(to).append(" of ")
                    .append(entries.size()).append('.');
        }
        if (to < entries.size()) {
            part.append(" NOT COMPLETE: call ").append(tool).append(" again with the same arguments and more=\"")
                    .append(valueAt(to)).append("\".");
        }
        return part.toString();
    }

    /** Where the part begins that this value was given for; 0 if it was not given for what is shown now. */
    private int placeOf(String more) {
        for (var place = endFrom(0); place < entries.size(); place = endFrom(place)) {
            if (valueAt(place).equals(more)) {
                return place;
            }
        }
        return 0;
    }

    /** The first entry always goes in, whatever its length. */
    private int endFrom(int from) {
        var size = 0;
        for (var place = from; place < entries.size(); place++) {
            size += 1 + lengths[place];
            if (size > room && place > from) {
                return place;
            }
        }
        return entries.size();
    }

    private String valueAt(int place) {
        return place + "-" + fingerprint;
    }

    /** Of the entries with a line end between them. Also notes their lengths. */
    private String fingerprint() {
        try {
            var digest = MessageDigest.getInstance("SHA-256");
            for (var place = 0; place < lengths.length; place++) {
                var entry = entries.get(place);
                lengths[place] = entry.length();
                if (place > 0) {
                    digest.update((byte) '\n');
                }
                digest.update(entry.getBytes(StandardCharsets.UTF_8));
            }
            return HexFormat.of().formatHex(digest.digest(), 0, 8);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
