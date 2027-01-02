// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import dev.ocelle.kiblet.core.WaitingReport.Decision;
import dev.ocelle.kiblet.core.WaitingReport.Shown;
import dev.ocelle.kiblet.core.map.Item;
import dev.ocelle.kiblet.core.map.ItemId;
import dev.ocelle.kiblet.core.map.ItemKind;
import dev.ocelle.kiblet.core.map.MapView;
import dev.ocelle.kiblet.core.source.Cause;
import dev.ocelle.kiblet.core.source.Compare;
import dev.ocelle.kiblet.core.source.EntryId;
import dev.ocelle.kiblet.core.source.Page;
import dev.ocelle.kiblet.core.source.Point;
import dev.ocelle.kiblet.core.source.QuestionId;
import dev.ocelle.kiblet.core.source.RecordReader;
import dev.ocelle.kiblet.core.source.Report;
import dev.ocelle.kiblet.core.source.Report.Differs;
import dev.ocelle.kiblet.core.source.Source;
import dev.ocelle.kiblet.core.source.SourceKey;
import dev.ocelle.kiblet.core.source.Standing;
import dev.ocelle.kiblet.core.source.Standing.How;
import dev.ocelle.kiblet.core.source.StandingsText;
import dev.ocelle.kiblet.core.store.KnownRecord;
import dev.ocelle.kiblet.core.store.KnownSource;
import dev.ocelle.kiblet.core.store.LastReport;
import dev.ocelle.kiblet.core.store.Noticed;
import dev.ocelle.kiblet.core.store.OwnerChanges;
import dev.ocelle.kiblet.core.store.OwnerView;
import dev.ocelle.kiblet.core.store.ProjectChanges;
import dev.ocelle.kiblet.core.store.ProjectView;
import dev.ocelle.kiblet.core.store.ReportKind;
import dev.ocelle.kiblet.core.store.SourceState;
import dev.ocelle.kiblet.core.store.VisibleReport;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * What the desks show and store about the records of the configured sources, and which report an entry has. The
 * rules are the tables of {@code kitty-specs/kiblet-source-01MAZQEN/data-model.md}.
 */
final class Records {

    static final Differs NOTHING = new Differs(false, false, List.of(), List.of(), List.of());

    /** In the order in which they were given. */
    private final Map<SourceKey, Source> sources = new LinkedHashMap<>();

    Records(Collection<Source> configured) {
        for (var source : configured) {
            if (sources.put(source.key(), source) != null) {
                throw new IllegalArgumentException("Two sources are the same: " + source.key().name());
            }
        }
    }

    /** In the order of the settings. */
    List<SourceKey> configured() {
        return List.copyOf(sources.keySet());
    }

    boolean has(SourceKey source) {
        return sources.containsKey(source);
    }

    /**
     * Whether an answer in the other source counts in this configured one too. Both have the same project setting, and
     * a source over other files shares its answers only when it is no longer configured. A source that is open to
     * public projects takes nothing from one that is, or can have been, closed to them. Only over the same files the
     * answers of a source that is no longer configured stay. So public projects can notice a no of a closed source
     * that is gone: they can read its text in these files anyway.
     */
    boolean sharesAnswers(SourceKey source, SourceKey other) {
        if (source.equals(other)) {
            return true;
        }
        boolean isOpen = sources.get(source).publicProjects();
        boolean sameFiles = source.address().equals(other.address()) && source.branch().equals(other.branch())
                && source.folder().equals(other.folder());
        return source.project().equals(other.project()) && (has(other)
                ? sameFiles && (!isOpen || sources.get(other).publicProjects()) : sameFiles || !isOpen);
    }

    /** An entry with its text read. */
    record Kept(Noticed entry, StandingsText says) {

        static Kept of(Noticed entry) {
            return new Kept(entry, StandingsText.read(entry.standings()));
        }

        /** How the record stands, without {@code given}, which belongs to the report of the entry. */
        List<Standing> standings() {
            return says.standings().stream()
                    .map(s -> new Standing(s.point(), s.how(), s.reasons(), false)).toList();
        }

