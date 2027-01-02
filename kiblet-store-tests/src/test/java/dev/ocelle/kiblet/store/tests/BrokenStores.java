// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.tests;

import dev.ocelle.kiblet.core.Content;
import dev.ocelle.kiblet.core.DriftReport;
import dev.ocelle.kiblet.core.ExceptionId;
import dev.ocelle.kiblet.core.ExceptionRequest;
import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.Link;
import dev.ocelle.kiblet.core.Offer;
import dev.ocelle.kiblet.core.Owner;
import dev.ocelle.kiblet.core.Project;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.RequestTexts;
import dev.ocelle.kiblet.core.Rule;
import dev.ocelle.kiblet.core.RuleId;
import dev.ocelle.kiblet.core.State;
import dev.ocelle.kiblet.core.StoredDrift;
import dev.ocelle.kiblet.core.Version;
import dev.ocelle.kiblet.core.VersionId;
import dev.ocelle.kiblet.core.graph.FeedPosition;
import dev.ocelle.kiblet.core.graph.ItemLine;
import dev.ocelle.kiblet.core.graph.Part;
import dev.ocelle.kiblet.core.graph.RuleLine;
import dev.ocelle.kiblet.core.map.Choice;
import dev.ocelle.kiblet.core.map.GroupKey;
import dev.ocelle.kiblet.core.map.Item;
import dev.ocelle.kiblet.core.map.ItemId;
import dev.ocelle.kiblet.core.map.MapView;
import dev.ocelle.kiblet.core.map.Numbers;
import dev.ocelle.kiblet.core.search.Question;
import dev.ocelle.kiblet.core.search.Standing;
import dev.ocelle.kiblet.core.search.Words;
import dev.ocelle.kiblet.core.source.EntryId;
import dev.ocelle.kiblet.core.source.SourceKey;
import dev.ocelle.kiblet.core.store.Act;
import dev.ocelle.kiblet.core.store.Entry;
import dev.ocelle.kiblet.core.store.KnownRecord;
import dev.ocelle.kiblet.core.store.KnownSource;
import dev.ocelle.kiblet.core.store.LastReport;
import dev.ocelle.kiblet.core.store.Noticed;
import dev.ocelle.kiblet.core.store.OwnerChanges;
import dev.ocelle.kiblet.core.store.OwnerView;
import dev.ocelle.kiblet.core.store.Past;
import dev.ocelle.kiblet.core.store.ProjectChanges;
import dev.ocelle.kiblet.core.store.ProjectView;
import dev.ocelle.kiblet.core.store.SourceChanges;
import dev.ocelle.kiblet.core.store.SourceState;
import dev.ocelle.kiblet.core.store.Store;
import dev.ocelle.kiblet.core.store.VisibleReport;
import dev.ocelle.kiblet.core.store.VisibleRule;
import dev.ocelle.kiblet.core.store.VisibleVersion;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.BiFunction;
import java.util.function.BiPredicate;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/** Stores with one mistake each: a memory store with as little changed as possible. */
final class BrokenStores {

    private BrokenStores() {}

    static Supplier<Store> forgetsTheHistory() {
        return wrapped(ForgetsTheHistory::new);
    }

    static Supplier<Store> keepsHalfAChange() {
        return wrapped(KeepsHalfAChange::new);
    }

    static Supplier<Store> forgetsLinks() {
        return wrapped(store -> new Rewrites(store, BrokenStores::withoutLinks));
    }

    static Supplier<Store> forgetsWhatAVersionWasMadeFrom() {
        return wrapped(store -> new Rewrites(store, BrokenStores::withoutItems));
    }

    static Supplier<Store> mixesProjects() {
        return wrapped(MixesProjects::new);
    }

    static Supplier<Store> losesAnEffect() {
        return wrapped(store -> new Rewrites(store, BrokenStores::withoutReplaced));
    }

    static Supplier<Store> answersFromTwoMoments() {
        return wrapped(AnswersFromTwoMoments::new);
    }

    /** Not a wrapper: the memory store itself, with a lock that lets everybody in. */
    static Supplier<Store> runsTwoChangesAtOnce() {
        var place = new MemoryStore.Place(new NoLock());
        return () -> new MemoryStore(place);
    }

    static Supplier<Store> mixesTwoSources() {
        return wrapped(MixesTwoSources::new);
    }

    static Supplier<Store> givesOnlyTheOwnPast() {
        return reading((reader, changes) -> new SourceWrapper(changes) {
            @Override
            public Map<Integer, EntryId> leftOutRecords(Predicate<SourceKey> which) {
                return leftOut(number -> own(reader, pastOf(changes, number, which)), BrokenStores::hasNo);
            }

            @Override
            public void past(int number, Predicate<SourceKey> which, Consumer<Past> each) {
                own(reader, pastOf(changes, number, which)).forEach(each);
            }
        });
    }

    static Supplier<Store> forgetsALeftOutRecordAfterAYes() {
        return leftingOut(past -> hasNo(past) && past.stream().noneMatch(one -> one.answer().orElse(false)));
    }

    static Supplier<Store> leavesARecordOutAfterAYes() {
        return leftingOut(past -> past.stream().anyMatch(one -> one.answer().isPresent()));
    }

    static Supplier<Store> leavesARecordOutForAQuestion() {
        return leftingOut(past -> past.stream().anyMatch(one -> one.entry().question().isPresent()));
    }

    static Supplier<Store> givesTheFirstEntryAsTheValue() {
        return valuing((reader, past) -> past.getFirst().entry().id());
    }

    static Supplier<Store> givesTheNoAsTheValue() {
        return valuing((reader, past) -> past.reversed().stream()
                .filter(one -> one.answer().filter(yes -> !yes).isPresent()).findFirst().orElseThrow().entry().id());
    }

    static Supplier<Store> givesTheLastOfItsOwnSourceAsTheValue() {
        return valuing((reader, past) -> own(reader, past).reversed().stream().findFirst()
                .orElse(past.getLast()).entry().id());
    }

    static Supplier<Store> givesANewValueAtEveryCall() {
        return valuing((reader, past) -> new EntryId(UUID.randomUUID()));
    }

    static Supplier<Store> givesOnlyTheLastOfEachSource() {
        return pasting((reader, past) -> past.stream()
                .filter(one -> past.reversed().stream().filter(other -> other.source().equals(one.source()))
                        .findFirst().orElseThrow().equals(one))
                .toList());
    }

    static Supplier<Store> givesThePastSourceBySource() {
        return pasting((reader, past) -> past.stream()
                .sorted(Comparator.comparing(one -> one.source().name())).toList());
    }

    static Supplier<Store> ordersThePastByIdentifier() {
        return pasting((reader, past) -> past.stream()
                .sorted(Comparator.comparing(one -> one.entry().id().value())).toList());
    }

    static Supplier<Store> givesThePastWithoutTheAnswers() {
        return pasting((reader, past) -> past.stream()
                .map(one -> new Past(one.source(), one.entry(), Optional.empty())).toList());
    }

    static Supplier<Store> givesThePastAsThatOfTheReader() {
        return pasting((reader, past) -> past.stream()
                .map(one -> new Past(reader, one.entry(), one.answer())).toList());
    }

    static Supplier<Store> givesThePastOfAllNumbers() {
        return reading((reader, changes) -> new SourceWrapper(changes) {
            @Override
            public void past(int number, Predicate<SourceKey> which, Consumer<Past> each) {
                NUMBERS.forEach(any -> changes.past(any, which, each));
            }
        });
    }

    static Supplier<Store> givesAPastToANumberWithoutOne() {
        return pasting((reader, past) -> past.isEmpty()
                ? List.of(new Past(reader, new Noticed(new EntryId(new UUID(5, 1)), 1, "docs/none.md", "rev", "", "",
                        Optional.empty(), Optional.empty()), Optional.empty())) : past);
    }

    /** What the reading added is not there: both answers are taken before the function runs. */
    static Supplier<Store> hidesFromAReadingWhatItAddedToThePast() {
        return reading((reader, changes) -> {
            var past = NUMBERS.stream().collect(Collectors.toMap(Function.identity(),
                    number -> pastOf(changes, number, _ -> true)));
            return new SourceWrapper(changes) {
                @Override
                public Map<Integer, EntryId> leftOutRecords(Predicate<SourceKey> which) {
                    return leftOut(number -> accepted(past.get(number), which), BrokenStores::hasNo);
                }

                @Override
                public void past(int number, Predicate<SourceKey> which, Consumer<Past> each) {
                    accepted(past.get(number), which).forEach(each);
                }
            };
        });
    }

    static Supplier<Store> wrapsWhatTheConsumerOfThePastThrows() {
        return reading((reader, changes) -> new SourceWrapper(changes) {
            @Override
            public void past(int number, Predicate<SourceKey> which, Consumer<Past> each) {
                try {
                    changes.past(number, which, each);
                } catch (IllegalArgumentException e) {
                    throw new IllegalStateException("the database failed", e);
                }
            }
        });
    }

    static Supplier<Store> givesTheLeftOutRecordsOfSourcesThatAreNotAccepted() {
        return reading((reader, changes) -> new SourceWrapper(changes) {
            @Override
            public Map<Integer, EntryId> leftOutRecords(Predicate<SourceKey> which) {
                return changes.leftOutRecords(_ -> true);
            }
        });
    }

    /** The records are right, and only their values are not. */
    static Supplier<Store> givesTheLastEntryOfASourceThatIsNotAcceptedAsTheValue() {
        return reading((reader, changes) -> new SourceWrapper(changes) {
            @Override
            public Map<Integer, EntryId> leftOutRecords(Predicate<SourceKey> which) {
                var left = new HashMap<>(changes.leftOutRecords(which));
                left.replaceAll((number, right) -> pastOf(changes, number, _ -> true).getLast().entry().id());
                return left;
            }
        });
    }

    static Supplier<Store> givesThePastOfSourcesThatAreNotAccepted() {
        return reading((reader, changes) -> new SourceWrapper(changes) {
            @Override
            public void past(int number, Predicate<SourceKey> which, Consumer<Past> each) {
                changes.past(number, _ -> true, each);
            }
        });
    }

    /** What it gives is right. */
    static Supplier<Store> asksAboutTheSourcesOfOtherProjects() {
        return reading((reader, changes) -> new SourceWrapper(changes) {
            private final SourceKey other = new SourceKey("n", "a", "b", "f", Optional.of(new ProjectId("other")));

            @Override
            public Map<Integer, EntryId> leftOutRecords(Predicate<SourceKey> which) {
                which.test(other);
                return changes.leftOutRecords(which);
            }

            @Override
            public void past(int number, Predicate<SourceKey> which, Consumer<Past> each) {
                which.test(other);
                changes.past(number, which, each);
            }
        });
    }

    static Supplier<Store> givesTheLeftOutRecordsOfAllProjects() {
        return wrapped(store -> new LeaksTheOtherSettings(store, reader -> true, true, false));
    }

    static Supplier<Store> givesThePastOfAllProjects() {
        return wrapped(store -> new LeaksTheOtherSettings(store, reader -> true, false, true));
    }

    /** An empty project is "for all projects", and not the same as every project. */
    static Supplier<Store> takesASourceForAllForASiblingOfEveryProject() {
        return wrapped(store -> new LeaksTheOtherSettings(store, Optional::isEmpty, true, true));
    }

    /** The records are right; the value of one that a source for all has too is taken from there. */
    static Supplier<Store> takesTheValueFromASourceForAll() {
        return wrapped(store -> new LeaksTheOtherSettings(store, Optional::isEmpty, false, false) {
            @Override
            EntryId value(EntryId right, List<Past> other) {
                return other.isEmpty() ? right : other.getLast().entry().id();
            }
        });
    }

    static Supplier<Store> forgetsAMark() {
        return wrapped(ForgetsAMark::new);
    }

    static Supplier<Store> keepsAnAnswerWithoutTheAnswer() {
        return wrapped(KeepsAnAnswerWithoutTheAnswer::new);
    }

    static Supplier<Store> showsAnotherProjectsReport() {
        return wrapped(ShowsAnotherProjectsReport::new);
    }

    static Supplier<Store> findsAReportOfASourceThatWasNotNamed() {
        return finding((_, _, isLast) -> isLast);
    }

    static Supplier<Store> findsAnOlderReport() {
        return finding((among, source, _) -> among.contains(source));
    }

    static Supplier<Store> givesNoOtherReportInPlaceOfOneThatIsNotThere() {
        return viewed(view -> new ProjectWrapper(view) {
            @Override
            public Optional<LastReport> report(Set<SourceKey> among, EntryId report) {
                return view.report(among, report).filter(last -> last.id().equals(report));
            }
        }, OwnerWrapper::new);
    }

