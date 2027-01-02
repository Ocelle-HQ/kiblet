// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.store;

import dev.ocelle.kiblet.core.Content;
import dev.ocelle.kiblet.core.ExceptionId;
import dev.ocelle.kiblet.core.ExceptionRequest;
import dev.ocelle.kiblet.core.Offer;
import dev.ocelle.kiblet.core.Project;
import dev.ocelle.kiblet.core.RequestTexts;
import dev.ocelle.kiblet.core.RuleId;
import dev.ocelle.kiblet.core.State;
import dev.ocelle.kiblet.core.VersionId;
import dev.ocelle.kiblet.core.source.EntryId;
import dev.ocelle.kiblet.core.source.SourceKey;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * What a project can read.
 *
 * <p>Shared: of the rules it gets only versions for the asker's project or for all projects, in parts. Each question
 * about rules gives some of them and never another. The core joins the parts, so a version may come in several. A
 * version is <em>own</em> if {@link VisibleVersion#proposedByAsker()} is true.
 * <p>Shared: a project that becomes public starts afresh. What it proposed before is not proposed by the asker, as
 * {@link VisibleVersion} says; while it is private, all that it ever proposed is.
 * <p>Adapter: no question about rules reads the text of a version that it does not give. Facts about a rule are read
 * without a text. No row is passed, not even to skip it, of a rule that the asker never proposed for, that never had a
 * yes for it or for all projects, and that the call does not name. So the time of a reply does not show how much others
 * have proposed.
 */
public interface ProjectView {

    /**
     * The asker itself; empty if there is no such project.
     */
    Optional<Project> project();

    /**
     * Shared: each rule with a version for the asker or for all projects that ever had a yes, with only those
     * versions. In no promised order; the core sorts.
     */
    List<VisibleRule> approved();

    /**
     * Shared: the own versions that wait. In no promised order; the core sorts.
     */
    List<VisibleRule> waiting();

    /**
     * Shared: of each rule the newest own version, if it does not wait, each in a {@link VisibleRule} of its own. Of
     * these the {@code most} that were stored last, the last one first. The order of storing decides, never a time. A
     * version in force is among them.
     */
    List<VisibleRule> settled(int most);

    /**
     * Shared: at most one own version that is {@link State#REJECTED} or {@link State#OUTDATED} and whose content has
     * this {@link Content#digest()}. Of several a rejected one before one that has ended, then the one with the
     * smallest text of the rule's identifier, then the highest number.
     */
    Optional<VisibleRule> closedLike(String digest);

    /**
     * Shared: of this rule the versions for the asker or for all projects that ever had a yes, the own ones, and all
     * that are for the asker's project alone; empty if there is none.
     * <p>Adapter: for a rule that has no version for the asker or for all projects it does the same work as for an
     * identifier that does not exist.
     */
    Optional<VisibleRule> rule(RuleId rule);

    /**
     * Shared: this version alone, if {@link #rule} of its rule gives it; else empty.
     * <p>Adapter: for a version that is neither for the asker nor for all projects it does the same work as for an
     * identifier that does not exist.
     */
    Optional<VisibleRule> version(VersionId version);

    /**
     * Shared: rules that may look alike to this text of any kind, most alike first, each once, at most {@code most}.
     * The rule {@code without} counts for nothing: not in the order, nor in what is left out.
     * <p>Shared: a rule is found by its given version, that is the one in force for the asker or for all projects, if
     * the asker is private or the version has a public permission, and by its own versions for the asker or for all
     * projects. A given version is found by its text and reason, an own one also by its search words. All of these find
     * the rule together. Nothing else makes a hit: a rule that shares no word with the text, nor the beginning of one,
     * never comes back. The order and what is left out rest only on these versions and on
     * the order in which they were stored. So two stores that differ only in what is hidden from the asker give the
     * same list.
     * <p>Shared: of each rule one version comes back, whether it has the words or not: the given one, or else the
     * newest own one for the asker or for all projects.
     * <p>Adapter: the order itself is not promised, nor how much of what fits less is left out.
     * {@code core.search} gives one that keeps all this: for equal scores a rule in force comes first, then one that
     * waits, then the rest, each as the asker sees it, and then the rule of which the last stored version that was
     * found is the later one. An entry is stored in the same change as what it is about, and what was
     * stored before there was a search is found too.
     * <p>Adapter: it reads nothing of other rules, and of the rules that it finds only facts without text about hidden
     * versions. What the asker proposed before it became public is hidden too. With SQLite the time grows slowly with how much all projects have stored, by up to about half for a long question with
     * 3,000 hidden proposals. An agent that asks often can notice this, and perhaps single acts. It does not learn
     * whose or what.
     */
    List<VisibleRule> alike(String question, RuleId without, int most);

    /**
     * Shared: each record that has a report which may be named, as {@link #report} says it, also if it was dealt with.
     * A report that is held back is left out. Only of sources with the asker's project or with none. In no promised
     * order; the core sorts.
     * <p>Adapter: as for rules, it does not read what cannot concern the asker, so that the time of a reply does not
     * show how much others have. Nor does it read a text or standings of a record that it leaves out: it looks first
     * at the answer of {@link Offer} that it keeps. So the list takes the same time whatever the size of what is held
     * back.
     */
    List<VisibleReport> reports();

    /**
     * Shared: the last report with this identifier, if it is of a record of one of these sources, also if it was dealt
     * with. For every other identifier, whatever it belongs to (an older report, an entry without a report, a report of
     * a source that is not among these, or nothing), it gives some last report of these sources in its place: the same
     * one for all of them, until something is stored. Empty only if these sources have none. So only a whole, equal
     * identifier makes a difference, and neither the answer nor its time shows whether it belongs to a report that is
     * held back. The caller compares the identifier. The core names only sources with the asker's project or with none.
     * <p>Adapter: it does the same work whether it finds the identifier or not, and only ever looks for one that is
     * equal. It looks only among the reports of these sources, never by the identifier alone. It reads no text of a
     * record, no standings, which can be as long, and no mark. So it asks {@link Offer} when it stores an entry, also
     * that of an answer, and keeps what that says.
     */
    Optional<LastReport> report(Set<SourceKey> among, EntryId report);

    /**
     * Shared: the numbers of the records of which an entry was ever stored by {@link OwnerChanges#answer} with a no,
     * by their source. Only sources with the asker's project or with none, and only those with such a record. It
     * stays so for a record that got a yes or any other entry later, and it is so for one that never had a report. A
     * yes alone, or a question that nobody answered, does not make one.
     * <p>Shared: it gives no text, no question, no person and no time.
     * <p>Adapter: it reads no text of an entry and, as for {@link #reports()}, nothing that cannot concern the asker.
     */
    Map<SourceKey, Set<Integer>> refusedRecords();

    /**
     * Shared: the requests for an exception of the asker that were stored since it last became public, each with its
     * answer and withdrawal, the newest first in the order of storing. <em>Last became public</em> means the newest
     * entry of the history that made the project public from private, also if it is private again now. If there is no
     * such entry, all of them are given. The order of storing decides, never a time.
     * <p>Adapter: here and in the two methods below it reads only what is of the asker, and here no long text, that is
     * none of {@link RequestTexts}.
     */
    List<ExceptionRequest> exceptions();

    /**
     * Shared: the long texts of a request that {@link #exceptions()} gives; empty for every other identifier.
     */
    Optional<RequestTexts> texts(ExceptionId request);

    /**
     * Shared: whether the asker has stored a drift report with this digest since it last became public.
     */
    boolean hasDrift(String digest);
}
