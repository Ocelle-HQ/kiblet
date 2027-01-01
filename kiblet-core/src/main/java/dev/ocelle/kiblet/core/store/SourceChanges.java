// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.store;

import dev.ocelle.kiblet.core.source.EntryId;
import dev.ocelle.kiblet.core.source.SourceKey;
import java.time.Instant;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * What a reading sees and can store. There is no way from here to a rule, an answer or a mark.
 *
 * <p>Shared: a reader writes only its own source, and {@link #known()} gives only that one. Two sources that differ in
 * any part of the key share nothing there.
 *
 * <p>Of the past, {@link #leftOutRecords()} and {@link #past} also give what the <em>siblings</em> of the reader have:
 * the sources with the same project as the reader, or, if it has none, the sources without one, that {@code which}
 * accepts. So the caller says whose answers count.
 *
 * <p>Shared: neither gives anything of a source with another project setting or of one that {@code which} does not
 * accept, and {@code which} is never asked about one with another setting. A source for all projects is no sibling of
 * a source of a project.
 */
public interface SourceChanges {

    /** Everything kept about this source, also what this call has added. */
    KnownSource known();

    /**
     * Shared: the number of each record of which a sibling has an entry that {@link OwnerChanges#answer} stored with a
     * no, also after a later yes. Its value is the identifier of the last entry added for that number in all siblings.
     * So with the same {@code which}, {@link #past} gives the same for that number as long as it is the same. Also
     * what this call has added is there.
     *
     * <p>Adapter: it reads no text of an entry, and passes no row of a source that is no sibling.
     */
    Map<Integer, EntryId> leftOutRecords(Predicate<SourceKey> which);

    /**
     * Shared: gives {@code each} every entry of all siblings about the record with this number, one after the other in
     * the order added, whatever their times and identifiers, each with its source, and with the answer if
     * {@link OwnerChanges#answer} stored it. Nothing for a number without entries. Also what this call has added is
     * there. {@code each} calls nothing of the store. What it throws reaches the caller unchanged.
     *
     * <p>Adapter: it does not hold all entries at once, and passes no row of a source that is no sibling.
     */
    void past(int number, Predicate<SourceKey> which, Consumer<Past> each);

    /**
     * Adds an entry about one record, after all earlier ones. It replaces none, also not one with the same number.
     * {@code at} is when it was noticed; no view gives it back.
     */
    void noticed(Instant at, Noticed entry);

    /**
     * Stores how the readings of this source go. From now on {@link #known()} gives this state. {@code at} is the
     * time of this call; no view gives it back.
     */
    void state(Instant at, SourceState state);
}