    /** What comes in place must not depend on what was asked. */
    static Supplier<Store> givesTheNextReportInPlaceOfOneThatIsNotThere() {
        return judging((others, report, right) -> right.id().equals(report) ? right : others.stream()
                .filter(last -> last.id().value().compareTo(report.value()) > 0)
                .min(Comparator.comparing(last -> last.id().value())).orElse(right));
    }

    static Supplier<Store> saysOfEveryReportThatItMayBeNamed() {
        return judging((_, _, right) -> new LastReport(right.source(), right.number(), right.id(), true));
    }

    /** As one that stores the answer of the core with the report and never again. */
    static Supplier<Store> keepsWhatWasSaidOfTheEntryWithTheReport() {
        return wrapped(store -> new KnowsTheSources(store, (view, sources) -> new ProjectWrapper(view) {
            @Override
            public Optional<LastReport> report(Set<SourceKey> among, EntryId report) {
                return view.report(among, report).map(right -> sources.stream()
                        .flatMap(source -> source.records().stream()).flatMap(record -> record.reported().stream())
                        .filter(reported -> reported.id().equals(right.id())).findFirst()
                        .map(reported -> new LastReport(right.source(), right.number(), right.id(),
                                Offer.holds(reported.standings(), reported.standings()))).orElse(right));
            }
        }));
    }

    /** As the port once asked for: the core leaves them out too. */
    static Supplier<Store> givesReportsThatMayNotBeNamed() {
        return wrapped(store -> new KnowsTheSources(store, (view, sources) -> new ProjectWrapper(view) {
            @Override
            public List<VisibleReport> reports() {
                var held = sources.stream().filter(source -> source.key().project().isEmpty())
                        .flatMap(source -> source.records().stream().flatMap(record -> record.reported().stream()
                                .filter(last -> !Offer.holds(last.standings(), record.newest().standings()))
                                .map(last -> new VisibleReport(source.key(), last, record.newest(), false))));
                return Stream.concat(view.reports().stream(), held).toList();
            }
        }));
    }

    private interface Judged {
        LastReport instead(List<LastReport> others, EntryId report, LastReport right);
    }

    private static Supplier<Store> judging(Judged judged) {
        return viewed(view -> new ProjectWrapper(view) {
            @Override
            public Optional<LastReport> report(Set<SourceKey> among, EntryId report) {
                var others = view.reports().stream().filter(other -> among.contains(other.source()))
                        .flatMap(other -> view.report(among, other.reported().id()).stream()).toList();
                return view.report(among, report)
                        .map(right -> judged.instead(others, report, right));
            }
        }, OwnerWrapper::new);
    }

    static Supplier<Store> passesOverTheProjectOfASource() {
        return wrapped(PassesOverTheProjectOfASource::new);
    }

    static Supplier<Store> givesTheRefusedRecordsOfAllProjects() {
        return refusing((sources, _) -> refused(sources, record -> hasAnswer(record, false)));
    }

    static Supplier<Store> givesASourceWithoutARefusedRecord() {
        return refusing((sources, right) -> {
            var refused = new HashMap<>(right);
            sources.stream().map(KnownSource::key).filter(key -> key.project().isEmpty())
                    .forEach(key -> refused.putIfAbsent(key, Set.of()));
            return refused;
        });
    }

    /** Every source gets the refused records of all sources that the project may see. */
    static Supplier<Store> mixesTheRefusedRecordsOfTwoSources() {
        return refusing((_, right) -> {
            var all = right.values().stream().flatMap(Set::stream).collect(Collectors.toSet());
            return right.keySet().stream().collect(Collectors.toMap(source -> source, _ -> all));
        });
    }

    static Supplier<Store> forgetsARefusedRecordWithoutAReport() {
        return refusing((sources, right) -> only(right,
                refused(sources, record -> hasAnswer(record, false) && record.reported().isPresent())));
    }

    /** As a store may do that asks only the newest entry. */
    static Supplier<Store> forgetsANoAfterALaterEntry() {
        return refusing((sources, right) -> only(right, refused(sources, record -> record.newest().question()
                .map(record.answers()::get).filter(answer -> !answer.yes()).isPresent())));
    }

    static Supplier<Store> forgetsANoAfterAYes() {
        return refusing((sources, right) -> only(right,
                refused(sources, record -> hasAnswer(record, false) && !hasAnswer(record, true))));
    }

    static Supplier<Store> takesAYesForANo() {
        return refusing((sources, right) -> right.isEmpty()
                ? refused(sources, record -> hasAnswer(record, true)) : right);
    }

    static Supplier<Store> takesAnOpenQuestionForANo() {
        return refusing((sources, right) -> right.isEmpty() ? refused(sources, record -> record.newest().question()
                .filter(question -> !record.answers().containsKey(question)).isPresent()) : right);
    }

    /** In a question it gives the right ones. */
    static Supplier<Store> givesAChangeNoRefusedRecords() {
        return viewed(view -> new ProjectWrapper(view) {
            @Override
            public Map<SourceKey, Set<Integer>> refusedRecords() {
                return view instanceof ProjectChanges ? Map.of() : view.refusedRecords();
            }
        }, OwnerWrapper::new);
    }

    private static boolean hasAnswer(KnownRecord record, boolean yes) {
        return record.answers().values().stream().anyMatch(answer -> answer.yes() == yes);
    }

    private static Map<SourceKey, Set<Integer>> refused(List<KnownSource> sources, Predicate<KnownRecord> wanted) {
        var refused = new HashMap<SourceKey, Set<Integer>>();
        sources.forEach(source -> source.records().stream().filter(wanted).forEach(record ->
                refused.computeIfAbsent(source.key(), _ -> new HashSet<>()).add(record.newest().number())));
        return refused;
    }

    /** Of the sources that the project may see. */
    private static Map<SourceKey, Set<Integer>> only(Map<SourceKey, Set<Integer>> right,
            Map<SourceKey, Set<Integer>> found) {
        found.keySet().retainAll(right.keySet());
        return found;
    }

    /** As a database adapter may do with a text that a column cannot hold. */
    static Supplier<Store> cutsTexts(UnaryOperator<String> cut) {
        return wrapped(store -> new CutsTexts(store, cut));
    }

    static Supplier<Store> givesTheTimeOfTheNewestEntry() {
        return wrapped(GivesTheTimeOfTheNewestEntry::new);
    }

    /** A proposal stays the project's when it becomes public. */
    static Supplier<Store> forgetsThatAPublicProjectStartsAfresh() {
        return wrapped(store -> new MistakesWhose(store, (later, isByAsker) -> true));
    }

    /** Every change of a public project counts as one that made it public. */
    static Supplier<Store> startsAfreshAtEveryChange() {
        return wrapped(store -> new MistakesWhose(store, (later, isByAsker) ->
                isByAsker && (later.isEmpty() || !later.getLast().isPublic())));
    }

    /** What was stored before the project became public stays there. */
    static Supplier<Store> keepsWhatWasBeforePublic() {
        return since((history, asker) -> 0);
    }

    /** What was there before the project became public comes back when it is private again. */
    static Supplier<Store> bringsBackWhatWasBeforeWhenPrivateAgain() {
        return since((history, asker) -> projects(history, asker).values().stream().reduce(false, (_, now) -> now)
                ? becamePublic(history, asker).getLast() : 0);
    }

    static Supplier<Store> countsFromTheFirstTimeInPublic() {
        return since((history, asker) -> becamePublic(history, asker).getFirst());
    }

    static Supplier<Store> countsFromEveryChangeOfAPublicProject() {
        return since((history, asker) -> projects(history, asker).entrySet().stream()
                .filter(Map.Entry::getValue).mapToInt(Map.Entry::getKey).reduce(0, (_, last) -> last));
    }

    /** A project that was public from the start counts as one that became public when it is private once. */
    static Supplier<Store> countsFromTheLastTimeInPrivate() {
        return since((history, asker) -> projects(history, asker).entrySet().stream()
                .filter(project -> !project.getValue() && project.getKey() > 1).mapToInt(Map.Entry::getKey)
                .reduce(becamePublic(history, asker).getLast(), Math::max));
    }

    static Supplier<Store> givesTheRequestsOfAllProjects() {
        return askedByProjects((all, _, view) -> new ProjectWrapper(view) {
            @Override
            public List<ExceptionRequest> exceptions() {
                return all.requests();
            }
        });
    }

    static Supplier<Store> givesTheTextsOfAnyRequest() {
        return askedByProjects((all, _, view) -> new ProjectWrapper(view) {
            @Override
            public Optional<RequestTexts> texts(ExceptionId request) {
                return Optional.ofNullable(all.texts().get(request));
            }
        });
    }

    static Supplier<Store> givesAVersionOfAnotherProject() {
        return askedByProjects((all, _, view) -> new ProjectWrapper(view) {
            @Override
            public Optional<VisibleRule> version(VersionId id) {
                return view.version(id).or(() -> all.rules().stream().flatMap(rule -> rule.versions().stream()
                        .filter(version -> version.id().equals(id))
                        .map(version -> new VisibleRule(rule.id(), List.of(new VisibleVersion(id, version.number(),
                                version.content(), version.state(), false, false)), false, false, false,
                                Optional.empty()))).findFirst());
            }
        });
    }

    static Supplier<Store> givesTheOldestSettledFirst() {
        return viewed(view -> new ProjectWrapper(view) {
            @Override
            public List<VisibleRule> settled(int most) {
                return view.settled(most).reversed();
            }
        }, OwnerWrapper::new);
    }

    static Supplier<Store> givesAnEndedProposalBeforeARejectedOne() {
        return askedByProjects((all, asker, view) -> new ProjectWrapper(view) {
            @Override
            public Optional<VisibleRule> closedLike(String digest) {
                return all.versions().filter(version -> version.state() == State.OUTDATED
                                && version.proposedFor().equals(Optional.of(asker))
                                && version.content().digest().equals(digest))
                        .flatMap(version -> view.version(version.id()).stream()).findFirst()
                        .or(() -> view.closedLike(digest));
            }
        });
    }

    static Supplier<Store> stillWaitsForWhatWasBeforePublic() {
        return askedByProjects((all, asker, view) -> new ProjectWrapper(view) {
            @Override
            public List<VisibleRule> waiting() {
                return all.versions().filter(version -> version.state() == State.WAITING
                                && version.proposedFor().equals(Optional.of(asker)))
                        .flatMap(version -> view.version(version.id()).stream()).toList();
            }
        });
    }

    /** The facts about a rule are then only about the versions that this call gives. */
    static Supplier<Store> knowsOnlyTheGivenVersions() {
        return viewed(view -> new ProjectWrapper(view) {
            @Override
            public List<VisibleRule> waiting() {
                return view.waiting().stream().map(rule -> new VisibleRule(rule.id(), rule.versions(),
                        rule.versions().stream().noneMatch(
                                version -> version.content().reach().equals(new Reach.AllProjects())),
                        rule.firstProposedByAsker() && rule.versions().getFirst().number() == 1, false,
                        Optional.of(rule.versions().getFirst().number()))).toList();
            }
        }, OwnerWrapper::new);
    }

    static Supplier<Store> givesTheOwnerEveryVersionOfAnApprovedRule() {
        return viewed(ProjectWrapper::new, view -> new OwnerWrapper(view) {
            @Override
            public List<Rule> approved() {
                return view.approved().stream().flatMap(rule -> view.rule(rule.id()).stream()).toList();
            }
        });
    }

    static Supplier<Store> givesTheOwnerNothingOfAClosedRule() {
        return viewed(ProjectWrapper::new, view -> new OwnerWrapper(view) {
            @Override
            public Optional<Rule> now(RuleId id) {
                return view.now(id).filter(rule -> rule.versions().stream().anyMatch(version ->
                        version.state() == State.WAITING || version.state() == State.IN_FORCE));
            }
        });
    }

    /** The search that the broken ones change. The contract finds nothing wrong with it. */
    static Supplier<Store> searchesAsItShould() {
        return askedByProjects(Search::new);
    }

    /** Not broken: most shared words first, however rare they are, then by identifier; and never more than two. */
    static Supplier<Store> ranksInItsOwnWay() {
        return askedByProjects((all, asker, view) -> new Search(all, asker, view) {
            @Override
            List<RuleId> ranked(Hits found, Hits everything, int most) {
                return found.rules().stream().sorted(Comparator.comparingLong(found::shared).reversed()
                        .thenComparing(rule -> rule.value().toString())).limit(Math.min(2, most)).toList();
            }
        });
    }

