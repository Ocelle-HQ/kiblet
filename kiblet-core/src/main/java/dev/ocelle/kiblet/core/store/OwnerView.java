// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.store;

import dev.ocelle.kiblet.core.ExceptionId;
import dev.ocelle.kiblet.core.ExceptionRequest;
import dev.ocelle.kiblet.core.Project;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.RequestTexts;
import dev.ocelle.kiblet.core.Rule;
import dev.ocelle.kiblet.core.RuleId;
import dev.ocelle.kiblet.core.StoredDrift;
import dev.ocelle.kiblet.core.VersionId;
import dev.ocelle.kiblet.core.graph.FeedPosition;
import dev.ocelle.kiblet.core.graph.Part;
import dev.ocelle.kiblet.core.map.MapView;
import dev.ocelle.kiblet.core.source.SourceKey;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * What the owner can read.
 *
 * <p>Shared: a view is what the entries so far give. The state of a version is its newest effect. Its proposer,
 * time and {@code proposedFor} come from its {@code Proposed} entry, its answer from the {@code Approved} or
 * {@code Rejected} entry whose {@code version} it is, its public permission likewise from
 * {@code AllowedInPublic}. A project is as its newest entry says.
 * <p>Shared: text comes back exactly as given, except an unpaired surrogate, and times to the millisecond. The
 * store returns what it has stored, even if the core's rules for new text would refuse it today.
 */
public interface OwnerView {

    /**
     * In no promised order; the core sorts.
     */
    List<Project> projects();

    /**
     * Every rule with every version, in no promised order; the core sorts.
     */
    List<Rule> rules();

    /**
     * Shared: each rule that ever had a yes, with only the versions that did, in no promised order; the core sorts.
     * <p>Adapter: here and in the four methods below it reads no text of a version that it does not give.
     */
    List<Rule> approved();

    /**
     * Shared: this rule with every version; empty if there is none.
     */
    Optional<Rule> rule(RuleId rule);

    /**
     * Shared: this rule with only the versions that wait or are in force, or, if there is none, with the newest; empty
     * if there is no such rule.
     */
    Optional<Rule> now(RuleId rule);

    /**
     * Shared: the rule with this version alone; empty if there is none.
     */
    Optional<Rule> version(VersionId version);

    /**
     * Shared: gives each rule that has a version that waits, with that version alone, one after the other, in no
     * promised order.
     * <p>Adapter: it does not hold them all at once.
     */
    void waiting(Consumer<Rule> each);

    /**
     * Shared: the rules that this text of any kind finds, best first, each once: by the text, the reason and the search
     * words of every version that a rule ever had, in every state. A rule that shares no word with
     * the text, nor the beginning of one, is not found, so a text without a word finds nothing.
     * <p>Adapter: the order is not promised. As in {@link ProjectView#alike}, an entry is stored in the same change as
     * what it is about, and what was stored before there was a search is found too.
     */
    List<RuleId> find(String question);

    /**
     * Shared: every source that has an entry or a state, each as {@link SourceChanges#known()} gives it, in no promised
     * order; the core sorts.
     */
    List<KnownSource> sources();

    /**
     * Shared: the entry of this record of this source that was added last; empty if it has none. Another source that
     * reads the same place has entries of its own.
     * <p>Adapter: it reads the text of no other entry.
     */
    Optional<Noticed> newest(SourceKey source, int number);

    /**
     * Shared: what the owner asks about all rules, what they were made from and where they clash. It is used only
     * during the call, as this view.
     *
     * @param configured the sources of the settings in their order
     */
    MapView map(List<SourceKey> configured);

    /**
     * Shared: what was stored after a position, for a graph: the items whose last entry, and the rules whose last
     * change, lies after it and not after {@link Part#upTo}, each as it stands now. What changes again later comes
     * again. So who asks from {@link FeedPosition#START} on, each time from the {@code upTo} of the part before, until
     * one {@link Part#isNewest}, misses nothing, also if something is stored in between.
     * <p>Shared: a part has at most {@code most} items. It has at most {@code most} rules too, but never only some of
     * those that one act changed. It can have fewer, also none, but its {@code upTo} is always further on unless it
     * {@code isNewest}. A rule changes with each new version and each new state of one.
     * <p>Adapter: others wait for the store meanwhile, so it reads no text, and looks at a limited number of entries of
     * records in one part. With the graph off, nothing calls it.
     *
     * @param configured as for {@link #map}, the same for all parts of one graph
     * @param after from a part of this store
     * @param most at least 1
     */
    Part since(List<SourceKey> configured, FeedPosition after, int most);

    /**
     * Shared: every entry once, complete, in the order added.
     */
    List<Entry> history();

    /**
     * Shared: the requests for an exception of all projects, the newest first in the order of storing.
     * {@link ExceptionRequest#fromBefore()} is true for those that {@link ProjectView#exceptions()} no longer gives to
     * their project.
     * <p>Adapter: it reads no long text.
     */
    List<ExceptionRequest> exceptions();

    /**
     * Shared: the long texts of any request; empty if there is no such request.
     */
    Optional<RequestTexts> texts(ExceptionId request);

    /**
     * Shared: drift reports, the newest first in the order of storing: those of {@code project}, or of all projects if
     * it is empty; only those with a smaller {@link StoredDrift#number()} than {@code before}, if it is given; at most
     * {@code most}. A later report has a greater number, whatever its project, and the number of a report never changes.
     * <p>Adapter: it reads only what it gives.
     */
    List<StoredDrift> drift(Optional<ProjectId> project, Optional<Long> before, int most);
}
