// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.map;

import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.source.Cause;
import dev.ocelle.kiblet.core.source.SourceKey;
import java.util.Objects;
import java.util.UUID;

/**
 * The lasting identifier of an item. That of a record follows from the place that its source reads and from its number
 * alone. So every store gives the same, and it stays when the source gets another name or the file changes.
 *
 * <p>Stored links have it, so its form never changes. It is made of five parts in this order: the project that the
 * source is for, the address, the branch, the folder, the number in decimal digits. Each part is written as its length,
 * a colon and the part as it is, with nothing before, between or after. A source for all projects has a hyphen alone in
 * place of the first. For example {@code 4:shop7:/a/repo4:main3:adr2:12} and {@code -7:/a/repo4:main3:adr2:12}. A
 * length counts {@code char}s. {@link Cause#fingerprint} takes the two bytes of each, the higher one first (UTF-16),
 * and hashes them with MD5 and nothing before them: it is a UUID of version 3, but without a namespace. Identifiers of
 * another kind of item must begin in another way: with neither a digit nor a hyphen.
 */
public record ItemId(UUID value) {

    private static final String ALL_PROJECTS = "-";

    public ItemId {
        Objects.requireNonNull(value, "value");
    }

    /** That of the record with this number in the place that this source reads. */
    public static ItemId ofRecord(SourceKey source, int number) {
        var project = source.project().map(ProjectId::value).map(ItemId::part).orElse(ALL_PROJECTS);
        return new ItemId(UUID.fromString(Cause.fingerprint(project + part(source.address()) + part(source.branch())
                + part(source.folder()) + part(Integer.toString(number)))));
    }

    private static String part(String text) {
        return text.length() + ":" + text;
    }
}