        Page page() {
            return new Page(entry.file(), entry.revision(), entry.text());
        }

        boolean hasNoFile() {
            return Records.hasNoFile(says.standings());
        }
    }

    /** How the points of a record stand, for the questions about reports. */
    record Stand(Map<Point, How> hows, boolean hasNoFile) {

        static Stand of(List<Standing> standings) {
            var hows = new HashMap<Point, How>();
            standings.forEach(standing -> hows.put(standing.point(), standing.how()));
            return new Stand(hows, Records.hasNoFile(standings));
        }

        boolean hasList() {
            return hows.size() > 1;
        }

        Set<Point> decisions() {
            return hows.keySet().stream().filter(point -> !point.equals(Point.WHOLE)).collect(Collectors.toSet());
        }

        /** Whether it counts and a report speaks about it: a decision of the list, or a record without a list. */
        boolean isOffered(Point point) {
            return hows.get(point) == How.COUNTS && !(hasList() && point.equals(Point.WHOLE));
        }

        /** What agents have since this report, as points of the record as it stands now. */
        Set<Point> given(StandingsText reported) {
            return in(reported, Standing::given);
        }

        /** What counted in this report, as points of the record as it stands now. */
        Set<Point> counted(StandingsText reported) {
            var then = of(reported.standings());
            return in(reported, standing -> then.isOffered(standing.point()));
        }

        /**
         * If the list is new, what held for the whole record holds for each decision. A decision that is no longer
         * in the text becomes the whole record.
         */
        private Set<Point> in(StandingsText reported, Predicate<Standing> wanted) {
            var points = reported.standings().stream().filter(wanted).map(Standing::point).toList();
            if (!points.isEmpty() && reported.standings().size() == 1 && hasList()) {
                return decisions();
            }
            return points.stream().map(point -> hows.containsKey(point) ? point : Point.WHOLE)
                    .collect(Collectors.toSet());
        }

        /** Whether exactly that counts now what counted in the last report. If not, that report is held. */
        boolean countsAsIn(StandingsText reported) {
            var counted = counted(reported);
            // The whole record stands for decisions that are no longer in the text.
            return hows.keySet().stream().allMatch(point -> counted.contains(point) ? hows.get(point) == How.COUNTS
                    : !isOffered(point));
        }

        /**
         * A decision that is no longer in the text has ended if the record counts without it. While there is no
         * file, nobody can say so.
         */
        boolean hasEnded(Point point) {
            return switch (hows.get(point)) {
                case NO_LONGER_COUNTS, NOT_ACCEPTED_YET, LEFT_OUT -> true;
                case COUNTS -> !isOffered(point) && !hasNoFile;
                case WAITS -> false;
            };
        }
    }

    private static boolean hasNoFile(List<Standing> standings) {
        return standings.getFirst().reasons().stream().anyMatch(cause -> cause.kind() == Cause.Kind.NO_FILE);
    }

    // The next entry

    /** What an entry about a record says, and the report that is due with it. */
    record Next(Page page, StandingsText says, Optional<ReportKind> report) {

        /**
         * @param now how the record stands
         * @param earlier the question before the file was gone
         * @param last the last entry with a report
         */
        static Next of(Page page, List<Standing> now, Optional<QuestionId> earlier, Optional<Noticed> last) {
            var stand = Stand.of(now);
            var reported = last.map(Kept::of);
            var given = reported.map(kept -> stand.given(kept.says())).orElse(Set.of());
            var differs = reported.map(kept -> differs(kept, page, now)).orElse(NOTHING);
            var report = due(differs, stand, given, reported);
            if (report.isEmpty()) {
                return new Next(page, new StandingsText(now, NOTHING, earlier), report);
            }
            var standings = now.stream().map(s -> new Standing(s.point(), s.how(), s.reasons(),
                    stand.isOffered(s.point()) || s.how() == How.WAITS && given.contains(s.point()))).toList();
            return new Next(page, new StandingsText(standings, differs, earlier), report);
        }

        Noticed entry(Supplier<UUID> ids, int number, Optional<QuestionId> question) {
            return new Noticed(new EntryId(ids.get()), number, page.file(), page.revision(), page.text(),
                    says.write(), report, question);
        }
    }