    static Supplier<Store> findsNothingForAProject() {
        return askedByProjects((all, asker, view) -> new Search(all, asker, view) {
            @Override
            List<RuleId> ranked(Hits found, Hits everything, int most) {
                return List.of();
            }
        });
    }

    static Supplier<Store> neverSearchesTheReason() {
        return askedByProjects((all, asker, view) -> new Search(all, asker, view) {
            @Override
            Stream<String> texts(Stored version) {
                return super.texts(version).filter(text -> !text.equals(version.is().content().reason()));
            }
        });
    }

    static Supplier<Store> neverSearchesTheReasonForTheOwner() {
        return findsForTheOwner((_, version) -> Stream.concat(Stream.of(version.content().text()),
                version.searchWords().stream()));
    }

    static Supplier<Store> keepsOnlyTheNewestSearchWords() {
        return askedByProjects((all, asker, view) -> new Search(all, asker, view) {
            @Override
            boolean isFoundBySearchWords(Stored version) {
                return super.isFoundBySearchWords(version) && all.rules().stream()
                        .anyMatch(rule -> isNewest(rule, version.is()));
            }
        });
    }

    static Supplier<Store> keepsOnlyTheNewestSearchWordsForTheOwner() {
        return findsForTheOwner((rule, version) -> Stream.concat(
                Stream.of(version.content().text(), version.content().reason()),
                isNewest(rule, version) ? version.searchWords().stream() : Stream.empty()));
    }

    private static boolean isNewest(Rule rule, Version version) {
        return rule.versions().stream().max(Comparator.comparingInt(Version::number)).orElseThrow().equals(version);
    }

    /** @param texts what a version of a rule is found by */
    private static Supplier<Store> findsForTheOwner(BiFunction<Rule, Version, Stream<String>> texts) {
        return viewed(ProjectWrapper::new, view -> new OwnerWrapper(view) {
            @Override
            public List<RuleId> find(String question) {
                var asked = Question.of(question).words();
                return view.rules().stream().filter(rule -> rule.versions().stream()
                        .flatMap(version -> texts.apply(rule, version)).flatMap(text -> Words.in(text).stream())
                        .anyMatch(word -> asked.stream().anyMatch(one -> one.matches(word)))).map(Rule::id).toList();
            }
        });
    }

    static Supplier<Store> findsAHiddenRule() {
        return askedByProjects((all, asker, view) -> new Search(all, asker, view) {
            @Override
            boolean isFound(Stored version) {
                return true;
            }
        });
    }

    static Supplier<Store> findsAnOwnProposalForAnotherProject() {
        return askedByProjects((all, asker, view) -> new Search(all, asker, view) {
            @Override
            boolean applies(Stored version) {
                return super.applies(version) || isOwn(version);
            }
        });
    }

    static Supplier<Store> findsBySearchWordsOfOthers() {
        return askedByProjects((all, asker, view) -> new Search(all, asker, view) {
            @Override
            boolean isFoundBySearchWords(Stored version) {
                return true;
            }
        });
    }

    static Supplier<Store> findsByTheSource() {
        return askedByProjects((all, asker, view) -> new Search(all, asker, view) {
            @Override
            Stream<String> texts(Stored version) {
                return Stream.concat(super.texts(version), version.is().content().links().stream()
                        .flatMap(link -> switch (link) {
                            case Link.ComesFrom(var text) -> Stream.of(text);
                            case Link.Replaces(_, var part) -> part.stream();
                            default -> Stream.empty();
                        }));
            }
        });
    }

    /** A version that ended like this stays in the index as given. */
    static Supplier<Store> stillFindsWhatWas(State ended) {
        return askedByProjects((all, asker, view) -> new Search(all, asker, view) {
            @Override
            boolean isFound(Stored version) {
                return super.isFound(version) || !isPublic && version.is().state() == ended;
            }
        });
    }

    /** The permission ends with the version. */
    static Supplier<Store> stillFindsWhatWasAllowedInPublic() {
        return askedByProjects((all, asker, view) -> new Search(all, asker, view) {
            @Override
            boolean isFound(Stored version) {
                return super.isFound(version) || isPublic && all.history().stream().map(Entry::act)
                        .anyMatch(new Act.AllowedInPublic(version.is().id())::equals);
            }
        });
    }

    static Supplier<Store> findsWhatWasProposedBeforePublic() {
        return askedByProjects((all, asker, view) -> new Search(all, asker, view) {
            @Override
            boolean isOwn(Stored version) {
                return version.is().proposedFor().equals(Optional.of(asker));
            }
        });
    }

    /** As if the version was stored again with the yes. */
    static Supplier<Store> movesARuleAfterAHiddenYes() {
        return askedByProjects((all, asker, view) -> new Search(all, asker, view) {
            @Override
            long place(Stored version) {
                return version.is().state() == State.IN_FORCE ? version.place() + all.history().size()
                        : version.place();
            }
        });
    }

    /** Among equals by the state that the version really has, also if the project may not know of the yes. */
    static Supplier<Store> ordersEqualsByTheirRealState() {
        return askedByProjects((all, asker, view) -> new Search(all, asker, view) {
            @Override
            List<RuleId> ranked(Hits found, Hits everything, int most) {
                var states = all.rules().stream().collect(Collectors.toMap(Rule::id, rule -> Standing.forOwner(
                        rule.versions().stream().map(Version::state).toList())));
                return found.ranked(found, found.best(), Comparator.comparing(states::get)).stream().limit(most)
                        .toList();
            }
        });
    }

    /** Among equals, what is in force and allowed in public comes first, also if it is for another project only. */
    static Supplier<Store> ordersEqualsByAYesForAnotherProject() {
        return askedByProjects((all, asker, view) -> new Search(all, asker, view) {
            @Override
            List<RuleId> ranked(Hits found, Hits everything, int most) {
                var first = all.rules().stream().filter(rule -> rule.versions().stream().anyMatch(version ->
                        version.state() == State.IN_FORCE && version.publicPermission().isPresent()))
                        .map(Rule::id).collect(Collectors.toSet());
                return found.ranked(found, found.best(), Comparator.comparing(rule -> !first.contains(rule))).stream()
                        .limit(most).toList();
            }
        });
    }

    /** Ranks everything there is and leaves out what is hidden from what comes back. */
    static Supplier<Store> countsOverAllRules() {
        return askedByProjects((all, asker, view) -> new Search(all, asker, view) {
            @Override
            List<RuleId> ranked(Hits found, Hits everything, int most) {
                return everything.ranked(everything, everything.best()).stream().limit(most)
                        .filter(found.rules()::contains).toList();
            }
        });
    }

    static Supplier<Store> weighsAWordByHiddenRules() {
        return askedByProjects((all, asker, view) -> new Search(all, asker, view) {
            @Override
            List<RuleId> ranked(Hits found, Hits everything, int most) {
                return found.ranked(everything, found.best(everything)).stream().limit(most).toList();
            }
        });
    }

    static Supplier<Store> measuresByTheBestHiddenRule() {
        return askedByProjects((all, asker, view) -> new Search(all, asker, view) {
            @Override
            List<RuleId> ranked(Hits found, Hits everything, int most) {
                return found.ranked(found, everything.best(found)).stream().limit(most).toList();
            }
        });
    }

    static Supplier<Store> cutsBeforeItLeavesOutWhatIsHidden() {
        return askedByProjects((all, asker, view) -> new Search(all, asker, view) {
            @Override
            List<RuleId> ranked(Hits found, Hits everything, int most) {
                return everything.ranked(found, found.best()).stream().limit(most)
                        .filter(found.rules()::contains).toList();
            }
        });
    }

    /** {@code key}: what a digest is kept under. */
    static Supplier<Store> findsDrift(BiFunction<ProjectId, String, String> key) {
        var digests = new HashSet<String>();
        return wrapped(store -> new FindsDrift(store, digests, key));
    }

    static Supplier<Store> ordersByTime() {
        var newestTime = Comparator.comparing(ExceptionRequest::at).reversed();
        return viewed(view -> new ProjectWrapper(view) {
            @Override
            public List<ExceptionRequest> exceptions() {
                return view.exceptions().stream().sorted(newestTime).toList();
            }
        }, view -> new OwnerWrapper(view) {
            @Override
            public List<ExceptionRequest> exceptions() {
                return view.exceptions().stream().sorted(newestTime).toList();
            }

            @Override
            public List<StoredDrift> drift(Optional<ProjectId> project, Optional<Long> before, int most) {
                return view.drift(project, before, most).stream()
                        .sorted(Comparator.comparing(StoredDrift::at).reversed()).toList();
            }
        });
    }

    static Supplier<Store> losesAnAnswer() {
        return viewed(ProjectWrapper::new, view -> new OwnerWrapper(view) {
            @Override
            public void answer(Instant at, ExceptionId request, boolean yes) {
                // Forgotten.
            }
        });
    }

    static Supplier<Store> losesAWithdrawal() {
        return viewed(ProjectWrapper::new, view -> new OwnerWrapper(view) {
            @Override
            public void withdraw(Instant at, ExceptionId request) {
                // Forgotten.
            }
        });
    }

    static Supplier<Store> hidesFromAChangeWhatItAdded() {
        return viewed(view -> {
            var before = view.exceptions();
            return new ProjectWrapper(view) {
                @Override
                public List<ExceptionRequest> exceptions() {
                    return before;
                }
            };
        }, OwnerWrapper::new);
    }

    /** Also the questions about some of the rules, which no test about exceptions asks. The rest is from one moment. */
    static Supplier<Store> asksAnewForTheExceptionsOfTheOwner() {
        return wrapped(AsksAnewForTheExceptionsOfTheOwner::new);
    }

    /** The core decides what is the same, not the store. */
    static Supplier<Store> storesTheSameRequestOnce() {
        return viewed(view -> new ProjectWrapper(view) {
            @Override
            public void ask(Instant at, Identity by, ExceptionId request, DriftReport about, RequestTexts texts,
                    String digest) {
                if (view.exceptions().stream().noneMatch(other -> other.digest().equals(digest))) {
                    super.ask(at, by, request, about, texts, digest);
                }
            }
        }, OwnerWrapper::new);
    }

    static Supplier<Store> saysThatNothingIsFromBefore() {
        return viewed(ProjectWrapper::new, view -> new OwnerWrapper(view) {
            @Override
            public List<ExceptionRequest> exceptions() {
                return view.exceptions().stream().map(request -> new ExceptionRequest(request.id(), request.project(),
                        request.version(), request.about(), request.wrong(), request.by(), request.at(),
                        request.digest(), request.answer(), request.withdrawn(), false)).toList();
            }
        });
    }

    static Supplier<Store> givesTheDriftOfAllProjects() {
        return drifting((view, project, before, most) -> view.drift(Optional.empty(), before, most));
    }

    static Supplier<Store> givesTheFirstPageAgain() {
        return drifting((view, project, before, most) -> view.drift(project, Optional.empty(), most));
    }

    static Supplier<Store> givesAPageThatIsTooLong() {
        return drifting((view, project, before, most) -> view.drift(project, before, most + 1));
    }

    /** As an adapter may do that keeps everything in one table. */
    static Supplier<Store> addsAnAnswerToTheHistory() {
        return viewed(ProjectWrapper::new, view -> new OwnerWrapper(view) {
            @Override
            public void answer(Instant at, ExceptionId request, boolean yes) {
                super.answer(at, request, yes);
                add(at, new Act.AllowedInPublic(Samples.version(11)));
            }
        });
    }

    static Supplier<Store> cutsLongTextsOfARequest() {
        return viewed(view -> new ProjectWrapper(view) {
            @Override
            public void ask(Instant at, Identity by, ExceptionId request, DriftReport about, RequestTexts texts,
                    String digest) {
                super.ask(at, by, request, about, new RequestTexts(texts.reason().substring(0,
                        Math.min(texts.reason().length(), 65_535)), texts.sideEffects(), texts.refutation()), digest);
            }
        }, OwnerWrapper::new);
    }

    /** As an adapter may do that has only a text for it. */
    static Supplier<Store> takesABlankRefutationForNone() {
        return viewed(view -> new ProjectWrapper(view) {
            @Override
            public void ask(Instant at, Identity by, ExceptionId request, DriftReport about, RequestTexts texts,
                    String digest) {
                super.ask(at, by, request, about, new RequestTexts(texts.reason(), texts.sideEffects(),
                        texts.refutation().filter(text -> !text.isEmpty())), digest);
            }
        }, OwnerWrapper::new);
    }

    static Supplier<Store> countsRejectedLinks() {
        return mapping(version -> version.state() == State.REJECTED
                ? with(version, State.WITHDRAWN, version.madeFrom()) : version);
    }

    static Supplier<Store> forgetsTheLinksOfReplacedVersions() {
        return mapping(version -> version.state() == State.REPLACED
                ? with(version, State.REPLACED, List.of()) : version);
    }

    /** Whatever became of the version after it. */
    static Supplier<Store> keepsTheLinkOfAnOutdatedVersion() {
        return mapping(version -> version.state() == State.OUTDATED
                ? with(version, State.WITHDRAWN, version.madeFrom()) : version);
    }

    private static Version with(Version version, State state, List<Item> madeFrom) {
        return new Version(version.id(), version.number(), version.content(), version.proposer(), version.at(),
                version.proposedFor(), state, version.answer(), version.publicPermission(), version.searchWords(),
                madeFrom);
    }

    /** In the total, if both rules say it. */
    static Supplier<Store> countsAClashTwice() {
        return mapping((view, past, configured) -> new BrokenMap(view, past, configured) {
            @Override
            public Groups groups(Choice choice, By by, Optional<GroupKey> after, int most) {
                var groups = super.groups(choice, by, after, most);
                var said = rules(choice, Optional.empty(), 1_000).stream()
                        .flatMap(rule -> clashesOf(rule.rule(), Optional.empty(), 1_000).stream())
                        .filter(clash -> clash.saidBy() == SaidBy.BOTH).count();
                var total = groups.total();
                return new Groups(new Numbers(total.inForce(), total.waiting(), total.clashes() + (int) said / 2,
                        total.itemsUsed(), total.held()), groups.part());
            }
        });
    }

    static Supplier<Store> countsAClashWithARuleThatEnded() {
        return mapping((view, past, configured) -> new BrokenMap(view, past, configured) {
            @Override
            public List<Clash> clashesOf(RuleId rule, Optional<RuleId> after, int most) {
                var ended = view.now(rule).stream().flatMap(now -> now.versions().stream())
                        .filter(version -> Set.of(State.IN_FORCE, State.WAITING).contains(version.state()))
                        .flatMap(version -> version.content().links().stream())
                        .filter(Link.Contradicts.class::isInstance)
                        .map(link -> rule(((Link.Contradicts) link).rule()).orElseThrow())
                        .filter(other -> rules(Choice.EVERYTHING, Optional.empty(), 1_000).stream()
                                .noneMatch(other::equals))
                        .map(other -> new Clash(other, SaidBy.THIS));
                return Stream.concat(super.clashesOf(rule, after, most).stream(), ended).toList();
            }
        });
    }

    /** What came under another name of a source in the settings. */
    static Supplier<Store> losesARecordUnderItsNewName() {
        return mapping((view, past, configured) -> new BrokenMap(view, past.stream()
                .filter(entry -> configured.contains(entry.source()) || configured.stream()
                        .noneMatch(source -> isSamePlace(source, entry.source()))).toList(), configured));
    }

    private static boolean isSamePlace(SourceKey one, SourceKey other) {
        return ItemId.ofRecord(one, 1).equals(ItemId.ofRecord(other, 1));
    }

    static Supplier<Store> dropsAConnectionAtTheCut() {
        return mapping((view, past, configured) -> new BrokenMap(view, past, configured) {
            @Override
            public List<Pair> connections(Choice choice, By by, Optional<PairKey> after, int most) {
                return super.connections(choice, by, after, most + 1).stream().skip(after.isPresent() ? 1 : 0)
                        .limit(most).toList();
            }
        });
    }

    static Supplier<Store> beginsALaterPartOneTooLate() {
        return mapping((view, past, configured) -> new BrokenMap(view, past, configured) {
            @Override
            public List<RuleCounts> rules(Choice choice, Optional<RuleId> after, int most) {
                return super.rules(choice, after, most + 1).stream().skip(after.isPresent() ? 1 : 0)
                        .limit(most).toList();
            }
        });
    }

    static Supplier<Store> givesMoreRulesThanWereAsked() {
        return mapping((view, past, configured) -> new BrokenMap(view, past, configured) {
            @Override
            public List<RuleCounts> rules(Choice choice, Optional<RuleId> after, int most) {
                return super.rules(choice, after, 1_000);
            }
        });
    }

    /** For each rule that does not come from the item itself. */
    static Supplier<Store> countsAStepTooMany() {
        return mapping((view, past, configured) -> new BrokenMap(view, past, configured) {
            @Override
            public List<Hanging> hanging(ItemId item, boolean withClashes, Optional<RuleId> after, int most) {
                return super.hanging(item, withClashes, after, most).stream().map(hanging -> new Hanging(hanging.rule(),
                        hanging.steps() + (hanging.from().isPresent() ? 1 : 0), hanging.from(), hanging.by())).toList();
            }
        });
    }

    static Supplier<Store> followsAClashThatIsNotWanted() {
        return mapping((view, past, configured) -> new BrokenMap(view, past, configured) {
            @Override
            public List<Hanging> hanging(ItemId item, boolean withClashes, Optional<RuleId> after, int most) {
                return super.hanging(item, true, after, most);
            }
        });
    }

    static Supplier<Store> connectsByAReplacementAsAWhole() {
        return mapping(version -> withLinks(version, version.content().links().stream()
                .map(link -> link instanceof Link.Replaces(var replaced, var part)
                        ? new Link.Replaces(replaced, part.or(() -> Optional.of("all"))) : link)));
    }

    /** As if the rule of which a part is replaced did it to the other. */
    static Supplier<Store> turnsAPartialReplacementRound() {
        return mapping((view, past, configured) -> new BrokenMap(view, view.rules().stream().map(rule ->
                new Rule(rule.id(), rule.versions().stream().map(version -> withLinks(version, Stream.concat(
                        version.content().links().stream().filter(link -> !(link instanceof Link.Replaces)),
                        replacingAPartOf(rule, view)))).toList())).toList(), past, configured));
    }

    private static Stream<Link> replacingAPartOf(Rule rule, OwnerView view) {
        return view.rules().stream().flatMap(other -> other.versions().stream())
                .filter(other -> other.content().links().stream().anyMatch(link ->
                        link instanceof Link.Replaces(var replaced, var part) && part.isPresent()
                                && rule.versions().stream().anyMatch(version -> version.id().equals(replaced))))
                .map(other -> new Link.Replaces(other.id(), Optional.of("a sentence")));
    }

    private static Version withLinks(Version version, Stream<Link> links) {
        var content = version.content();
        return new Version(version.id(), version.number(), new Content(content.text(), content.reason(),
                content.priority(), content.reach(), content.kinds(), content.paths(), links.toList()),
                version.proposer(), version.at(), version.proposedFor(), version.state(), version.answer(),
                version.publicPermission(), version.searchWords(), version.madeFrom());
    }

    /** The overview of the memory store, from what the owner sees. */
    private static class BrokenMap extends MemoryMap {

        BrokenMap(OwnerView view, List<Past> past, List<SourceKey> configured) {
            this(view, view.rules(), past, configured);
        }

        BrokenMap(OwnerView view, List<Rule> rules, List<Past> past, List<SourceKey> configured) {
            super(view.projects(), rules, view.history().size(), past, configured);
        }
    }

    private interface MapMistake {
        MapView of(OwnerView view, List<Past> past, List<SourceKey> configured);
    }

    /** {@code mistake} changes what the overview takes a version for. */
    private static Supplier<Store> mapping(UnaryOperator<Version> mistake) {
        return mapping((view, past, configured) -> new BrokenMap(view, view.rules().stream().map(rule ->
                new Rule(rule.id(), rule.versions().stream().map(mistake).toList())).toList(), past, configured));
    }

    private static Supplier<Store> mapping(MapMistake mistake) {
        var past = new ArrayList<Past>();
        return wrapped(store -> new Wrapper(store) {
            @Override
            public <T> T ask(Owner asker, Function<OwnerView, T> question) {
                return store.ask(asker, view -> question.apply(new OwnerWrapper(view) {
                    @Override
                    public MapView map(List<SourceKey> configured) {
                        return mistake.of(view, past, configured);
                    }
                }));
            }

            /** The view of the owner does not give every entry, so they are noted here. */
            @Override
            public <T> T change(SourceKey reader, Function<SourceChanges, T> change) {
                return store.change(reader, changes -> change.apply(new SourceWrapper(changes) {
                    @Override
                    public void noticed(Instant at, Noticed entry) {
                        super.noticed(at, entry);
                        past.add(new Past(reader, entry, Optional.empty()));
                    }
                }));
            }
        });
    }

    // What a graph is fed with

    private interface FeedMistake {
        Part of(OwnerView view, List<SourceKey> configured, FeedPosition after, int most);
    }

    private static Supplier<Store> feeding(FeedMistake mistake) {
        return viewed(ProjectWrapper::new, view -> new OwnerWrapper(view) {
            @Override
            public Part since(List<SourceKey> configured, FeedPosition after, int most) {
                return mistake.of(view, configured, after, most);
            }
        });
    }

    private static Part with(Part part, List<ItemLine> items, List<RuleLine> rules) {
        return new Part(part.projects(), items, rules, part.upTo(), part.isNewest());
    }

    private static Part everything(OwnerView view, List<SourceKey> configured) {
        return view.since(configured, FeedPosition.START, Integer.MAX_VALUE);
    }

    /** As if nothing could come between a part that is cut and the next one. */
    static Supplier<Store> missesWhatIsBeyondTheCut() {
        return feeding((view, configured, after, most) -> {
            var part = view.since(configured, after, most);
            return new Part(part.projects(), part.items(), part.rules(), everything(view, configured).upTo(), true);
        });
    }

    static Supplier<Store> cutsInsideAnAct() {
        return feeding((view, configured, after, most) -> {
            var part = view.since(configured, after, most);
            return with(part, part.items(), part.rules().stream().limit(most).toList());
        });
    }

    static Supplier<Store> standsStillWithoutARule() {
        return feeding((view, configured, after, most) -> {
            var part = view.since(configured, after, most);
            return new Part(part.projects(), part.items(), part.rules(), new FeedPosition(part.rules().isEmpty()
                    ? after.history() : part.upTo().history(), part.upTo().records()), part.isNewest());
        });
    }

    static Supplier<Store> givesEverythingEachTime() {
        return feeding((view, configured, _, _) -> everything(view, configured));
    }

    /** As if a graph knew only the items that came before. */
    static Supplier<Store> leavesOutItemsOfLaterParts() {
        return feeding((view, configured, after, most) -> {
            var part = view.since(configured, after, most);
            var items = part.items().stream().map(item -> item.item().id()).collect(Collectors.toSet());
            return with(part, part.items(), part.rules().stream().map(rule -> new RuleLine(rule.rule(), rule.place(),
                    rule.current(), rule.comesFrom().stream().filter(items::contains).collect(Collectors.toSet()),
                    rule.contradicts(), rule.replacesPartOf())).toList());
        });
    }

    static Supplier<Store> placesARuleByItsLastChange() {
        return feeding((view, configured, after, most) -> {
            var part = view.since(configured, after, most);
            return with(part, part.items(), part.rules().stream().map(rule -> new RuleLine(rule.rule(),
                    after.history() + rule.place(), rule.current(), rule.comesFrom(), rule.contradicts(),
                    rule.replacesPartOf())).toList());
        });
    }

    static Supplier<Store> forgetsTheProjectsWithoutARule() {
        return feeding((view, configured, after, most) -> {
            var part = view.since(configured, after, most);
            return new Part(part.rules().isEmpty() ? Set.of() : part.projects(), part.items(), part.rules(),
                    part.upTo(), part.isNewest());
        });
    }

    static Supplier<Store> putsATextInAnItem() {
        return feeding((view, configured, after, most) -> {
            var part = view.since(configured, after, most);
            return with(part, part.items().stream().map(item -> new ItemLine(item.item(), item.place(), item.number(),
                    item.reach(), item.isRead(), new SourceKey("docs/adr-1.md", "", "", "", Optional.empty())))
                    .toList(), part.rules());
        });
    }

    private static Supplier<Store> wrapped(UnaryOperator<Store> mistake) {
        var place = new MemoryStore.Place();
        return () -> mistake.apply(new MemoryStore(place));
    }

    private static Supplier<Store> viewed(Function<ProjectView, ProjectWrapper> ofAProject,
            Function<OwnerView, OwnerWrapper> ofTheOwner) {
        return wrapped(store -> new Viewed(store, ofAProject, ofTheOwner));
    }

    private static Supplier<Store> askedByProjects(AskedMistake mistake) {
        return wrapped(store -> new AskedByProjects(store, mistake));
    }