    /** The table "Which report". */
    private static Optional<ReportKind> due(Differs differs, Stand now, Set<Point> given, Optional<Kept> reported) {
        boolean words = differs.title() || differs.pageStatus()
                || !differs.sections().isEmpty() || !differs.decisions().isEmpty();
        if (words && now.hasNoFile() && now.hows().get(Point.WHOLE) != How.LEFT_OUT) {
            // After a yes agents keep the last report with its words: nobody was asked about others. So it stays the
            // last one while they are asked about it again.
            return Optional.empty();
        }
        long ended = given.stream().filter(now::hasEnded).count();
        if (now.hows().keySet().stream().anyMatch(now::isOffered)) {
            if (given.isEmpty()) {
                return Optional.of(ReportKind.NEW);
            }
            return words || ended > 0 || !now.countsAsIn(reported.orElseThrow().says())
                    ? Optional.of(ReportKind.CHANGED) : Optional.empty();
        }
        if (ended == 0) {
            return Optional.empty();
        }
        return Optional.of(ended == given.size() ? ReportKind.NO_LONGER_COUNTS : ReportKind.CHANGED);
    }

    private static Differs differs(Kept reported, Page page, List<Standing> now) {
        var pages = Compare.pages(reported.page(), page);
        var before = Stand.of(reported.says().standings());
        var standings = new ArrayList<Integer>();
        for (var standing : now.subList(1, now.size())) {
            var how = before.hows().get(before.hasList() ? standing.point() : Point.WHOLE);
            if (how != null && how != standing.how()) {
                standings.add(standing.point().decision().getAsInt());
            }
        }
        return new Differs(pages.title(), pages.pageStatus(), pages.sections(), pages.decisions(), standings);
    }

    // Lists

    /**
     * The reports that wait for a project, sorted by source as configured, then by number, without what the owner
     * refused.
     */
    List<WaitingReport> reports(Project project, List<VisibleReport> visible, Map<SourceKey, Set<Integer>> refused) {
        var order = List.copyOf(sources.keySet());
        var withheld = new HashMap<SourceKey, Withheld>();
        return visible.stream().filter(report -> !report.dealtWith() && isListed(project, report))
                .sorted(Comparator.comparing((VisibleReport report) -> order.indexOf(report.source()))
                        .thenComparing(report -> report.reported().number()))
                .map(report -> toProject(report, withheld.computeIfAbsent(report.source(),
                        source -> withheld(source, refused))))
                .toList();
    }

    private Withheld withheld(SourceKey source, Map<SourceKey, Set<Integer>> refused) {
        return new Withheld(refused.entrySet().stream().filter(entry -> sharesAnswers(source, entry.getKey()))
                .flatMap(entry -> entry.getValue().stream()).collect(Collectors.toSet()));
    }

    private WaitingReport toProject(VisibleReport report, Withheld withheld) {
        var last = Kept.of(report.reported());
        var now = Kept.of(report.newest());
        boolean sameWords = sameWords(last, now);
        var told = sameWords ? now : last;
        var text = told.page().adr();
        return withheld.from(waiting(last, shown(sources.get(report.source()), told, text, now), Optional.empty()),
                text, now.standings(), sameWords);
    }

    /** Marks a report that the project can list, or could before it was dealt with. */
    void dealtWith(Project project, ProjectChanges changes, Instant at, Identity by, EntryId report) {
        named(project, changes, report);
        changes.dealtWith(at, by, report);
    }

    /** What a proposal from this report is made from: its record. */
    List<Item> madeFrom(Project project, ProjectView view, Optional<EntryId> report) {
        return report.map(id -> named(project, view, id))
                .map(last -> List.of(new Item(ItemKind.RECORD, ItemId.ofRecord(last.source(), last.number()))))
                .orElse(List.of());
    }

    /**
     * A report that an agent names, whether it was dealt with or not. The store is asked only about sources that the
     * project may list, so a report of another one is the same to it as one that does not exist. Then it gives another
     * report. It says itself whether the report is offered, by the rule of the list. So a report that is held back is
     * answered like a made-up one, whatever its size.
     */
    private LastReport named(Project project, ProjectView view, EntryId report) {
        var among = sources.values().stream().filter(source -> isFor(project, source)).map(Source::key)
                .collect(Collectors.toSet());
        return view.report(among, report)
                .filter(last -> isFor(project, last.source()) && last.mayBeNamed())
                .filter(last -> last.id().equals(report))
                .orElseThrow(() -> new Refused(new Reason.UnknownReport(report)));
    }

    private boolean isListed(Project project, VisibleReport report) {
        return isFor(project, report.source())
                && Offer.holds(report.reported().standings(), report.newest().standings());
    }

    private boolean isFor(Project project, SourceKey key) {
        var source = sources.get(key);
        return source != null && isFor(project, source);
    }

    private static boolean isFor(Project project, Source source) {
        return source.key().project().map(project.id()::equals).orElse(true)
                && (source.publicProjects() || !project.isPublic());
    }

    /** The configured sources in their order, also one that was never read. */
    List<SourceView> sources(List<KnownSource> stored) {
        return sources.values().stream().map(source -> view(source, stored.stream()
                .filter(known -> known.key().equals(source.key())).findFirst()
                .orElseGet(() -> new KnownSource(source.key(), Optional.empty(), List.of())))).toList();
    }

    private static SourceView view(Source source, KnownSource known) {
        var questions = new ArrayList<SourceView.Question>();
        var reports = new ArrayList<WaitingReport>();
        for (var record : known.records().stream()
                .sorted(Comparator.comparingInt((KnownRecord r) -> r.newest().number())).toList()) {
            var newest = record.newest();
            newest.question().filter(question -> !record.answers().containsKey(question))
                    .ifPresent(question -> questions.add(question(source, question, record)));
            record.reported().filter(reported -> waitsForSomeone(source, record)
                            && Offer.holds(reported.standings(), newest.standings()))
                    .ifPresent(reported -> reports.add(toOwner(source, Kept.of(reported), Kept.of(newest),
                            record.reportedAt())));
        }
        var state = known.state();
        return new SourceView(source.key().name(), state.flatMap(SourceState::revision),
                state.flatMap(SourceState::readSince), state.flatMap(SourceState::failure),
                state.flatMap(SourceState::failingSince),
                state.map(s -> StandingsText.readMessages(s.messages())).orElse(List.of()), questions, reports);
    }

    /** The owner's mark ends the wait for all. So does that of the one project that the source is for. */
    private static boolean waitsForSomeone(Source source, KnownRecord record) {
        return record.marks().stream()
                .noneMatch(mark -> mark.project().isEmpty() || mark.project().equals(source.key().project()));
    }

    void dealtWith(OwnerChanges changes, Instant at, EntryId report) {
        boolean isListed = changes.sources().stream().filter(known -> has(known.key()))
                .flatMap(known -> known.records().stream())
                .anyMatch(record -> record.reported()
                        .filter(r -> r.id().equals(report)
                                && Offer.holds(r.standings(), record.newest().standings())).isPresent());
        if (!isListed) {
            throw new Refused(new Reason.UnknownReport(report));
        }
        changes.dealtWith(at, report);
    }

    private static WaitingReport toOwner(Source source, Kept last, Kept now, Optional<Instant> since) {
        return waiting(last, shown(source, sameWords(last, now) ? now : last, now), since);
    }

    /**
     * @param shown the words that were reported; as they are written now if only their form or place has changed
     */
    private static WaitingReport waiting(Kept last, Shown shown, Optional<Instant> since) {
        return new WaitingReport(last.entry().id(),
                new Report(last.entry().report().orElseThrow(), last.says().differs()), shown, since);
    }

    private static boolean sameWords(Kept last, Kept now) {
        return Compare.pages(last.page(), now.page()).equals(NOTHING);
    }

    private static Shown shown(Source source, Kept kept, Kept reasons) {
        return shown(source, kept, kept.page().adr(), reasons);
    }