    /**
     * The mistake of a store that is {@link #askedByProjects}, also in the changes of a project. There it does not know
     * what the change itself adds.
     */
    static Supplier<Store> alsoInChanges(Supplier<Store> broken) {
        return () -> {
            var asked = (AskedByProjects) broken.get();
            return new Wrapper(asked) {
                @Override
                public <T> T change(ProjectId asker, Function<ProjectChanges, T> change) {
                    return asked.changeWithMistake(asker, change);
                }
            };
        };
    }

    /** {@code mistake} gets what the owner sees and the right answer. */
    private static Supplier<Store> refusing(RefusedMistake mistake) {
        return wrapped(store -> new MistakesTheRefused(store, mistake));
    }

    private static Supplier<Store> finding(FoundMistake mistake) {
        var kept = new LinkedHashMap<Noticed, SourceKey>();
        return wrapped(store -> new FindsMoreReports(store, kept, mistake));
    }

    private static Supplier<Store> drifting(Drift mistake) {
        return viewed(ProjectWrapper::new, view -> new OwnerWrapper(view) {
            @Override
            public List<StoredDrift> drift(Optional<ProjectId> project, Optional<Long> before, int most) {
                return mistake.read(view, project, before, most);
            }
        });
    }

    /** {@code mistake} says how many entries the history had when the requests of the asker began to count. */
    private static Supplier<Store> since(BiFunction<List<Entry>, ProjectId, Integer> mistake) {
        var stored = new HashMap<ExceptionId, Integer>();
        return wrapped(store -> new Since(store, stored, mistake));
    }

    /** Whether the project was public after each entry about it, by the number of the entry. */
    private static Map<Integer, Boolean> projects(List<Entry> history, ProjectId id) {
        var found = new LinkedHashMap<Integer, Boolean>();
        for (var index = 0; index < history.size(); index++) {
            var project = switch (history.get(index).act()) {
                case Act.ProjectMade made -> made.project();
                case Act.ProjectChanged changed -> changed.project();
                default -> null;
            };
            if (project != null && project.id().equals(id)) {
                found.put(index + 1, project.isPublic());
            }
        }
        return found;
    }

    /** The numbers of the entries that made the project public from private; 0 if there is none. */
    private static List<Integer> becamePublic(List<Entry> history, ProjectId id) {
        var found = new ArrayList<Integer>();
        var isPrivate = false;
        for (var project : projects(history, id).entrySet()) {
            if (isPrivate && project.getValue()) {
                found.add(project.getKey());
            }
            isPrivate = !project.getValue();
        }
        return found.isEmpty() ? List.of(0) : found;
    }

    private static Act withoutLinks(Act act) {
        if (act instanceof Act.Proposed proposed) {
            var content = proposed.content();
            return new Act.Proposed(proposed.rule(), proposed.version(), proposed.number(),
                    new Content(content.text(), content.reason(), content.priority(), content.reach(),
                            content.kinds(), content.paths(), List.of()),
                    proposed.outdated(), proposed.searchWords(), proposed.madeFrom());
        }
        return act;
    }

    private static Act withoutItems(Act act) {
        return act instanceof Act.Proposed proposed
                ? new Act.Proposed(proposed.rule(), proposed.version(), proposed.number(), proposed.content(),
                        proposed.outdated(), proposed.searchWords())
                : act;
    }

    private static Act withoutReplaced(Act act) {
        if (act instanceof Act.Approved approved) {
            return new Act.Approved(approved.version(), Set.of(), approved.outdated());
        }
        return act;
    }

    /** Passes every call on. Each broken store changes one of them. */
    private static class Wrapper implements Store {

        final Store store;

        Wrapper(Store store) {
            this.store = store;
        }

        @Override
        public <T> T ask(ProjectId asker, Function<ProjectView, T> question) {
            return store.ask(asker, question);
        }

        @Override
        public <T> T ask(Owner asker, Function<OwnerView, T> question) {
            return store.ask(asker, question);
        }

        @Override
        public <T> T change(ProjectId asker, Function<ProjectChanges, T> change) {
            return store.change(asker, change);
        }

        @Override
        public <T> T change(Owner asker, Function<OwnerChanges, T> change) {
            return store.change(asker, change);
        }

        @Override
        public <T> T change(SourceKey reader, Function<SourceChanges, T> change) {
            return store.change(reader, change);
        }

        @Override
        public void close() {
            store.close();
        }
    }

    /** The numbers of records that the shared tests use. */
    private static final List<Integer> NUMBERS = IntStream.rangeClosed(1, 9).boxed().toList();

    private interface ReadingMistake {
        SourceChanges apply(SourceKey reader, SourceChanges changes);
    }

    private static Supplier<Store> reading(ReadingMistake mistake) {
        return wrapped(store -> new Wrapper(store) {
            @Override
            public <T> T change(SourceKey reader, Function<SourceChanges, T> change) {
                return store.change(reader, changes -> change.apply(mistake.apply(reader, changes)));
            }
        });
    }

    /** {@code mistake} gets the reader and the right past of a record. */
    private static Supplier<Store> pasting(BiFunction<SourceKey, List<Past>, List<Past>> mistake) {
        return reading((reader, changes) -> new SourceWrapper(changes) {
            @Override
            public void past(int number, Predicate<SourceKey> which, Consumer<Past> each) {
                mistake.apply(reader, pastOf(changes, number, which)).forEach(each);
            }
        });
    }

    /** Leaves out the records whose past {@code wanted} takes. */
    private static Supplier<Store> leftingOut(Predicate<List<Past>> wanted) {
        return reading((reader, changes) -> new SourceWrapper(changes) {
            @Override
            public Map<Integer, EntryId> leftOutRecords(Predicate<SourceKey> which) {
                return leftOut(number -> pastOf(changes, number, which), wanted);
            }
        });
    }

    /** The right records, each with the value that {@code mistake} takes from its past. */
    private static Supplier<Store> valuing(BiFunction<SourceKey, List<Past>, EntryId> mistake) {
        return reading((reader, changes) -> new SourceWrapper(changes) {
            @Override
            public Map<Integer, EntryId> leftOutRecords(Predicate<SourceKey> which) {
                return changes.leftOutRecords(which).keySet().stream().collect(Collectors.toMap(Function.identity(),
                        number -> mistake.apply(reader, pastOf(changes, number, which))));
            }
        });
    }

    private static Map<Integer, EntryId> leftOut(Function<Integer, List<Past>> past,
            Predicate<List<Past>> wanted) {
        var left = new HashMap<Integer, EntryId>();
        NUMBERS.forEach(number -> {
            var ofRecord = past.apply(number);
            if (!ofRecord.isEmpty() && wanted.test(ofRecord)) {
                left.put(number, ofRecord.getLast().entry().id());
            }
        });
        return left;
    }

    private static List<Past> pastOf(SourceChanges changes, int number, Predicate<SourceKey> which) {
        var past = new ArrayList<Past>();
        changes.past(number, which, past::add);
        return past;
    }

    private static List<Past> accepted(List<Past> past, Predicate<SourceKey> which) {
        return past.stream().filter(one -> which.test(one.source())).toList();
    }

    private static List<Past> own(SourceKey reader, List<Past> past) {
        return past.stream().filter(one -> one.source().equals(reader)).toList();
    }

    private static boolean hasNo(List<Past> past) {
        return past.stream().anyMatch(one -> one.answer().filter(yes -> !yes).isPresent());
    }

    /** Adds to a reading what a source of another project setting has, as far as it has read before. */
    private static class LeaksTheOtherSettings extends Wrapper {

        private final Map<Optional<ProjectId>, SourceKey> seen = new ConcurrentHashMap<>();
        private final Predicate<Optional<ProjectId>> other;
        private final boolean leftOut;
        private final boolean past;

        /** {@code other} says of which settings something is added to a reader of another one. */
        LeaksTheOtherSettings(Store store, Predicate<Optional<ProjectId>> other, boolean leftOut, boolean past) {
            super(store);
            this.other = other;
            this.leftOut = leftOut;
            this.past = past;
        }

        /** The value that a left out record gets, from its right one and what the others have about it. */
        EntryId value(EntryId right, List<Past> other) {
            return right;
        }

        @Override
        public <T> T change(SourceKey reader, Function<SourceChanges, T> change) {
            seen.putIfAbsent(reader.project(), reader);
            var moreLeftOut = new HashMap<Integer, EntryId>();
            var morePast = new HashMap<Integer, List<Past>>();
            seen.forEach((project, key) -> {
                if (!project.equals(reader.project()) && other.test(project)) {
                    store.change(key, changes -> {
                        moreLeftOut.putAll(changes.leftOutRecords(_ -> true));
                        NUMBERS.forEach(number -> morePast.computeIfAbsent(number, any -> new ArrayList<>())
                                .addAll(pastOf(changes, number, _ -> true)));
                        return null;
                    });
                }
            });
            return store.change(reader, changes -> change.apply(new SourceWrapper(changes) {
                @Override
                public Map<Integer, EntryId> leftOutRecords(Predicate<SourceKey> which) {
                    var all = new HashMap<>(changes.leftOutRecords(which));
                    if (leftOut) {
                        moreLeftOut.forEach(all::putIfAbsent);
                    }
                    all.replaceAll((number, right) -> value(right, morePast.getOrDefault(number, List.of())));
                    return all;
                }

                @Override
                public void past(int number, Predicate<SourceKey> which, Consumer<Past> each) {
                    changes.past(number, which, each);
                    if (past) {
                        morePast.getOrDefault(number, List.of()).forEach(each);
                    }
                }
            }));
        }
    }

    /** What a reading sees and adds, passed on. */
    private static class SourceWrapper implements SourceChanges {

        final SourceChanges changes;

        SourceWrapper(SourceChanges changes) {
            this.changes = changes;
        }

        @Override
        public KnownSource known() {
            return changes.known();
        }

        @Override
        public Map<Integer, EntryId> leftOutRecords(Predicate<SourceKey> which) {
            return changes.leftOutRecords(which);
        }

        @Override
        public void past(int number, Predicate<SourceKey> which, Consumer<Past> each) {
            changes.past(number, which, each);
        }

        @Override
        public void noticed(Instant at, Noticed entry) {
            changes.noticed(at, entry);
        }

        @Override
        public void state(Instant at, SourceState state) {
            changes.state(at, state);
        }
    }

    /** What a project reads and changes, passed on. {@code changes} is null in a question. */
    private static class ProjectWrapper implements ProjectChanges {

        final ProjectView view;
        private final ProjectChanges changes;

        ProjectWrapper(ProjectView view) {
            this.view = view;
            this.changes = view instanceof ProjectChanges inAChange ? inAChange : null;
        }

        @Override
        public Optional<Project> project() {
            return view.project();
        }

        @Override
        public List<VisibleRule> approved() {
            return view.approved();
        }

        @Override
        public List<VisibleRule> waiting() {
            return view.waiting();
        }

        @Override
        public List<VisibleRule> settled(int most) {
            return view.settled(most);
        }

        @Override
        public Optional<VisibleRule> closedLike(String digest) {
            return view.closedLike(digest);
        }

        @Override
        public Optional<VisibleRule> rule(RuleId rule) {
            return view.rule(rule);
        }

        @Override
        public Optional<VisibleRule> version(VersionId version) {
            return view.version(version);
        }

        @Override
        public List<VisibleRule> alike(String question, RuleId without, int most) {
            return view.alike(question, without, most);
        }

        @Override
        public List<VisibleReport> reports() {
            return view.reports();
        }

        @Override
        public Optional<LastReport> report(Set<SourceKey> among, EntryId report) {
            return view.report(among, report);
        }

        @Override
        public Map<SourceKey, Set<Integer>> refusedRecords() {
            return view.refusedRecords();
        }

        @Override
        public List<ExceptionRequest> exceptions() {
            return view.exceptions();
        }

        @Override
        public Optional<RequestTexts> texts(ExceptionId request) {
            return view.texts(request);
        }

        @Override
        public boolean hasDrift(String digest) {
            return view.hasDrift(digest);
        }

        @Override
        public void propose(Instant at, Identity by, Act.Proposed proposed) {
            changes.propose(at, by, proposed);
        }

        @Override
        public void dealtWith(Instant at, Identity by, EntryId report) {
            changes.dealtWith(at, by, report);
        }

        @Override
        public void ask(Instant at, Identity by, ExceptionId request, DriftReport about, RequestTexts texts,
                String digest) {
            changes.ask(at, by, request, about, texts, digest);
        }

        @Override
        public void drift(Instant at, Identity by, DriftReport report, String digest) {
            changes.drift(at, by, report, digest);
        }
    }

    /** What the owner reads and changes, passed on. {@code changes} is null in a question. */
    private static class OwnerWrapper implements OwnerChanges {

        final OwnerView view;
        private final OwnerChanges changes;

        OwnerWrapper(OwnerView view) {
            this.view = view;
            this.changes = view instanceof OwnerChanges inAChange ? inAChange : null;
        }

        @Override
        public List<Project> projects() {
            return view.projects();
        }

        @Override
        public List<Rule> rules() {
            return view.rules();
        }

        @Override
        public List<Rule> approved() {
            return view.approved();
        }

        @Override
        public Optional<Rule> rule(RuleId rule) {
            return view.rule(rule);
        }

        @Override
        public Optional<Rule> now(RuleId rule) {
            return view.now(rule);
        }

        @Override
        public Optional<Rule> version(VersionId version) {
            return view.version(version);
        }

        @Override
        public void waiting(Consumer<Rule> each) {
            view.waiting(each);
        }

        @Override
        public List<RuleId> find(String question) {
            return view.find(question);
        }

        @Override
        public List<KnownSource> sources() {
            return view.sources();
        }

        @Override
        public Optional<Noticed> newest(SourceKey source, int number) {
            return view.newest(source, number);
        }

        @Override
        public MapView map(List<SourceKey> configured) {
            return view.map(configured);
        }

        @Override
        public Part since(List<SourceKey> configured, FeedPosition after, int most) {
            return view.since(configured, after, most);
        }

        @Override
        public List<Entry> history() {
            return view.history();
        }

        @Override
        public List<ExceptionRequest> exceptions() {
            return view.exceptions();
        }

        @Override
        public Optional<RequestTexts> texts(ExceptionId request) {
            return view.texts(request);
        }

        @Override
        public List<StoredDrift> drift(Optional<ProjectId> project, Optional<Long> before, int most) {
            return view.drift(project, before, most);
        }

        @Override
        public void add(Instant at, Act act) {
            changes.add(at, act);
        }

        @Override
        public void dealtWith(Instant at, EntryId report) {
            changes.dealtWith(at, report);
        }

        @Override
        public void answer(Instant at, SourceKey source, Noticed now, boolean yes) {
            changes.answer(at, source, now, yes);
        }

        @Override
        public void answer(Instant at, ExceptionId request, boolean yes) {
            changes.answer(at, request, yes);
        }

        @Override
        public void withdraw(Instant at, ExceptionId request) {
            changes.withdraw(at, request);
        }
    }

    private static final class ForgetsTheHistory extends Wrapper {

        ForgetsTheHistory(Store store) {
            super(store);
        }

        @Override
        public <T> T ask(Owner asker, Function<OwnerView, T> question) {
            return store.ask(asker, view -> question.apply(new Forgetful(view)));
        }

        @Override
        public <T> T change(Owner asker, Function<OwnerChanges, T> change) {
            return store.change(asker, changes -> change.apply(new Forgetful(changes)));
        }

        private static final class Forgetful extends OwnerWrapper {

            Forgetful(OwnerView view) {
                super(view);
            }

            @Override
            public List<Entry> history() {
                return List.of();
            }
        }
    }

    /** Stores what the function added before it threw. */
    private static final class KeepsHalfAChange extends Wrapper {

        KeepsHalfAChange(Store store) {
            super(store);
        }

        @Override
        public <T> T change(ProjectId asker, Function<ProjectChanges, T> change) {
            return keeping(function -> store.change(asker, function), change);
        }

        @Override
        public <T> T change(Owner asker, Function<OwnerChanges, T> change) {
            return keeping(function -> store.change(asker, function), change);
        }

        private static <C, T> T keeping(Function<Function<C, T>, T> store, Function<C, T> change) {
            var thrown = new AtomicReference<Throwable>();
            var result = store.apply(changes -> {
                try {
                    return change.apply(changes);
                } catch (RuntimeException | Error e) {
                    thrown.set(e);
                    return null;
                }
            });
            if (thrown.get() instanceof RuntimeException e) {
                throw e;
            }
            if (thrown.get() instanceof Error e) {
                throw e;
            }
            return result;
        }
    }

    /** Changes every act on its way into the store. */
    private static final class Rewrites extends Wrapper {

        private final UnaryOperator<Act> mistake;

        Rewrites(Store store, UnaryOperator<Act> mistake) {
            super(store);
            this.mistake = mistake;
        }

        @Override
        public <T> T change(ProjectId asker, Function<ProjectChanges, T> change) {
            return store.change(asker, changes -> change.apply(new ProjectWrapper(changes) {
                @Override
                public void propose(Instant at, Identity by, Act.Proposed proposed) {
                    changes.propose(at, by, (Act.Proposed) mistake.apply(proposed));
                }
            }));
        }

        @Override
        public <T> T change(Owner asker, Function<OwnerChanges, T> change) {
            return store.change(asker, changes -> change.apply(new OwnerWrapper(changes) {
                @Override
                public void add(Instant at, Act act) {
                    changes.add(at, mistake.apply(act));
                }
            }));
        }
    }

    /** Keeps the rules it has shown, and shows them to every project that asks after. */
    private static final class MixesProjects extends Wrapper {

        private final Map<RuleId, VisibleRule> shown = new LinkedHashMap<>();

        MixesProjects(Store store) {
            super(store);
        }

        @Override
        public <T> T ask(ProjectId asker, Function<ProjectView, T> question) {
            return store.ask(asker, view -> question.apply(new ProjectWrapper(view) {
                @Override
                public Optional<VisibleRule> rule(RuleId id) {
                    view.rule(id).ifPresent(rule -> shown.put(id, rule));
                    return Optional.ofNullable(shown.get(id));
                }
            }));
        }
    }

    /** Says of a project's proposals something else than the port asks. */
    private static final class MistakesWhose extends Wrapper {

        /** Gets what the project was changed to after its proposal, in order, and the right answer. */
        private final BiPredicate<List<Project>, Boolean> mistake;

        MistakesWhose(Store store, BiPredicate<List<Project>, Boolean> mistake) {
            super(store);
            this.mistake = mistake;
        }

        @Override
        public <T> T ask(ProjectId asker, Function<ProjectView, T> question) {
            var history = history();
            return store.ask(asker, view -> question.apply(new Mistaken(asker, history, view)));
        }

        @Override
        public <T> T change(ProjectId asker, Function<ProjectChanges, T> change) {
            var history = history();
            return store.change(asker, changes -> change.apply(new Mistaken(asker, history, changes)));
        }

        private List<Entry> history() {
            return store.ask(new Owner(Samples.ALICE), OwnerView::history);
        }

        private final class Mistaken extends ProjectWrapper {

            private final ProjectId asker;
            private final List<Entry> history;

            Mistaken(ProjectId asker, List<Entry> history, ProjectView view) {
                super(view);
                this.asker = asker;
                this.history = history;
            }

            @Override
            public List<VisibleRule> approved() {
                return view.approved().stream().map(this::mistaken).toList();
            }

            @Override
            public List<VisibleRule> waiting() {
                return view.waiting().stream().map(this::mistaken).toList();
            }

            @Override
            public List<VisibleRule> settled(int most) {
                return view.settled(most).stream().map(this::mistaken).toList();
            }

            @Override
            public Optional<VisibleRule> closedLike(String digest) {
                return view.closedLike(digest).map(this::mistaken);
            }

            @Override
            public Optional<VisibleRule> rule(RuleId rule) {
                return view.rule(rule).map(this::mistaken);
            }

            @Override
            public Optional<VisibleRule> version(VersionId version) {
                return view.version(version).map(this::mistaken);
            }

            private VisibleRule mistaken(VisibleRule rule) {
                return new VisibleRule(rule.id(), rule.versions().stream()
                        .map(version -> new VisibleVersion(version.id(), version.number(), version.content(),
                                version.state(), isByAsker(rule.id(), version.number(), version.proposedByAsker()),
                                version.publicPermission())).toList(),
                        rule.onlyForAsker(), isByAsker(rule.id(), 1, rule.firstProposedByAsker()),
                        rule.everInForce(), rule.newestOfAsker());
            }

            /** What this change has added itself is not in the history yet and keeps the right answer. */
            private boolean isByAsker(RuleId rule, int number, boolean right) {
                for (var index = 0; index < history.size(); index++) {
                    if (history.get(index).act() instanceof Act.Proposed proposed && proposed.rule().equals(rule)
                            && proposed.number() == number) {
                        return history.get(index).project().equals(Optional.of(asker))
                                && mistake.test(changesAfter(index), right);
                    }
                }
                return right;
            }

            private List<Project> changesAfter(int index) {
                return history.stream().skip(index).map(Entry::act).filter(Act.ProjectChanged.class::isInstance)
                        .map(Act.ProjectChanged.class::cast).map(Act.ProjectChanged::project)
                        .filter(project -> project.id().equals(asker)).toList();
            }
        }
    }

    private static final class AsksAnewForTheExceptionsOfTheOwner extends Wrapper {

        AsksAnewForTheExceptionsOfTheOwner(Store store) {
            super(store);
        }

        @Override
        public <T> T ask(Owner asker, Function<OwnerView, T> question) {
            return question.apply(store.ask(asker, view -> {
                var projects = view.projects();
                var rules = view.rules();
                var sources = view.sources();
                var history = view.history();
                return new OwnerView() {
                    @Override
                    public List<Project> projects() {
                        return projects;
                    }

                    @Override
                    public List<Rule> rules() {
                        return rules;
                    }

                    @Override
                    public List<Rule> approved() {
                        return store.ask(asker, OwnerView::approved);
                    }

                    @Override
                    public Optional<Rule> rule(RuleId rule) {
                        return store.ask(asker, later -> later.rule(rule));
                    }

                    @Override
                    public Optional<Rule> now(RuleId rule) {
                        return store.ask(asker, later -> later.now(rule));
                    }

                    @Override
                    public Optional<Rule> version(VersionId version) {
                        return store.ask(asker, later -> later.version(version));
                    }

                    @Override
                    public void waiting(Consumer<Rule> each) {
                        store.ask(asker, later -> {
                            later.waiting(each);
                            return null;
                        });
                    }

                    @Override
                    public List<RuleId> find(String question) {
                        return store.ask(asker, later -> later.find(question));
                    }

                    @Override
                    public List<KnownSource> sources() {
                        return sources;
                    }

                    @Override
                    public Optional<Noticed> newest(SourceKey source, int number) {
                        return store.ask(asker, later -> later.newest(source, number));
                    }

                    @Override
                    public MapView map(List<SourceKey> configured) {
                        return store.ask(asker, later -> later.map(configured));
                    }

                    @Override
                    public Part since(List<SourceKey> configured, FeedPosition after, int most) {
                        return store.ask(asker, later -> later.since(configured, after, most));
                    }

                    @Override
                    public List<Entry> history() {
                        return history;
                    }

                    @Override
                    public List<ExceptionRequest> exceptions() {
                        return store.ask(asker, OwnerView::exceptions);
                    }

                    @Override
                    public Optional<RequestTexts> texts(ExceptionId request) {
                        return store.ask(asker, later -> later.texts(request));
                    }

                    @Override
                    public List<StoredDrift> drift(Optional<ProjectId> project, Optional<Long> before, int most) {
                        return store.ask(asker, later -> later.drift(project, before, most));
                    }
                };
            }));
        }
    }

    /** Every read of a question is a question of its own. */
    private static final class AnswersFromTwoMoments extends Wrapper {

        /** Refuses a call from inside a question, so that only the moments are wrong. */
        private final ThreadLocal<Boolean> asking = ThreadLocal.withInitial(() -> false);

        AnswersFromTwoMoments(Store store) {
            super(store);
        }