    /**
     * All of {@code kept}, but why a decision is unclear is taken from {@code reasons}.
     *
     * @param text that of {@code kept}; empty if today's rules cannot read it
     */
    private static Shown shown(Source source, Kept kept, Optional<RecordReader.Adr> text, Kept reasons) {
        var entry = kept.entry();
        return new Shown(source.key().name(), entry.number(), Optional.of(Page.title(text, entry.number())),
                decisions(kept, reasons), entry.revision(), entry.file(), Optional.of(entry.text()),
                source.link(entry.revision(), entry.file()));
    }

    /**
     * An item of the overview as its newest entry says. The link is made by a source that reads the place now, also if
     * the entry came by a source with another name.
     */
    OverviewItem item(OwnerView view, MapView.ItemRow row, boolean withText) {
        var newest = Kept.of(view.newest(row.shownFrom(), row.number()).orElseThrow());
        var entry = newest.entry();
        var link = sources.values().stream()
                .filter(source -> ItemId.ofRecord(source.key(), row.number()).equals(row.item().id())).findFirst()
                .map(source -> source.link(entry.revision(), entry.file()));
        return new OverviewItem(row.item(), row.rules(), new OverviewItem.OfRecord(row.number(),
                row.shownFrom().name(), row.inSettings(), Page.title(newest.page().adr(), row.number()), entry.file(),
                link, decisions(newest, newest), entry.revision(), Optional.of(entry.text()).filter(_ -> withText)));
    }

    /** How the decisions of {@code kept} stand, or the whole record if it has none. */
    private static List<Decision> decisions(Kept kept, Kept reasons) {
        var standings = kept.standings();
        return standings.stream().skip(standings.size() > 1 ? 1 : 0).map(standing -> {
            var replacedBy = new TreeSet<Integer>();
            if (standing.how() == How.NO_LONGER_COUNTS) {
                for (var from : List.of(standings.getFirst(), standing)) {
                    from.reasons().stream().filter(cause -> cause.kind() == Cause.Kind.REPLACED)
                            .forEach(cause -> replacedBy.add(cause.other().orElseThrow()));
                }
            }
            return new Decision(standing.point(), standing.how(), List.copyOf(replacedBy),
                    unclear(standing, reasons), Optional.empty());
        }).toList();
    }

    /**
     * Why a point was unclear that counts all the same, which only a person's yes can do. A point that waits or was
     * left out gives nothing. That it was left out before was never unclear.
     *
     * <p>The entry can have another list than the point is from. A decision that is not in it stands as the whole
     * record does, so it gets the reasons of the whole record. The whole record gets those of each decision that
     * counts. A decision that is only in the entry adds nothing to another decision.
     */
    private static List<WaitingReport.Why> unclear(Standing shown, Kept entry) {
        if (shown.how() != How.COUNTS) {
            return List.of();
        }
        return entry.standings().stream()
                .filter(standing -> standing.how() == How.COUNTS && (standing.point().equals(Point.WHOLE)
                        || shown.point().equals(Point.WHOLE) || standing.point().equals(shown.point())))
                .flatMap(standing -> standing.reasons().stream())
                .filter(cause -> cause.kind() != Cause.Kind.LEFT_OUT_BEFORE).distinct()
                .map(cause -> why(cause, entry.entry().number())).toList();
    }

    private static WaitingReport.Why why(Cause cause, int number) {
        if (cause.kind() == Cause.Kind.MANY || cause.sentence().isEmpty()) {
            return new WaitingReport.Why(cause.kind(), OptionalInt.empty(), Optional.empty());
        }
        return new WaitingReport.Why(cause.kind(), OptionalInt.of(cause.other().orElse(number)), cause.sentence());
    }

    // Questions