        @Override
        public <T> T ask(ProjectId asker, Function<ProjectView, T> question) {
            refuseInside();
            store.ask(asker, view -> null);
            return asking(() -> question.apply(new ProjectView() {
                @Override
                public Optional<Project> project() {
                    return store.ask(asker, ProjectView::project);
                }

                @Override
                public List<VisibleRule> approved() {
                    return store.ask(asker, ProjectView::approved);
                }

                @Override
                public List<VisibleRule> waiting() {
                    return store.ask(asker, ProjectView::waiting);
                }

                @Override
                public List<VisibleRule> settled(int most) {
                    return store.ask(asker, view -> view.settled(most));
                }

                @Override
                public Optional<VisibleRule> closedLike(String digest) {
                    return store.ask(asker, view -> view.closedLike(digest));
                }

                @Override
                public Optional<VisibleRule> rule(RuleId rule) {
                    return store.ask(asker, view -> view.rule(rule));
                }

                @Override
                public Optional<VisibleRule> version(VersionId version) {
                    return store.ask(asker, view -> view.version(version));
                }

                @Override
                public List<VisibleRule> alike(String question, RuleId without, int most) {
                    return store.ask(asker, view -> view.alike(question, without, most));
                }

                @Override
                public List<VisibleReport> reports() {
                    return store.ask(asker, ProjectView::reports);
                }

                @Override
                public Optional<LastReport> report(Set<SourceKey> among, EntryId report) {
                    return store.ask(asker, view -> view.report(among, report));
                }

                @Override
                public Map<SourceKey, Set<Integer>> refusedRecords() {
                    return store.ask(asker, ProjectView::refusedRecords);
                }

                @Override
                public List<ExceptionRequest> exceptions() {
                    return store.ask(asker, ProjectView::exceptions);
                }

                @Override
                public Optional<RequestTexts> texts(ExceptionId request) {
                    return store.ask(asker, view -> view.texts(request));
                }

                @Override
                public boolean hasDrift(String digest) {
                    return store.ask(asker, view -> view.hasDrift(digest));
                }
            }));
        }

        @Override
        public <T> T ask(Owner asker, Function<OwnerView, T> question) {
            refuseInside();
            store.ask(asker, view -> null);
            return asking(() -> question.apply(new OwnerView() {
                @Override
                public List<Project> projects() {
                    return store.ask(asker, OwnerView::projects);
                }

                @Override
                public List<Rule> rules() {
                    return store.ask(asker, OwnerView::rules);
                }

                @Override
                public List<Rule> approved() {
                    return store.ask(asker, OwnerView::approved);
                }

                @Override
                public Optional<Rule> rule(RuleId rule) {
                    return store.ask(asker, view -> view.rule(rule));
                }

                @Override
                public Optional<Rule> now(RuleId rule) {
                    return store.ask(asker, view -> view.now(rule));
                }

                @Override
                public Optional<Rule> version(VersionId version) {
                    return store.ask(asker, view -> view.version(version));
                }

                @Override
                public void waiting(Consumer<Rule> each) {
                    store.ask(asker, view -> {
                        view.waiting(each);
                        return null;
                    });
                }

                @Override
                public List<RuleId> find(String question) {
                    return store.ask(asker, view -> view.find(question));
                }

                @Override
                public Optional<Noticed> newest(SourceKey source, int number) {
                    return store.ask(asker, view -> view.newest(source, number));
                }

                @Override
                public MapView map(List<SourceKey> configured) {
                    return store.ask(asker, view -> view.map(configured));
                }

                @Override
                public Part since(List<SourceKey> configured, FeedPosition after, int most) {
                    return store.ask(asker, view -> view.since(configured, after, most));
                }

                @Override
                public List<Entry> history() {
                    return store.ask(asker, OwnerView::history);
                }

                @Override
                public List<KnownSource> sources() {
                    return store.ask(asker, OwnerView::sources);
                }

                @Override
                public List<ExceptionRequest> exceptions() {
                    return store.ask(asker, OwnerView::exceptions);
                }

                @Override
                public Optional<RequestTexts> texts(ExceptionId request) {
                    return store.ask(asker, view -> view.texts(request));
                }

                @Override
                public List<StoredDrift> drift(Optional<ProjectId> project, Optional<Long> before, int most) {
                    return store.ask(asker, view -> view.drift(project, before, most));
                }
            }));
        }

        @Override
        public <T> T change(ProjectId asker, Function<ProjectChanges, T> change) {
            refuseInside();
            return super.change(asker, change);
        }

        @Override
        public <T> T change(Owner asker, Function<OwnerChanges, T> change) {
            refuseInside();
            return super.change(asker, change);
        }

        @Override
        public <T> T change(SourceKey reader, Function<SourceChanges, T> change) {
            refuseInside();
            return super.change(reader, change);
        }

        private void refuseInside() {
            if (asking.get()) {
                throw new IllegalStateException("a call from inside a question");
            }
        }

        private <T> T asking(Supplier<T> question) {
            asking.set(true);
            try {
                return question.get();
            } finally {
                asking.set(false);
            }
        }
    }

    /** Keeps the records it has shown, and shows them to every source that asks after. */
    private static final class MixesTwoSources extends Wrapper {

        private final Map<Map.Entry<SourceKey, Integer>, KnownRecord> shown = new LinkedHashMap<>();

        MixesTwoSources(Store store) {
            super(store);
        }

        @Override
        public <T> T change(SourceKey reader, Function<SourceChanges, T> change) {
            return store.change(reader, changes -> change.apply(new SourceWrapper(changes) {
                @Override
                public KnownSource known() {
                    var known = changes.known();
                    known.records().forEach(
                            record -> shown.put(Map.entry(reader, record.newest().number()), record));
                    return new KnownSource(known.key(), known.state(), List.copyOf(shown.values()));
                }
            }));
        }
    }

    /** Gives the time of the newest entry as that of the report and of the question, in a reading. */
    private static final class GivesTheTimeOfTheNewestEntry extends Wrapper {

        private final Map<EntryId, Instant> times = new LinkedHashMap<>();

        GivesTheTimeOfTheNewestEntry(Store store) {
            super(store);
        }

        @Override
        public <T> T change(SourceKey reader, Function<SourceChanges, T> change) {
            return store.change(reader, changes -> change.apply(new SourceWrapper(changes) {
                @Override
                public KnownSource known() {
                    var known = changes.known();
                    return new KnownSource(known.key(), known.state(), known.records().stream().map(record -> {
                        var newest = Optional.ofNullable(times.get(record.newest().id()));
                        return new KnownRecord(record.newest(), record.reported(),
                                record.reportedAt().map(at -> newest.orElse(at)),
                                record.askedAt().map(at -> newest.orElse(at)), record.answers(), record.marks());
                    }).toList());
                }

                @Override
                public void noticed(Instant at, Noticed entry) {
                    times.put(entry.id(), at);
                    changes.noticed(at, entry);
                }
            }));
        }
    }

    /** Takes the mark of a project and does not store it. */
    private static final class ForgetsAMark extends Wrapper {

        ForgetsAMark(Store store) {
            super(store);
        }

        @Override
        public <T> T change(ProjectId asker, Function<ProjectChanges, T> change) {
            return store.change(asker, changes -> change.apply(new ProjectWrapper(changes) {
                @Override
                public void dealtWith(Instant at, Identity by, EntryId report) {
                    // Forgotten.
                }
            }));
        }
    }

    /** Stores the entry of an answer, and shows no answer. */
    private static final class KeepsAnAnswerWithoutTheAnswer extends Wrapper {

        KeepsAnAnswerWithoutTheAnswer(Store store) {
            super(store);
        }

        @Override
        public <T> T ask(Owner asker, Function<OwnerView, T> question) {
            return store.ask(asker, view -> question.apply(new OwnerWrapper(view) {
                @Override
                public List<KnownSource> sources() {
                    return view.sources().stream().map(BrokenStores::withoutAnswers).toList();
                }
            }));
        }

        @Override
        public <T> T change(SourceKey reader, Function<SourceChanges, T> change) {
            return store.change(reader, changes -> change.apply(new SourceWrapper(changes) {
                @Override
                public KnownSource known() {
                    return withoutAnswers(changes.known());
                }
            }));
        }
    }

    private static KnownSource withoutAnswers(KnownSource source) {
        return new KnownSource(source.key(), source.state(), source.records().stream()
                .map(record -> new KnownRecord(record.newest(), record.reported(), record.reportedAt(), record.askedAt(),
                        Map.of(), record.marks()))
                .toList());
    }

    /** Keeps the reports it has shown, and shows them to every project that asks after. */
    private static final class ShowsAnotherProjectsReport extends Wrapper {

        private final Set<VisibleReport> shown = new LinkedHashSet<>();

        ShowsAnotherProjectsReport(Store store) {
            super(store);
        }

        @Override
        public <T> T ask(ProjectId asker, Function<ProjectView, T> question) {
            return store.ask(asker, view -> question.apply(new ProjectWrapper(view) {
                @Override
                public List<VisibleReport> reports() {
                    shown.addAll(view.reports());
                    return List.copyOf(shown);
                }
            }));
        }
    }

    private interface FoundMistake {
        boolean finds(Set<SourceKey> among, SourceKey source, boolean isLast);
    }

    /** Keeps every report, and finds some of them where there is nothing to find. */
    private static final class FindsMoreReports extends Wrapper {

        private final Map<Noticed, SourceKey> kept;
        private final FoundMistake mistake;

        FindsMoreReports(Store store, Map<Noticed, SourceKey> kept, FoundMistake mistake) {
            super(store);
            this.kept = kept;
            this.mistake = mistake;
        }

        @Override
        public <T> T change(SourceKey reader, Function<SourceChanges, T> change) {
            return store.change(reader, changes -> change.apply(new SourceWrapper(changes) {
                @Override
                public void noticed(Instant at, Noticed entry) {
                    changes.noticed(at, entry);
                    entry.report().ifPresent(_ -> kept.put(entry, reader));
                }
            }));
        }

        @Override
        public <T> T ask(ProjectId asker, Function<ProjectView, T> question) {
            return store.ask(asker, view -> question.apply(new ProjectWrapper(view) {
                @Override
                public Optional<LastReport> report(Set<SourceKey> among, EntryId report) {
                    var right = view.report(among, report);
                    return right.filter(last -> last.id().equals(report)).or(() -> kept.entrySet().stream()
                            .filter(entry -> entry.getKey().id().equals(report)
                                    && mistake.finds(among, entry.getValue(), isLast(entry)))
                            .map(entry -> new LastReport(entry.getValue(), entry.getKey().number(), report, true))
                            .findFirst()).or(() -> right);
                }
            }));
        }

        private boolean isLast(Map.Entry<Noticed, SourceKey> report) {
            return kept.entrySet().stream().filter(other -> other.getValue().equals(report.getValue())
                    && other.getKey().number() == report.getKey().number()).reduce((_, later) -> later)
                    .equals(Optional.of(report));
        }
    }

    /** Shows a project the reports of every source that differs from one of its own only in the project. */
    private static final class PassesOverTheProjectOfASource extends Wrapper {

        private final Map<SourceKey, VisibleReport> kept = new LinkedHashMap<>();

        PassesOverTheProjectOfASource(Store store) {
            super(store);
        }

        @Override
        public <T> T change(SourceKey reader, Function<SourceChanges, T> change) {
            return store.change(reader, changes -> {
                var result = change.apply(changes);
                changes.known().records().forEach(record -> record.reported().ifPresent(reported ->
                        kept.put(reader, new VisibleReport(reader, reported, record.newest(), false))));
                return result;
            });
        }

        @Override
        public <T> T ask(ProjectId asker, Function<ProjectView, T> question) {
            return store.ask(asker, view -> question.apply(new ProjectWrapper(view) {
                @Override
                public List<VisibleReport> reports() {
                    var reports = new LinkedHashSet<>(view.reports());
                    var own = reports.stream().map(report -> withoutProject(report.source())).toList();
                    kept.values().stream().filter(report -> report.source().project().isPresent()
                            && own.contains(withoutProject(report.source()))).forEach(reports::add);
                    return List.copyOf(reports);
                }
            }));
        }

        private static SourceKey withoutProject(SourceKey key) {
            return new SourceKey(key.name(), key.address(), key.branch(), key.folder(), Optional.empty());
        }
    }

    /** Gives a project something that only the owner can know. */
    private static final class KnowsTheSources extends Wrapper {

        private final BiFunction<ProjectView, List<KnownSource>, ProjectView> mistake;

        KnowsTheSources(Store store, BiFunction<ProjectView, List<KnownSource>, ProjectView> mistake) {
            super(store);
            this.mistake = mistake;
        }

        @Override
        public <T> T ask(ProjectId asker, Function<ProjectView, T> question) {
            var sources = store.ask(new Owner(Samples.ALICE), OwnerView::sources);
            return store.ask(asker, view -> question.apply(mistake.apply(view, sources)));
        }
    }

    private interface RefusedMistake {
        Map<SourceKey, Set<Integer>> apply(List<KnownSource> sources, Map<SourceKey, Set<Integer>> right);
    }

    /** Says of other records than the port asks that they were refused. */
    private static final class MistakesTheRefused extends Wrapper {

        private final RefusedMistake mistake;

        MistakesTheRefused(Store store, RefusedMistake mistake) {
            super(store);
            this.mistake = mistake;
        }

        @Override
        public <T> T ask(ProjectId asker, Function<ProjectView, T> question) {
            var sources = store.ask(new Owner(Samples.ALICE), OwnerView::sources);
            return store.ask(asker, view -> question.apply(new ProjectWrapper(view) {
                @Override
                public Map<SourceKey, Set<Integer>> refusedRecords() {
                    return mistake.apply(sources, view.refusedRecords());
                }
            }));
        }
    }

    private static final class CutsTexts extends Wrapper {

        private final UnaryOperator<String> cut;

        CutsTexts(Store store, UnaryOperator<String> cut) {
            super(store);
            this.cut = cut;
        }

        @Override
        public <T> T change(SourceKey reader, Function<SourceChanges, T> change) {
            return store.change(reader, changes -> change.apply(new SourceWrapper(changes) {
                @Override
                public void noticed(Instant at, Noticed entry) {
                    changes.noticed(at, new Noticed(entry.id(), entry.number(), entry.file(), entry.revision(),
                            entry.text(), cut.apply(entry.standings()), entry.report(), entry.question()));
                }

                @Override
                public void state(Instant at, SourceState state) {
                    changes.state(at, new SourceState(state.revision(), state.readSince(), state.failure(),
                            state.failingSince(), cut.apply(state.messages())));
                }
            }));
        }
    }

    /** Every view goes through one of the two functions. */
    private static final class Viewed extends Wrapper {

        private final Function<ProjectView, ProjectWrapper> ofAProject;
        private final Function<OwnerView, OwnerWrapper> ofTheOwner;

        Viewed(Store store, Function<ProjectView, ProjectWrapper> ofAProject,
                Function<OwnerView, OwnerWrapper> ofTheOwner) {
            super(store);
            this.ofAProject = ofAProject;
            this.ofTheOwner = ofTheOwner;
        }

        @Override
        public <T> T ask(ProjectId asker, Function<ProjectView, T> question) {
            return store.ask(asker, view -> question.apply(ofAProject.apply(view)));
        }

        @Override
        public <T> T ask(Owner asker, Function<OwnerView, T> question) {
            return store.ask(asker, view -> question.apply(ofTheOwner.apply(view)));
        }

        @Override
        public <T> T change(ProjectId asker, Function<ProjectChanges, T> change) {
            return store.change(asker, changes -> change.apply(ofAProject.apply(changes)));
        }

        @Override
        public <T> T change(Owner asker, Function<OwnerChanges, T> change) {
            return store.change(asker, changes -> change.apply(ofTheOwner.apply(changes)));
        }
    }

    private interface Drift {
        List<StoredDrift> read(OwnerView view, Optional<ProjectId> project, Optional<Long> before, int most);
    }

    /** What the owner gets. */
    private record All(List<ExceptionRequest> requests, Map<ExceptionId, RequestTexts> texts, List<Rule> rules,
            List<Entry> history) {

        Stream<Version> versions() {
            return rules.stream().flatMap(rule -> rule.versions().stream());
        }
    }

    private interface AskedMistake {
        ProjectChanges apply(All all, ProjectId asker, ProjectView view);
    }

    /** A question of a project can use what only the owner gets. */
    private static final class AskedByProjects extends Wrapper {

        private final AskedMistake mistake;

        AskedByProjects(Store store, AskedMistake mistake) {
            super(store);
            this.mistake = mistake;
        }

        @Override
        public <T> T ask(ProjectId asker, Function<ProjectView, T> question) {
            var all = all();
            return store.ask(asker, view -> question.apply(mistake.apply(all, asker, view)));
        }

        <T> T changeWithMistake(ProjectId asker, Function<ProjectChanges, T> change) {
            var all = all();
            return store.change(asker, changes -> change.apply(mistake.apply(all, asker, changes)));
        }

        private All all() {
            return store.ask(new Owner(Samples.ALICE), view -> new All(view.exceptions(), view.exceptions().stream()
                    .collect(Collectors.toMap(ExceptionRequest::id,
                            request -> view.texts(request.id()).orElseThrow())), view.rules(), view.history()));
        }
    }

    /** A version, and the place of its entry in the history. */
    private record Stored(RuleId rule, Version is, long place) {}

    /** What each word of a question finds: the rules, each with the place of its last version that has the word. */
    private record Hits(List<Map<RuleId, Long>> words) {

        Set<RuleId> rules() {
            return words.stream().flatMap(found -> found.keySet().stream()).collect(Collectors.toSet());
        }

        double best() {
            return best(this);
        }

        /** The best score; a word weighs less the more rules of {@code counted} have it. */
        double best(Hits counted) {
            return rules().stream().filter(this::hasEnough).mapToDouble(rule -> score(rule, counted)).max().orElse(0);
        }

        /** At least a third of the best, best first, then the one that was stored last. */
        List<RuleId> ranked(Hits counted, double best) {
            return ranked(counted, best, (_, _) -> 0);
        }

        /** @param equals the order of two with one score, before that of storing */
        List<RuleId> ranked(Hits counted, double best, Comparator<RuleId> equals) {
            return rules().stream().filter(this::hasEnough).filter(rule -> score(rule, counted) * 3 >= best)
                    .sorted(Comparator.<RuleId>comparingDouble(rule -> score(rule, counted)).reversed()
                            .thenComparing(equals).thenComparing(Comparator.<RuleId>comparingLong(rule -> with(rule)
                                    .mapToLong(index -> words.get(index).get(rule)).max().orElseThrow()).reversed()))
                    .toList();
        }

        private boolean hasEnough(RuleId rule) {
            return shared(rule) >= Math.min(2, words.size());
        }

        long shared(RuleId rule) {
            return with(rule).count();
        }

        /** Rounded, so that the order of adding does not show. */
        private double score(RuleId rule, Hits counted) {
            return Math.rint(1e9 * with(rule).mapToDouble(
                    index -> 1 / (1 + Math.log(Math.max(1, counted.words().get(index).size())))).sum());
        }

        private IntStream with(RuleId rule) {
            return IntStream.range(0, words.size()).filter(index -> words.get(index).containsKey(rule));
        }
    }

    /** A right search over all that the owner gets. Each broken store changes one step. */
    private static class Search extends ProjectWrapper {

        final boolean isPublic;
        private final ProjectId asker;
        private final List<Stored> versions = new ArrayList<>();
        private final int since;

        Search(All all, ProjectId asker, ProjectView view) {
            super(view);
            this.asker = asker;
            isPublic = view.project().filter(Project::isPublic).isPresent();
            since = isPublic ? becamePublic(all.history(), asker).getLast() : 0;
            for (var rule : all.rules()) {
                for (var version : rule.versions()) {
                    versions.add(new Stored(rule.id(), version, IntStream.range(0, all.history().size())
                            .filter(index -> all.history().get(index).act() instanceof Act.Proposed proposed
                                    && proposed.version().equals(version.id())).findFirst().orElseThrow()));
                }
            }
        }

        @Override
        public List<VisibleRule> alike(String text, RuleId without, int most) {
            var asked = Question.of(text).forAlike().words();
            var others = versions.stream().filter(version -> !version.rule().equals(without)).toList();
            return ranked(hits(asked, others.stream().filter(this::applies).filter(this::isFound).toList()),
                    hits(asked, others), most).stream().map(this::shown).toList();
        }

        /**
         * What the project gets.
         *
         * @param found what the project may find
         * @param everything also what is hidden from it: only a store with a mistake looks at this
         */
        List<RuleId> ranked(Hits found, Hits everything, int most) {
            return found.ranked(found, found.best()).stream().limit(most).toList();
        }

        boolean isFound(Stored version) {
            return isOwn(version) || isGiven(version);
        }

        boolean isFoundBySearchWords(Stored version) {
            return isOwn(version);
        }

        boolean isOwn(Stored version) {
            return version.is().proposedFor().equals(Optional.of(asker)) && version.place() >= since;
        }

        long place(Stored version) {
            return version.place();
        }

        Stream<String> texts(Stored version) {
            var texts = Stream.of(version.is().content().text(), version.is().content().reason());
            return isFoundBySearchWords(version) ? Stream.concat(texts, version.is().searchWords().stream()) : texts;
        }

        private boolean isGiven(Stored version) {
            return version.is().state() == State.IN_FORCE
                    && (!isPublic || version.is().publicPermission().isPresent());
        }

        boolean applies(Stored version) {
            var reach = version.is().content().reach();
            return reach.equals(new Reach.AllProjects()) || reach.equals(new Reach.OneProject(asker));
        }

        private Hits hits(List<Question.Word> asked, List<Stored> among) {
            return new Hits(asked.stream().map(word -> among.stream()
                    .filter(version -> texts(version).flatMap(text -> Words.in(text).stream()).anyMatch(word::matches))
                    .collect(Collectors.toMap(Stored::rule, this::place, Math::max))).toList());
        }

        /** The given version, else the newest own one, else, by a mistake, the newest of all. */
        private VisibleRule shown(RuleId rule) {
            return Stream.<Predicate<Stored>>of(this::isGiven, this::isOwn, _ -> true)
                    .flatMap(wanted -> versions.stream().filter(version -> version.rule().equals(rule))
                            .filter(this::applies).filter(wanted)
                            .max(Comparator.comparingInt(version -> version.is().number())).stream())
                    .findFirst().map(this::shown).orElseThrow();
        }

        private VisibleRule shown(Stored version) {
            var is = version.is();
            return view.version(is.id()).orElseGet(() -> new VisibleRule(version.rule(), List.of(new VisibleVersion(
                    is.id(), is.number(), is.content(), is.state(), false, false)), false, false, false,
                    Optional.empty()));
        }
    }

    /** Remembers when each request was stored, and shows a project its own by a wrong rule. */
    private static final class Since extends Wrapper {

        private final Map<ExceptionId, Integer> stored;
        private final BiFunction<List<Entry>, ProjectId, Integer> mistake;

        Since(Store store, Map<ExceptionId, Integer> stored, BiFunction<List<Entry>, ProjectId, Integer> mistake) {
            super(store);
            this.stored = stored;
            this.mistake = mistake;
        }

        @Override
        public <T> T ask(ProjectId asker, Function<ProjectView, T> question) {
            var since = mistake.apply(store.ask(new Owner(Samples.ALICE), OwnerView::history), asker);
            var own = store.ask(new Owner(Samples.ALICE), OwnerView::exceptions).stream()
                    .filter(request -> request.project().equals(asker) && stored.get(request.id()) >= since).toList();
            return store.ask(asker, view -> question.apply(new ProjectWrapper(view) {
                @Override
                public List<ExceptionRequest> exceptions() {
                    return own;
                }
            }));
        }

        @Override
        public <T> T change(ProjectId asker, Function<ProjectChanges, T> change) {
            var entries = store.ask(new Owner(Samples.ALICE), OwnerView::history).size();
            return store.change(asker, changes -> change.apply(new ProjectWrapper(changes) {
                @Override
                public void ask(Instant at, Identity by, ExceptionId request, DriftReport about, RequestTexts texts,
                        String digest) {
                    stored.put(request, entries);
                    super.ask(at, by, request, about, texts, digest);
                }
            }));
        }
    }

    /** Remembers digests itself, for ever. */
    private static final class FindsDrift extends Wrapper {

        private final Set<String> digests;
        private final BiFunction<ProjectId, String, String> key;

        FindsDrift(Store store, Set<String> digests, BiFunction<ProjectId, String, String> key) {
            super(store);
            this.digests = digests;
            this.key = key;
        }

        @Override
        public <T> T ask(ProjectId asker, Function<ProjectView, T> question) {
            return store.ask(asker, view -> question.apply(new ProjectWrapper(view) {
                @Override
                public boolean hasDrift(String digest) {
                    return digests.contains(key.apply(asker, digest));
                }
            }));
        }

        @Override
        public <T> T change(ProjectId asker, Function<ProjectChanges, T> change) {
            return store.change(asker, changes -> change.apply(new ProjectWrapper(changes) {
                @Override
                public void drift(Instant at, Identity by, DriftReport report, String digest) {
                    digests.add(key.apply(asker, digest));
                    super.drift(at, by, report, digest);
                }
            }));
        }
    }

    /** Never waits, but still knows which thread is inside, so that only the changes are not kept apart. */
    private static final class NoLock extends ReentrantLock {

        private static final long serialVersionUID = 1L;

        private final transient ThreadLocal<Boolean> inside = ThreadLocal.withInitial(() -> false);

        @Override
        public void lock() {
            inside.set(true);
        }

        @Override
        public void unlock() {
            inside.set(false);
        }

        @Override
        public boolean isHeldByCurrentThread() {
            return inside.get();
        }
    }
}