    private static SourceView.Question question(Source source, QuestionId id, KnownRecord record) {
        var newest = Kept.of(record.newest());
        var about = newest.standings().stream().filter(standing -> standing.how() == How.WAITS).toList();
        // A yes to a missing file is also about what was still open before, so that is shown too.
        boolean allOpen = !newest.hasNoFile()
                || newest.says().earlierQuestion().filter(record.answers()::containsKey).isEmpty();
        var reasons = new ArrayList<SourceView.Why>();
        for (var standing : about) {
            for (var cause : standing.reasons()) {
                var words = cause.kind().words(cause.other());
                var shown = switch (cause.kind()) {
                    case NO_FILE -> Optional.of(words + whatAYesDoes(record, newest));
                    // Without a file it is said once, about the last report: only that comes back with a yes.
                    case LEFT_OUT_BEFORE -> newest.hasNoFile() ? Optional.of(Cause.REPORT_LEFT_OUT)
                            .filter(_ -> standing.point().equals(Point.WHOLE)) : Optional.of(words);
                    default -> Optional.of(words).filter(_ -> allOpen);
                };
                shown.ifPresent(why -> reasons.add(new SourceView.Why(standing.point(), why, cause.sentence())));
            }
        }
        var differs = record.reported().map(reported -> differs(Kept.of(reported), newest.page(), newest.standings()))
                .orElse(NOTHING);
        return new SourceView.Question(id, newest.entry().id(), about.stream().map(Standing::point).toList(), reasons,
                differs, shown(source, newest, newest),
                otherWordsReported(record, newest).map(last -> shown(source, last, last)),
                record.askedAt().orElseThrow());
    }

    /** For the question about a missing file. */
    private static String whatAYesDoes(KnownRecord record, Kept newest) {
        if (countedInReport(record, newest).isEmpty()) {
            return " A yes gives agents nothing.";
        }
        return " A yes gives agents again what was last reported." + (otherWordsReported(record, newest).isEmpty() ? ""
                : " The text shown here is newer: it is not that text.");
    }

    /**
     * The last report, if there is no file, a yes gives it to agents again, and its words are not the newest ones.
     * With the same words agents get the newest text, see {@link #toProject}.
     */
    private static Optional<Kept> otherWordsReported(KnownRecord record, Kept newest) {
        return record.reported().map(Kept::of)
                .filter(_ -> newest.hasNoFile() && !countedInReport(record, newest).isEmpty())
                .filter(last -> !sameWords(last, newest));
    }

    /** What counted in the last report, as points of the record as it stands now. */
    private static Set<Point> countedInReport(KnownRecord record, Kept newest) {
        return record.reported().map(reported -> Stand.of(newest.standings()).counted(Kept.of(reported).says()))
                .orElse(Set.of());
    }

    /**
     * Lets the points in question count, or leaves them out, and stores the report that follows from it.
     *
     * @param seen the entry that the owner was shown
     */
    void answer(OwnerChanges changes, Instant at, Supplier<UUID> ids, QuestionId question, EntryId seen, boolean yes) {
        for (var source : changes.sources()) {
            for (var record : has(source.key()) ? source.records() : List.<KnownRecord>of()) {
                var before = record.answers().get(question);
                if (before != null) {
                    throw new Refused(new Reason.QuestionAnswered(before));
                }
                if (record.newest().question().equals(Optional.of(question))) {
                    if (!record.newest().id().equals(seen)) {
                        throw new Refused(new Reason.RecordChanged());
                    }
                    changes.answer(at, source.key(), answered(ids, record, yes), yes);
                    return;
                }
            }
        }
        throw new Refused(new Reason.UnknownQuestion(question));
    }

    private static Noticed answered(Supplier<UUID> ids, KnownRecord record, boolean yes) {
        var newest = Kept.of(record.newest());
        // Without a file a yes gives back only what agents had; the whole record counts if any of it does.
        var counted = countedInReport(record, newest);
        var now = newest.standings().stream().map(standing -> {
            if (standing.how() != How.WAITS) {
                return standing;
            }
            boolean counts = yes && (!newest.hasNoFile() || counted.contains(standing.point())
                    || standing.point().equals(Point.WHOLE) && !counted.isEmpty());
            return new Standing(standing.point(), counts ? How.COUNTS : How.LEFT_OUT, standing.reasons(), false);
        }).toList();
        return Next.of(newest.page(), now, newest.says().earlierQuestion(), record.reported())
                .entry(ids, record.newest().number(), record.newest().question());
    }
}
