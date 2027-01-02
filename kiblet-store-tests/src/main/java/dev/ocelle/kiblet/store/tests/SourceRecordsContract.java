// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.tests;

import static dev.ocelle.kiblet.store.tests.Samples.ALICE;
import static dev.ocelle.kiblet.store.tests.Samples.APPLE;
import static dev.ocelle.kiblet.store.tests.Samples.BANANA;
import static dev.ocelle.kiblet.store.tests.Samples.BORIS;
import static dev.ocelle.kiblet.store.tests.Samples.IN_APPLE;
import static dev.ocelle.kiblet.store.tests.Samples.ROBOT;
import static dev.ocelle.kiblet.store.tests.Samples.at;
import static dev.ocelle.kiblet.store.tests.StoreContract.LONG_SECONDS;
import static dev.ocelle.kiblet.store.tests.StoreContract.SHORT_MILLIS;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.Answer;
import dev.ocelle.kiblet.core.Offer;
import dev.ocelle.kiblet.core.Owner;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.source.EntryId;
import dev.ocelle.kiblet.core.source.Failure;
import dev.ocelle.kiblet.core.source.QuestionId;
import dev.ocelle.kiblet.core.source.SourceKey;
import dev.ocelle.kiblet.core.store.Act;
import dev.ocelle.kiblet.core.store.KnownRecord;
import dev.ocelle.kiblet.core.store.KnownSource;
import dev.ocelle.kiblet.core.store.LastReport;
import dev.ocelle.kiblet.core.store.Mark;
import dev.ocelle.kiblet.core.store.Noticed;
import dev.ocelle.kiblet.core.store.OwnerChanges;
import dev.ocelle.kiblet.core.store.OwnerView;
import dev.ocelle.kiblet.core.store.Past;
import dev.ocelle.kiblet.core.store.ProjectChanges;
import dev.ocelle.kiblet.core.store.ProjectView;
import dev.ocelle.kiblet.core.store.ReportKind;
import dev.ocelle.kiblet.core.store.SourceChanges;
import dev.ocelle.kiblet.core.store.SourceState;
import dev.ocelle.kiblet.core.store.Store;
import dev.ocelle.kiblet.core.store.VisibleReport;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Future;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/**
 * What every {@link Store} must do with the records of sources. To test an adapter, extend this class and say how
 * to open a store, as for {@link StoreContract}.
 *
 * <p>It tests the sentences of the port that are marked "shared" for sources, and for the reader of a source and
 * the new methods those of {@link Store} about changes, moments, text, times and calls.
 *
 * <p>As the core does, the tests here mark only entries with a report that the asker may see, answer a question
 * once, and give every entry an identifier of its own.
 */
@Timeout(value = 20, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
public abstract class SourceRecordsContract {

    private static final SourceKey FOR_ALL = source("shared", Optional.empty());
    private static final SourceKey OF_APPLE = source("apple-records", Optional.of(APPLE));
    private static final SourceKey OF_BANANA = source("banana-records", Optional.of(BANANA));

    /** Line breaks, quotes and characters outside the first plane; not the form of the core. */
    private static final String AWKWARD = " line\nline\r\n\t'single' \"double\" `back` \\ % _ ; -- \uD83D\uDE00\u200D\n";

    /** Of a record that counts as a whole. */
    private static final String STANDINGS = "standings 1\nwhole COUNTS\n";

    private Supplier<Store> place;
    private Store store;

    /**
     * A new, empty place. Each {@code get()} opens the store at that place, so a second {@code get()} after the
     * first store was closed finds the same data.
     */
    protected abstract Supplier<Store> newPlace();

    @BeforeEach
    void openAnEmptyStore() {
        place = newPlace();
        store = place.get();
    }

    @AfterEach
    void closeTheStore() {
        store.close();
    }

    @Test
    void aSourceThatHasNothingYetIsKnownAsEmptyAndNotListed() {
        assertEquals(new KnownSource(FOR_ALL, Optional.empty(), List.of()), known(FOR_ALL),
                "known() of a source with nothing is not empty");
        assertSources("a reading that stored nothing made a source");
        assertEquals(List.of(), store.ask(APPLE, ProjectView::reports), "there is no report yet");
    }

    @Test
    void everyEntryComesBackAsStoredAlsoAfterOpeningAgain() {
        // The core passes a character zero on, and its own text too can be longer than 65,535 characters.
        var start = AWKWARD + "\0";
        var longest = start + "x".repeat(256 * 1024 - start.getBytes(StandardCharsets.UTF_8).length);
        // A store hands them to the core, so they must be of its form: each line is the name of a heading.
        var section = "differs section ";
        var standings = STANDINGS + section + longest.replace("\n", "\n" + section) + "\n";
        var reported = new Noticed(id(1), 1, "docs/a \"b\".md", "rev 1", longest, standings,
                Optional.of(ReportKind.NEW), Optional.of(question(1)));
        var newer = new Noticed(id(2), 1, "docs/moved.md", "rev 2", "", STANDINGS, Optional.empty(), Optional.empty());
        var changed = entry(3, 2, Optional.of(ReportKind.CHANGED));
        var gone = entry(4, 3, Optional.of(ReportKind.NO_LONGER_COUNTS));
        var silent = entry(5, 4, Optional.empty());

        var returned = store.change(FOR_ALL, changes -> {
            List.of(reported, newer, changed, gone, silent).forEach(entry -> changes.noticed(at(1), entry));
            return "read";
        });

        assertEquals("read", returned, "change must return what its function returned");
        var records = List.of(record(newer, Optional.of(reported)), record(changed, Optional.of(changed)),
                record(gone, Optional.of(gone)), record(silent, Optional.empty()));
        for (var opened = 0; opened < 2; opened++) {
            assertEquals(new KnownSource(FOR_ALL, Optional.empty(), records), known(FOR_ALL),
                    "known() differs from what was stored");
            assertSources("sources() differs from what was stored",
                    new KnownSource(FOR_ALL, Optional.empty(), records));
            assertReports(APPLE, new VisibleReport(FOR_ALL, reported, newer, false),
                    new VisibleReport(FOR_ALL, changed, changed, false),
                    new VisibleReport(FOR_ALL, gone, gone, false));
            reopen();
        }
    }

    @Test
    void theLastEntryAddedIsTheNewestWhateverItsTimeAndId() {
        var first = entry(9, 1, Optional.of(ReportKind.NEW));
        var second = entry(2, 1, Optional.of(ReportKind.CHANGED));
        var third = entry(1, 1, Optional.empty());

        read(FOR_ALL, at(9), first);
        read(FOR_ALL, at(2), second);
        read(FOR_ALL, at(1), third);

        assertEquals(List.of(record(third, Optional.of(second))), known(FOR_ALL).records(),
                "newest and reported must be the last ones added");
    }

    @Test
    void aReportHasTheTimeOfItsEntryAndAQuestionTheTimeItWasFirstAsked() {
        read(FOR_ALL, at(1), asking(1, 1, 1, Optional.of(ReportKind.NEW)));
        assertTimes(Optional.of(at(1)), Optional.of(at(1)));

        read(FOR_ALL, at(2), asking(2, 1, 1, Optional.empty()));
        assertTimes(Optional.of(at(1)), Optional.of(at(1)));

        read(FOR_ALL, at(3), asking(3, 1, 2, Optional.of(ReportKind.CHANGED)));
        assertTimes(Optional.of(at(3)), Optional.of(at(3)));

        read(FOR_ALL, at(4), entry(4, 1, Optional.empty()));
        assertTimes(Optional.of(at(3)), Optional.empty());

        // An old question that comes back has its old time.
        read(FOR_ALL, at(5), asking(5, 1, 1, Optional.empty()));
        reopen();
        assertTimes(Optional.of(at(3)), Optional.of(at(1)));
    }

    @Test
    void theEntryOfAnAnswerHasTheTimeOfTheAnswerAndItsQuestionKeepsItsOwn() {
        read(FOR_ALL, at(1), asking(1, 1, 1, Optional.empty()));
        assertTimes(Optional.empty(), Optional.of(at(1)));

        byOwner(changes -> changes.answer(at(2), FOR_ALL, asking(2, 1, 1, Optional.of(ReportKind.NEW)), true));

        assertTimes(Optional.of(at(2)), Optional.of(at(1)));
    }

    /** The times of the one record of {@link #FOR_ALL}, as the owner and a reading see them. */
    private void assertTimes(Optional<Instant> reported, Optional<Instant> asked) {
        var seenByTheOwner = store.ask(new Owner(ALICE), OwnerView::sources).getFirst().records().getFirst();
        var seenByAReading = store.change(FOR_ALL, SourceChanges::known).records().getFirst();
        for (var record : List.of(seenByAReading, seenByTheOwner)) {
            assertEquals(reported, record.reportedAt(), "the time of the report");
            assertEquals(asked, record.askedAt(), "the time of the question");
        }
    }

    @Test
    void theStateIsTheLastOneStored() {
        var good = new SourceState(Optional.of("rev 1"), Optional.of(at(5)), Optional.empty(), Optional.empty(),
                AWKWARD + "x".repeat(65_536));
        var failed = new SourceState(Optional.of("rev 1"), Optional.of(at(5)), Optional.of(Failure.TOO_SLOW),
                Optional.of(at(6)), "");
        var never = new SourceState(Optional.empty(), Optional.empty(), Optional.of(Failure.NO_BRANCH),
                Optional.of(at(1)), "");

        for (var state : List.of(good, failed, never)) {
            store.change(FOR_ALL, changes -> {
                // The clock of the last one has gone back.
                changes.state(state.failingSince().orElse(at(7)), state);
                return null;
            });
            reopen();

            assertEquals(Optional.of(state), known(FOR_ALL).state(), "the state differs from the last one stored");
            assertSources("a source with only a state must be listed",
                    new KnownSource(FOR_ALL, Optional.of(state), List.of()));
        }
    }

    @Test
    void sourcesThatDifferInOnePartOfTheKeyShareNothing() {
        var keys = List.of(new SourceKey("n", "a", "b", "f", Optional.empty()),
                new SourceKey("other", "a", "b", "f", Optional.empty()),
                new SourceKey("n", "other", "b", "f", Optional.empty()),
                new SourceKey("n", "a", "other", "f", Optional.empty()),
                new SourceKey("n", "a", "b", "other", Optional.empty()),
                new SourceKey("n", "a", "b", "F", Optional.empty()),
                new SourceKey("n", "a", "b", "f 'x' \"y\"", Optional.empty()),
                new SourceKey("n", "a", "b", "f", Optional.of(APPLE)),
                new SourceKey("n", "a", "b", "f", Optional.of(BANANA)));
        var expected = new KnownSource[keys.size()];
        for (var i = 0; i < keys.size(); i++) {
            var key = keys.get(i);
            // All have record 1.
            var entry = entry(i + 1, 1, Optional.of(ReportKind.NEW));
            var state = state("rev " + i);
            expected[i] = new KnownSource(key, Optional.of(state), List.of(record(entry, Optional.of(entry))));
            var seen = store.change(key, changes -> {
                var before = changes.known();
                changes.noticed(at(1), entry);
                changes.state(at(1), state);
                return before;
            });

            assertEquals(new KnownSource(key, Optional.empty(), List.of()), seen,
                    "a reader sees what another source has");
        }

        for (var source : expected) {
            assertEquals(source, known(source.key()), "a reader does not see exactly its own source");
        }
        assertSources("sources() mixes sources", expected);
        for (var project : List.of(APPLE, BANANA)) {
            assertReports(project, Stream.of(expected)
                    .filter(source -> source.key().project().map(project::equals).orElse(true))
                    .map(source -> {
                        var entry = source.records().getFirst().newest();
                        return new VisibleReport(source.key(), entry, entry, false);
                    }).toArray(VisibleReport[]::new));
        }
    }

    @Test
    void aLeftOutRecordIsOneThatEverGotANo() {
        read(FOR_ALL, at(1), asking(1, 1, 1, Optional.of(ReportKind.NEW)));
        read(FOR_ALL, at(1), asking(2, 2, 2, Optional.empty()));
        read(FOR_ALL, at(1), asking(3, 3, 3, Optional.empty()));
        read(FOR_ALL, at(1), asking(4, 4, 4, Optional.empty()));
        read(FOR_ALL, at(1), entry(5, 5, Optional.of(ReportKind.NEW)));
        assertEquals(Map.of(), leftOut(FOR_ALL), "an open question leaves no record out");

        answer(FOR_ALL, asking(6, 1, 1, Optional.of(ReportKind.CHANGED)), false);
        answer(FOR_ALL, asking(7, 2, 2, Optional.empty()), false);
        answer(FOR_ALL, asking(8, 3, 3, Optional.empty()), true);
        read(FOR_ALL, at(3), asking(9, 2, 5, Optional.empty()));
        answer(FOR_ALL, asking(10, 2, 5, Optional.of(ReportKind.CHANGED)), true);
        read(FOR_ALL, at(5), entry(11, 1, Optional.empty()));
        reopen();

        assertEquals(Set.of(1, 2), leftOut(FOR_ALL).keySet(),
                "the left out records are those that ever got a no, also after a later yes");
    }

    @Test
    void theValueOfALeftOutRecordIsItsLastEntryInAllSiblings() {
        var sibling = source("sibling", Optional.empty());
        read(FOR_ALL, at(9), asking(9, 1, 1, Optional.empty()));
        answer(FOR_ALL, asking(8, 1, 1, Optional.empty()), false);
        assertValue(id(8), "the no");

        read(sibling, at(2), entry(7, 1, Optional.empty()));
        assertValue(id(7), "a later entry of a sibling");
        read(sibling, at(2), asking(6, 1, 2, Optional.empty()));
        answer(sibling, asking(5, 1, 2, Optional.empty()), true);
        assertValue(id(5), "a later yes of a sibling");
        read(FOR_ALL, at(1), entry(4, 1, Optional.of(ReportKind.CHANGED)));
        assertValue(id(4), "a later entry of the reader");

        read(FOR_ALL, at(1), entry(3, 2, Optional.of(ReportKind.NEW)));
        read(OF_APPLE, at(1), entry(2, 1, Optional.of(ReportKind.NEW)));
        store.change(sibling, changes -> {
            changes.state(at(10), state("rev 1"));
            return null;
        });
        byOwner(changes -> changes.dealtWith(at(11), id(4)));
        reopen();

        assertValue(id(4), "what is no entry of a sibling about this record must not change it");
    }

    private void assertValue(EntryId expected, String message) {
        assertEquals(Map.of(1, expected), leftOut(FOR_ALL), message);
    }

    @Test
    void thePastOfARecordIsEveryEntryOfItsSiblingsInTheOrderAdded() {
        var other = source("sibling", Optional.empty());
        // A, B, A, B, with times and identifiers that run backwards.
        var first = asking(9, 1, 1, Optional.of(ReportKind.NEW));
        var second = asking(8, 1, 2, Optional.empty());
        var yes = asking(7, 1, 1, Optional.of(ReportKind.CHANGED));
        var no = asking(6, 1, 2, Optional.empty());
        var last = entry(5, 1, Optional.empty());
        read(FOR_ALL, at(9), first);
        read(other, at(8), second);
        read(other, at(7), entry(4, 2, Optional.of(ReportKind.NEW)));
        store.change(new Owner(ALICE), changes -> {
            changes.answer(at(6), FOR_ALL, yes, true);
            changes.answer(at(5), other, no, false);
            return null;
        });
        read(FOR_ALL, at(4), last);
        reopen();

        var expected = List.of(new Past(FOR_ALL, first, Optional.empty()), new Past(other, second, Optional.empty()),
                new Past(FOR_ALL, yes, Optional.of(true)), new Past(other, no, Optional.of(false)),
                new Past(FOR_ALL, last, Optional.empty()));
        for (var reader : List.of(FOR_ALL, other)) {
            assertEquals(expected, past(reader, 1), "past() of the record differs from what was added");
            assertEquals(List.of(), past(reader, 3), "a number without entries has no past");
        }
    }

    @Test
    void sourcesOfOneProjectSettingAreSiblings() {
        var ids = new AtomicInteger();
        var number = 0;
        for (var project : List.of(Optional.<ProjectId>empty(), Optional.of(APPLE))) {
            var siblings = List.of(new SourceKey("n", "a", "b", "f", project),
                    new SourceKey("other", "a", "b", "f", project), new SourceKey("n", "other", "b", "f", project),
                    new SourceKey("n", "a", "other", "f", project), new SourceKey("n", "a", "b", "other", project));
            // A record of its own for each setting, with a no from another source than the reader.
            var record = ++number;
            var expected = new ArrayList<Past>();
            for (var sibling : siblings) {
                var entry = asking(ids.incrementAndGet(), record, record, Optional.empty());
                read(sibling, at(1), entry);
                expected.add(new Past(sibling, entry, Optional.empty()));
            }
            var no = asking(ids.incrementAndGet(), record, record, Optional.empty());
            answer(siblings.getLast(), no, false);
            expected.add(new Past(siblings.getLast(), no, Optional.of(false)));

            for (var reader : siblings) {
                assertEquals(Map.of(record, no.id()), leftOut(reader), "a sibling does not see the no");
                assertEquals(expected, past(reader, record), "a sibling does not see the whole past");
                assertEquals(1, known(reader).records().size(), "known() is only about the reader's own source");
            }
        }
    }

    @Test
    void aReadingSeesOnlyWhatTheSourcesThatItAcceptsHave() {
        var other = source("sibling", Optional.empty());
        var asked = asking(1, 1, 1, Optional.empty());
        var no = asking(2, 1, 1, Optional.empty());
        read(other, at(1), asked);
        answer(other, no, false);
        var own = asking(3, 1, 2, Optional.empty());
        var ownNo = asking(4, 1, 2, Optional.empty());
        read(FOR_ALL, at(1), own);
        answer(FOR_ALL, ownNo, false);
        var last = entry(5, 1, Optional.empty());
        read(other, at(1), last);
        // Record 2 has a no only in the other source.
        var alone = asking(6, 2, 3, Optional.empty());
        answer(other, alone, false);
        read(FOR_ALL, at(1), entry(7, 2, Optional.empty()));
        read(OF_APPLE, at(1), entry(8, 1, Optional.empty()));

        var ofOwn = List.of(new Past(FOR_ALL, own, Optional.empty()), new Past(FOR_ALL, ownNo, Optional.of(false)));
        var ofOther = List.of(new Past(other, asked, Optional.empty()), new Past(other, no, Optional.of(false)),
                new Past(other, last, Optional.empty()));
        assertAccepted(FOR_ALL::equals, Map.of(1, id(4)), ofOwn);
        assertAccepted(other::equals, Map.of(1, id(5), 2, id(6)), ofOther);
        assertAccepted(_ -> false, Map.of(), List.of());
    }

    /** For a reading of the source for all projects, about record 1. */
    private void assertAccepted(Predicate<SourceKey> which, Map<Integer, EntryId> leftOut, List<Past> past) {
        Predicate<SourceKey> ofTheSetting = key -> {
            assertEquals(Optional.empty(), key.project(), "asked about a source of another project setting");
            return which.test(key);
        };
        store.change(FOR_ALL, changes -> {
            assertEquals(leftOut, changes.leftOutRecords(ofTheSetting),
                    "leftOutRecords() uses other sources than those that were accepted");
            var found = new ArrayList<Past>();
            changes.past(1, ofTheSetting, found::add);
            assertEquals(past, found, "past() uses other sources than those that were accepted");
            return null;
        });
    }

    @Test
    void aReadingSeesNothingOfAnotherProjectSetting() {
        var ids = new AtomicInteger();
        var sources = List.of(FOR_ALL, OF_APPLE, OF_BANANA);
        var entries = new HashMap<SourceKey, List<Past>>();
        var leftOutOf = new HashMap<SourceKey, Map<Integer, EntryId>>();
        for (var index = 0; index < sources.size(); index++) {
            var source = sources.get(index);
            // All have record 1, and each one a record of its own besides.
            for (var record : List.of(1, index + 2)) {
                var asked = asking(ids.incrementAndGet(), record, ids.get(), Optional.empty());
                read(source, at(1), asked);
                var no = asking(ids.incrementAndGet(), record, ids.get() - 1, Optional.empty());
                answer(source, no, false);
                leftOutOf.computeIfAbsent(source, key -> new HashMap<>()).put(record, no.id());
                if (record == 1) {
                    entries.put(source, List.of(new Past(source, asked, Optional.empty()),
                            new Past(source, no, Optional.of(false))));
                }
            }
        }

        // And each one has, without a no, the numbers that only another one left out.
        var withoutNo = new HashMap<SourceKey, Map<Integer, Past>>();
        for (var index = 0; index < sources.size(); index++) {
            var source = sources.get(index);
            for (var record = 2; record <= 4; record++) {
                if (record != index + 2) {
                    var entry = entry(ids.incrementAndGet(), record, Optional.empty());
                    read(source, at(3), entry);
                    withoutNo.computeIfAbsent(source, key -> new HashMap<>()).put(record,
                            new Past(source, entry, Optional.empty()));
                }
            }
        }

        for (var index = 0; index < sources.size(); index++) {
            var reader = sources.get(index);
            var left = leftOut(reader);
            assertEquals(Set.of(1, index + 2), left.keySet(), "leftOutRecords() of another project setting");
            assertEquals(leftOutOf.get(reader), left, "the value is from another project setting");
            assertEquals(entries.get(reader), past(reader, 1), "past() of another project setting");
            for (var record : withoutNo.get(reader).entrySet()) {
                assertEquals(List.of(record.getValue()), past(reader, record.getKey()),
                        "past() of another project setting");
            }
        }
        var ofNobody = source("cherry-records", Optional.of(new ProjectId("cherry")));
        assertEquals(Map.of(), leftOut(ofNobody), "leftOutRecords() of another project setting");
        assertEquals(List.of(), past(ofNobody, 1), "past() of another project setting");
    }

    @Test
    void aReadingSeesInThePastWhatItHasAdded() {
        var asked = asking(1, 1, 1, Optional.empty());
        read(FOR_ALL, at(1), asked);
        var no = asking(2, 1, 1, Optional.empty());
        answer(FOR_ALL, no, false);
        var added = entry(3, 1, Optional.empty());
        var other = entry(4, 2, Optional.empty());

        store.change(FOR_ALL, changes -> {
            changes.noticed(at(2), added);
            changes.noticed(at(2), other);
            assertEquals(Map.of(1, added.id()), changes.leftOutRecords(_ -> true),
                    "a reading does not see its entry in leftOutRecords()");
            assertEquals(List.of(new Past(FOR_ALL, asked, Optional.empty()), new Past(FOR_ALL, no, Optional.of(false)),
                    new Past(FOR_ALL, added, Optional.empty())), pastIn(changes, 1),
                    "a reading does not see its entry in past()");
            assertEquals(List.of(new Past(FOR_ALL, other, Optional.empty())), pastIn(changes, 2),
                    "a reading does not see its entry in past()");
            return null;
        });
    }

    @Test
    void whatIsThrownWhileGoingThroughThePastReachesTheCaller() {
        read(FOR_ALL, at(1), entry(1, 1, Optional.of(ReportKind.NEW)));
        var thrown = new IllegalArgumentException("thrown by the consumer");

        var caught = assertThrows(IllegalArgumentException.class, () -> store.change(FOR_ALL, changes -> {
            changes.noticed(at(2), entry(2, 2, Optional.of(ReportKind.NEW)));
            changes.past(1, _ -> true, past -> {
                throw thrown;
            });
            return null;
        }), "what the consumer of past() threw must reach the caller unchanged");

        assertSame(thrown, caught, "what the consumer of past() threw must reach the caller unchanged");
        assertEquals(1, known(FOR_ALL).records().size(), "a reading that threw has stored something");
    }

    @Test
    void aProjectSeesTheReportsOfItsSourcesAndOfThoseForAll() {
        var all = entry(1, 1, Optional.of(ReportKind.NEW));
        var apple = entry(2, 1, Optional.of(ReportKind.NEW));
        var banana = entry(3, 1, Optional.of(ReportKind.NEW));
        read(FOR_ALL, at(1), all);
        read(OF_APPLE, at(1), apple);
        read(OF_BANANA, at(1), banana);
        read(OF_APPLE, at(2), entry(4, 2, Optional.empty()));
        var forAll = new VisibleReport(FOR_ALL, all, all, false);

        assertReports(APPLE, forAll, new VisibleReport(OF_APPLE, apple, apple, false));
        assertReports(BANANA, forAll, new VisibleReport(OF_BANANA, banana, banana, false));
        assertReports(new ProjectId("cherry"), forAll);
    }

    @Test
    void dealtWithIsTrueForAMarkOfTheAskerOrOfTheOwner() {
        var first = entry(1, 1, Optional.of(ReportKind.NEW));
        var second = entry(2, 2, Optional.of(ReportKind.NEW));
        read(FOR_ALL, at(1), first);
        read(FOR_ALL, at(1), second);

        store.change(APPLE, changes -> {
            changes.dealtWith(at(2), ROBOT, first.id());
            assertEquals(Set.of(new VisibleReport(FOR_ALL, first, first, true),
                    new VisibleReport(FOR_ALL, second, second, false)), new HashSet<>(changes.reports()),
                    "a change of a project does not see its mark");
            return null;
        });
        reopen();

        assertReports(APPLE, new VisibleReport(FOR_ALL, first, first, true),
                new VisibleReport(FOR_ALL, second, second, false));
        assertReports(BANANA, new VisibleReport(FOR_ALL, first, first, false),
                new VisibleReport(FOR_ALL, second, second, false));

        byOwner(changes -> changes.dealtWith(at(3), second.id()));
        byOwner(changes -> changes.dealtWith(at(4), first.id()));
        reopen();

        assertReports(BANANA, new VisibleReport(FOR_ALL, first, first, true),
                new VisibleReport(FOR_ALL, second, second, true));
        assertEquals(List.of(
                record(first, Optional.of(first), Map.of(),
                        new Mark(Optional.empty(), ALICE, at(4)), new Mark(Optional.of(APPLE), ROBOT, at(2))),
                record(second, Optional.of(second), Map.of(), new Mark(Optional.empty(), ALICE, at(3)))),
                known(FOR_ALL).records(), "the owner must see every mark, with its asker and time");
    }

    /**
     * issue 32: a project gets the report that it names only if it may list it. Else the core gets another one, so that
     * it has the same to do, and no time tells why.
     */
    @Test
    void aReportIsGivenIfItIsTheLastOneOfARecordOfTheNamedSources() {
        var shared = Set.of(FOR_ALL, OF_APPLE, source("never-read", Optional.empty()));
        var older = entry(1, 1, Optional.of(ReportKind.NEW));
        var last = entry(2, 1, Optional.of(ReportKind.CHANGED));
        var silent = entry(3, 1, Optional.empty());
        var never = entry(4, 2, Optional.empty());
        var apple = entry(5, 1, Optional.of(ReportKind.NEW));
        var banana = entry(6, 1, Optional.of(ReportKind.NEW));
        List.of(older, last, silent, never).forEach(entry -> read(FOR_ALL, at(1), entry));
        read(OF_APPLE, at(1), apple);
        read(OF_BANANA, at(1), banana);
        reopen();

        var ofAll = lastReport(FOR_ALL, last, silent);
        var ofApple = lastReport(OF_APPLE, apple, apple);
        assertReport(APPLE, shared, last, ofAll);
        assertReport(APPLE, shared, apple, ofApple);
        for (var other : List.of(older, silent, never, banana, unknown(99), unknown(0))) {
            assertReport(APPLE, shared, other, ofAll, ofApple);
        }
        assertReport(APPLE, Set.of(OF_APPLE), last, ofApple);
        assertReport(APPLE, Set.of(), last);
        assertReport(APPLE, Set.of(source("never-read", Optional.empty())), last);
    }

    /** issue 32, criterion 2. Older reports are asked for too, one of them of a source that is not the first one. */
    @Test
    void whatComesInPlaceOfAReportIsTheSameWhateverWasAsked() {
        var among = Set.of(FOR_ALL, OF_APPLE);
        var older = entry(50, 2, Optional.of(ReportKind.NEW));
        read(FOR_ALL, at(1), older);
        read(OF_APPLE, at(1), entry(150, 2, Optional.of(ReportKind.NEW)));
        for (var number = 1; number <= 3; number++) {
            read(FOR_ALL, at(1), entry(100 - 10 * number, number, Optional.of(ReportKind.CHANGED)));
            read(OF_APPLE, at(1), entry(100 + 10 * number, number, Optional.of(ReportKind.NEW)));
        }
        var inPlace = new HashSet<Optional<LastReport>>();
        for (var asked : List.of(0, 50, 69, 71, 79, 81, 89, 91, 109, 111, 119, 121, 129, 131, 150, 1_000_000)) {
            inPlace.add(store.ask(APPLE, view -> view.report(among, id(asked))));
            inPlace.add(store.change(APPLE, changes -> changes.report(among, id(asked))));
        }
        assertEquals(1, inPlace.size(), () -> "what comes in place depends on what was asked: " + inPlace);
        assertTrue(inPlace.iterator().next().isPresent(), "nothing comes in place");
    }

    /** issue 32: the answer of the core for the last entry, whoever added it, and not for the one with the report. */
    @Test
    void whetherAReportMayBeNamedFollowsEveryEntryOfItsRecord() {
        var report = entry(1, 1, Optional.of(ReportKind.NEW));
        read(FOR_ALL, at(1), report);
        assertReport(APPLE, Set.of(FOR_ALL), report, new LastReport(FOR_ALL, 1, report.id(), true));

        read(FOR_ALL, at(2), with("whole WAITS", asking(2, 1, 1, Optional.empty())));
        assertReport(APPLE, Set.of(FOR_ALL), report, new LastReport(FOR_ALL, 1, report.id(), false));

        answer(FOR_ALL, asking(3, 1, 1, Optional.empty()), true);
        assertReport(APPLE, Set.of(FOR_ALL), report, new LastReport(FOR_ALL, 1, report.id(), true));

        read(FOR_ALL, at(4), with("whole WAITS", asking(4, 1, 2, Optional.empty())));
        answer(FOR_ALL, with("whole LEFT_OUT", asking(5, 1, 2, Optional.empty())), false);
        assertReport(APPLE, Set.of(FOR_ALL), report, new LastReport(FOR_ALL, 1, report.id(), false));

        read(FOR_ALL, at(6), entry(6, 1, Optional.empty()));
        reopen();
        assertReport(APPLE, Set.of(FOR_ALL), report, new LastReport(FOR_ALL, 1, report.id(), true));

        // The list is new, so the report was about both decisions. The other way round it would be offered.
        read(FOR_ALL, at(7), with("whole COUNTS\ndecision 1 COUNTS\ndecision 2 WAITS", entry(7, 1, Optional.empty())));
        assertReport(APPLE, Set.of(FOR_ALL), report, new LastReport(FOR_ALL, 1, report.id(), false));
    }

    /** A report that may not be named is not given, also if it was dealt with, and comes back unchanged. */
    @Test
    void aProjectGetsOnlyReportsThatMayBeNamed() {
        var report = entry(1, 1, Optional.of(ReportKind.NEW));
        var other = entry(2, 2, Optional.of(ReportKind.NEW));
        read(FOR_ALL, at(1), report);
        read(FOR_ALL, at(1), other);
        read(FOR_ALL, at(1), with("whole WAITS", entry(3, 3, Optional.empty())));
        store.change(APPLE, changes -> {
            changes.dealtWith(at(2), ROBOT, report.id());
            return null;
        });
        var given = new VisibleReport(FOR_ALL, other, other, false);

        read(FOR_ALL, at(3), with("whole WAITS", asking(4, 1, 1, Optional.empty())));
        assertReports(APPLE, given);
        assertReports(BANANA, given);

        var yes = asking(5, 1, 1, Optional.empty());
        answer(FOR_ALL, yes, true);
        assertReports(APPLE, given, new VisibleReport(FOR_ALL, report, yes, true));
        assertReports(BANANA, given, new VisibleReport(FOR_ALL, report, yes, false));

        answer(FOR_ALL, with("whole LEFT_OUT", asking(6, 1, 1, Optional.empty())), false);
        reopen();
        assertReports(APPLE, given);
        assertEquals(3, known(FOR_ALL).records().size(), "the source keeps what a project does not get");
    }

    /** As {@link #whetherAReportMayBeNamedFollowsEveryEntryOfItsRecord}, with what nobody thought of. */
    @Test
    void whetherAReportMayBeNamedIsWhatTheCoreSaysForTheList() {
        var random = new Random(32);
        var stands = List.of("whole COUNTS", "whole WAITS", "whole LEFT_OUT", "whole NO_LONGER_COUNTS",
                "whole COUNTS\ndecision 1 COUNTS\ndecision 2 COUNTS",
                "whole COUNTS\ndecision 1 COUNTS\ndecision 2 WAITS", "whole COUNTS\ndecision 2 COUNTS");
        var seen = new HashSet<Boolean>();
        var reports = new HashMap<List<Object>, Noticed>();
        var given = new HashMap<List<Object>, VisibleReport>();
        for (var step = 1; step <= 200; step++) {
            var source = random.nextBoolean() ? FOR_ALL : OF_APPLE;
            var kind = random.nextInt(4) == 0 ? Optional.of(ReportKind.CHANGED) : Optional.<ReportKind>empty();
            var entry = with(stands.get(random.nextInt(stands.size())),
                    asking(step, 1 + random.nextInt(3), step, kind));
            if (kind.isEmpty() && random.nextBoolean()) {
                answer(source, entry, random.nextBoolean());
            } else {
                read(source, at(step), entry);
            }
            kind.ifPresent(_ -> reports.put(List.of(source, entry.number()), entry));
            var reported = reports.get(List.of(source, entry.number()));
            if (reported != null) {
                var expected = lastReport(source, reported, entry);
                seen.add(expected.mayBeNamed());
                assertReport(APPLE, Set.of(FOR_ALL, OF_APPLE), reported, expected);
                var record = List.<Object>of(source, entry.number());
                given.put(record, new VisibleReport(source, reported, entry, false));
                if (!expected.mayBeNamed()) {
                    given.remove(record);
                }
                assertReports(APPLE, given.values().toArray(VisibleReport[]::new));
            }
        }
        assertEquals(Set.of(true, false), seen);
    }

    private static Noticed with(String standings, Noticed entry) {
        return new Noticed(entry.id(), entry.number(), entry.file(), entry.revision(), entry.text(),
                "standings 1\n" + standings + "\n", entry.report(), entry.question());
    }

    private static Noticed unknown(int id) {
        return entry(id, 1, Optional.of(ReportKind.NEW));
    }

    @Test
    void aReportOfAPlaceWithTwoNamesIsGivenUnderItsOwnName() {
        var renamed = new SourceKey("renamed", FOR_ALL.address(), FOR_ALL.branch(), FOR_ALL.folder(),
                FOR_ALL.project());
        var before = entry(1, 1, Optional.of(ReportKind.NEW));
        var after = entry(2, 1, Optional.of(ReportKind.NEW));
        read(FOR_ALL, at(1), before);
        read(renamed, at(2), after);

        assertReport(APPLE, Set.of(renamed), after, lastReport(renamed, after, after));
        assertReport(APPLE, Set.of(renamed), before, lastReport(renamed, after, after));
        assertReport(APPLE, Set.of(FOR_ALL, renamed), before, lastReport(FOR_ALL, before, before));
    }

    @Test
    void aReportThatWasDealtWithIsGiven() {
        var entry = entry(1, 1, Optional.of(ReportKind.NEW));
        var other = entry(2, 2, Optional.of(ReportKind.NEW));
        read(FOR_ALL, at(1), entry);
        read(FOR_ALL, at(1), other);
        store.change(BANANA, changes -> {
            changes.dealtWith(at(2), ROBOT, entry.id());
            return null;
        });
        byOwner(changes -> changes.dealtWith(at(3), other.id()));

        for (var project : List.of(APPLE, BANANA)) {
            assertReport(project, Set.of(FOR_ALL), entry, lastReport(FOR_ALL, entry, entry));
            assertReport(project, Set.of(FOR_ALL), other, lastReport(FOR_ALL, other, other));
        }
    }

    @Test
    void theMarksAreThoseOfTheLastReport() {
        var first = entry(1, 1, Optional.of(ReportKind.NEW));
        read(FOR_ALL, at(1), first);
        store.change(APPLE, changes -> {
            changes.dealtWith(at(2), ROBOT, first.id());
            return null;
        });
        var silent = entry(2, 1, Optional.empty());
        read(FOR_ALL, at(3), silent);

        assertReports(APPLE, new VisibleReport(FOR_ALL, first, silent, true));

        var next = entry(3, 1, Optional.of(ReportKind.CHANGED));
        read(FOR_ALL, at(4), next);

        assertReports(APPLE, new VisibleReport(FOR_ALL, next, next, false));
        assertEquals(List.of(record(next, Optional.of(next))), known(FOR_ALL).records(),
                "a new report has no marks");
    }

    @Test
    void aSecondMarkOfTheSameAskerChangesNothing() {
        var entry = entry(1, 1, Optional.of(ReportKind.NEW));
        read(FOR_ALL, at(1), entry);

        for (var minute = 2; minute <= 4; minute += 2) {
            var time = at(minute);
            var by = minute == 2 ? ROBOT : BORIS;
            store.change(APPLE, changes -> {
                changes.dealtWith(time, by, entry.id());
                changes.dealtWith(time.plusSeconds(60), by, entry.id());
                return null;
            });
            var owner = minute == 2 ? ALICE : BORIS;
            store.change(new Owner(owner), changes -> {
                changes.dealtWith(time, entry.id());
                changes.dealtWith(time.plusSeconds(60), entry.id());
                return null;
            });
        }
        reopen();

        assertEquals(List.of(record(entry, Optional.of(entry), Map.of(),
                new Mark(Optional.empty(), ALICE, at(2)), new Mark(Optional.of(APPLE), ROBOT, at(2)))),
                known(FOR_ALL).records(), "a second mark of an asker must change nothing");
    }

    @Test
    void anAnswerStoresTheEntryAndWithItTheAnswer() {
        var asked = asking(1, 1, 1, Optional.of(ReportKind.NEW));
        read(FOR_ALL, at(1), asked);
        // A later entry with the same question, and then the answer.
        read(FOR_ALL, at(2), asking(2, 1, 1, Optional.empty()));
        var yes = asking(3, 1, 1, Optional.of(ReportKind.CHANGED));
        var first = new Answer(true, ALICE, at(3));

        store.change(new Owner(ALICE), changes -> {
            changes.answer(at(3), FOR_ALL, yes, true);
            assertEquals(List.of(record(yes, Optional.of(yes), Map.of(question(1), first))),
                    records(changes.sources().getFirst()), "a change does not see its own answer");
            return null;
        });
        reopen();

        assertEquals(List.of(record(yes, Optional.of(yes), Map.of(question(1), first))), known(FOR_ALL).records(),
                "an answer must store its entry and the answer");

        // Every answer that a record ever got stays, whatever follows.
        var after = asking(4, 1, 2, Optional.empty());
        read(FOR_ALL, at(4), after);
        var no = asking(5, 1, 2, Optional.empty());
        store.change(new Owner(BORIS), changes -> {
            changes.answer(at(5), FOR_ALL, no, false);
            return null;
        });
        var last = entry(6, 1, Optional.empty());
        read(FOR_ALL, at(6), last);
        reopen();

        var expected = record(last, Optional.of(yes),
                Map.of(question(1), first, question(2), new Answer(false, BORIS, at(5))));
        assertEquals(List.of(expected), known(FOR_ALL).records(), "an answer must stay");
        assertSources("sources() must have the answers",
                new KnownSource(FOR_ALL, Optional.empty(), List.of(expected)));
    }

    @Test
    void anAnswerIsOnlyAtItsOwnRecordAndSource() {
        var other = entry(1, 1, Optional.of(ReportKind.NEW));
        var one = asking(2, 1, 1, Optional.empty());
        var two = asking(3, 2, 2, Optional.empty());
        read(FOR_ALL, at(1), other);
        read(OF_APPLE, at(1), one);
        read(OF_APPLE, at(1), two);
        var yesOne = asking(4, 1, 1, Optional.of(ReportKind.NEW));
        var noTwo = asking(5, 2, 2, Optional.of(ReportKind.NEW));

        byOwner(changes -> changes.answer(at(2), OF_APPLE, yesOne, true));
        byOwner(changes -> changes.answer(at(3), OF_APPLE, noTwo, false));
        reopen();

        assertSources("an answer is not only at its own record and source",
                new KnownSource(FOR_ALL, Optional.empty(), List.of(record(other, Optional.of(other)))),
                new KnownSource(OF_APPLE, Optional.empty(), List.of(
                        record(yesOne, Optional.of(yesOne),
                                Map.of(question(1), new Answer(true, ALICE, at(2)))),
                        record(noTwo, Optional.of(noTwo),
                                Map.of(question(2), new Answer(false, ALICE, at(3)))))));
        assertReports(APPLE, new VisibleReport(FOR_ALL, other, other, false),
                new VisibleReport(OF_APPLE, yesOne, yesOne, false),
                new VisibleReport(OF_APPLE, noTwo, noTwo, false));
    }

    @Test
    void aRecordIsRefusedAfterANoAlsoWithoutAReport() {
        read(FOR_ALL, at(1), asking(1, 1, 1, Optional.empty()));
        read(FOR_ALL, at(1), entry(2, 2, Optional.of(ReportKind.NEW)));

        byOwner(changes -> changes.answer(at(2), FOR_ALL, asking(3, 1, 1, Optional.empty()), false));
        assertRefused(APPLE, Map.of(FOR_ALL, Set.of(1)));
        reopen();

        assertRefused(APPLE, Map.of(FOR_ALL, Set.of(1)));
    }

    @Test
    void aRefusedRecordStaysOneAfterEveryLaterEntry() {
        read(FOR_ALL, at(1), asking(1, 1, 1, Optional.of(ReportKind.NEW)));
        byOwner(changes -> changes.answer(at(2), FOR_ALL, asking(2, 1, 1, Optional.of(ReportKind.CHANGED)), false));

        read(FOR_ALL, at(3), entry(3, 1, Optional.of(ReportKind.CHANGED)));
        assertRefused(APPLE, Map.of(FOR_ALL, Set.of(1)));

        read(FOR_ALL, at(4), asking(4, 1, 2, Optional.empty()));
        byOwner(changes -> changes.answer(at(5), FOR_ALL, asking(5, 1, 2, Optional.of(ReportKind.CHANGED)), true));
        assertRefused(APPLE, Map.of(FOR_ALL, Set.of(1)));
    }

    @Test
    void aYesOrAnOpenQuestionRefusesNoRecord() {
        read(FOR_ALL, at(1), asking(1, 1, 1, Optional.of(ReportKind.NEW)));
        read(FOR_ALL, at(1), asking(2, 2, 2, Optional.of(ReportKind.NEW)));

        byOwner(changes -> changes.answer(at(2), FOR_ALL, asking(3, 1, 1, Optional.of(ReportKind.CHANGED)), true));

        assertRefused(APPLE, Map.of());
    }

    @Test
    void aProjectGetsTheRefusedRecordsOfItsSourcesAndOfThoseForAll() {
        // Each source has records 1 to 3 and another one of them refused, so that none can stand for another.
        var refused = Map.of(FOR_ALL, 1, OF_APPLE, 2, OF_BANANA, 3);
        var ids = new AtomicInteger();
        refused.forEach((source, number) -> {
            for (var record = 1; record <= 3; record++) {
                read(source, at(1), asking(ids.incrementAndGet(), record, ids.get(), Optional.of(ReportKind.NEW)));
                if (record == number) {
                    var question = ids.get();
                    var no = asking(ids.incrementAndGet(), number, question, Optional.of(ReportKind.CHANGED));
                    byOwner(changes -> changes.answer(at(2), source, no, false));
                }
            }
        });

        assertRefused(APPLE, Map.of(FOR_ALL, Set.of(1), OF_APPLE, Set.of(2)));
        assertRefused(BANANA, Map.of(FOR_ALL, Set.of(1), OF_BANANA, Set.of(3)));
        assertRefused(new ProjectId("cherry"), Map.of(FOR_ALL, Set.of(1)));
    }

    @Test
    void everyAskerHasAMarkOfItsOwn() {
        var first = entry(1, 1, Optional.of(ReportKind.NEW));
        var second = entry(2, 2, Optional.of(ReportKind.NEW));
        read(FOR_ALL, at(1), first);
        read(FOR_ALL, at(1), second);

        for (var project : List.of(APPLE, BANANA)) {
            store.change(project, changes -> {
                changes.dealtWith(at(2), ROBOT, first.id());
                return null;
            });
        }

        assertReports(APPLE, new VisibleReport(FOR_ALL, first, first, true),
                new VisibleReport(FOR_ALL, second, second, false));
        assertReports(BANANA, new VisibleReport(FOR_ALL, first, first, true),
                new VisibleReport(FOR_ALL, second, second, false));

        byOwner(changes -> {
            changes.dealtWith(at(3), second.id());
            assertEquals(1, records(changes.sources().getFirst()).getLast().marks().size(),
                    "a change of the owner does not see its mark");
        });
        store.change(APPLE, changes -> {
            changes.dealtWith(at(4), ROBOT, second.id());
            return null;
        });
        reopen();

        assertEquals(List.of(
                record(first, Optional.of(first), Map.of(), new Mark(Optional.of(APPLE), ROBOT, at(2)),
                        new Mark(Optional.of(BANANA), ROBOT, at(2))),
                record(second, Optional.of(second), Map.of(), new Mark(Optional.empty(), ALICE, at(3)),
                        new Mark(Optional.of(APPLE), ROBOT, at(4)))),
                known(FOR_ALL).records(), "every asker must have a mark of its own");
    }

    @Test
    void nothingAboutASourceAddsToTheHistoryOrChangesARule() {
        byOwner(changes -> {
            changes.add(at(1), new Act.ProjectMade(
                    Samples.project(APPLE, "Apple", false)));
            changes.add(at(2), Samples.proposed(1, 11, 1, Samples.content("one", IN_APPLE)));
        });
        var history = store.ask(new Owner(ALICE), OwnerView::history);
        var rules = store.ask(new Owner(ALICE), OwnerView::rules);
        var seen = store.ask(APPLE, ProjectView::approved);
        var asked = asking(1, 1, 1, Optional.of(ReportKind.NEW));

        read(FOR_ALL, at(3), asked);
        store.change(FOR_ALL, changes -> {
            changes.state(at(3), state("rev 1"));
            return null;
        });
        byOwner(changes -> {
            changes.answer(at(4), FOR_ALL, asking(2, 1, 1, Optional.of(ReportKind.CHANGED)), true);
            changes.dealtWith(at(5), id(2));
        });
        store.change(APPLE, changes -> {
            changes.dealtWith(at(6), ROBOT, id(2));
            return null;
        });

        assertEquals(history, store.ask(new Owner(ALICE), OwnerView::history), "history() has changed");
        assertEquals(rules, store.ask(new Owner(ALICE), OwnerView::rules), "rules() has changed");
        assertEquals(seen, store.ask(APPLE, ProjectView::approved), "approved() of a project has changed");
    }

    @Test
    void aReadingThatThrowsStoresNothing() {
        var thrown = new Error("thrown by the function");
        var entry = entry(1, 1, Optional.of(ReportKind.NEW));

        var caught = assertThrows(Error.class, () -> store.change(FOR_ALL, changes -> {
            changes.noticed(at(1), entry);
            changes.state(at(1), state("rev 1"));
            throw thrown;
        }));

        assertSame(thrown, caught, "what the function threw must reach the caller unchanged");
        assertSources("a reading that threw has stored something");
        read(FOR_ALL, at(2), entry);
        reopen();
        assertEquals(new KnownSource(FOR_ALL, Optional.empty(), List.of(record(entry, Optional.of(entry)))),
                known(FOR_ALL), "the next reading must be stored");
    }

    @Test
    void anAnswerOrAMarkOfAChangeThatThrowsIsNotKept() {
        var asked = asking(1, 1, 1, Optional.of(ReportKind.NEW));
        read(FOR_ALL, at(1), asked);
        var thrown = new IllegalArgumentException("thrown by the function");

        assertSame(thrown, assertThrows(IllegalArgumentException.class, () -> byOwner(changes -> {
            changes.dealtWith(at(2), asked.id());
            changes.answer(at(2), FOR_ALL, asking(2, 1, 1, Optional.of(ReportKind.CHANGED)), true);
            throw thrown;
        })));
        assertSame(thrown, assertThrows(IllegalArgumentException.class, () -> store.change(APPLE, changes -> {
            changes.dealtWith(at(2), ROBOT, asked.id());
            throw thrown;
        })));

        assertEquals(List.of(record(asked, Optional.of(asked))), known(FOR_ALL).records(),
                "a change that threw has stored an answer or a mark");
    }

    @Test
    void aRuleEntryAndAMarkAreStoredTogetherOrNotAtAll() {
        var entry = entry(1, 1, Optional.of(ReportKind.NEW));
        read(FOR_ALL, at(1), entry);
        byOwner(changes -> changes.add(at(1),
                new Act.ProjectMade(Samples.project(APPLE, "Apple", false))));
        var ofApple = Samples.proposed(1, 11, 1, Samples.content("one", IN_APPLE));
        var ofOwner = Samples.proposed(2, 21, 1, Samples.content("two", IN_APPLE));
        Consumer<ProjectChanges> byTheProject = changes -> {
            changes.propose(at(2), ROBOT, ofApple);
            changes.dealtWith(at(2), ROBOT, entry.id());
        };
        Consumer<OwnerChanges> byTheOwner = changes -> {
            changes.add(at(3), ofOwner);
            changes.dealtWith(at(3), entry.id());
        };
        var thrown = new IllegalStateException("thrown by the function");

        assertThrows(IllegalStateException.class, () -> store.change(APPLE, changes -> {
            byTheProject.accept(changes);
            throw thrown;
        }));
        assertThrows(IllegalStateException.class, () -> byOwner(changes -> {
            byTheOwner.accept(changes);
            throw thrown;
        }));
        assertRulesAndMarks(0, 0);

        store.change(APPLE, changes -> {
            byTheProject.accept(changes);
            return null;
        });
        byOwner(byTheOwner);
        reopen();
        assertRulesAndMarks(2, 2);
    }

    @Test
    void aReadingSeesWhatItHasAddedAndRunsOnce() {
        var first = entry(1, 1, Optional.of(ReportKind.NEW));
        var second = entry(2, 1, Optional.empty());
        read(FOR_ALL, at(1), first);
        var runs = new AtomicInteger();

        store.change(FOR_ALL, changes -> {
            runs.incrementAndGet();
            assertEquals(List.of(record(first, Optional.of(first))), records(changes.known()),
                    "a reading does not see the state it builds on");
            changes.noticed(at(2), second);
            changes.state(at(2), state("rev 1"));
            assertEquals(List.of(record(second, Optional.of(first))), records(changes.known()),
                    "a reading does not see the entry it added");
            assertEquals(Optional.of(state("rev 1")), changes.known().state(),
                    "a reading does not see the state it added");
            return null;
        });

        assertEquals(1, runs.get(), "the function of a reading must run exactly once");
    }

    @Test
    void twoReadingsRunOneAfterTheOther() {
        var first = entry(1, 1, Optional.of(ReportKind.NEW));
        var second = entry(2, 2, Optional.of(ReportKind.NEW));

        oneAfterTheOther(
                inside -> store.change(FOR_ALL, changes -> {
                    changes.noticed(at(1), first);
                    inside.run();
                    return null;
                }),
                () -> store.change(FOR_ALL, changes -> {
                    var seen = changes.known().records().size();
                    changes.noticed(at(2), second);
                    return seen;
                }));
    }

    @Test
    void aReadingAndAChangeOfTheOwnerOrAProjectRunOneAfterTheOther() {
        var entry = entry(1, 1, Optional.of(ReportKind.NEW));
        read(FOR_ALL, at(1), entry);

        oneAfterTheOther(
                inside -> store.change(new Owner(ALICE), changes -> {
                    changes.dealtWith(at(2), entry.id());
                    inside.run();
                    return null;
                }),
                () -> store.change(FOR_ALL, changes -> changes.known().records().getFirst().marks().size()));
        oneAfterTheOther(
                inside -> store.change(FOR_ALL, changes -> {
                    changes.noticed(at(3), entry(2, 2, Optional.of(ReportKind.NEW)));
                    inside.run();
                    return null;
                }),
                () -> store.change(APPLE, changes -> changes.reports().size() - 1));
    }

    @Test
    void everythingOneQuestionReadsAboutSourcesIsFromOneMoment() {
        var first = entry(1, 1, Optional.of(ReportKind.NEW));
        read(FOR_ALL, at(1), first);
        Runnable reading = () -> read(FOR_ALL, at(2), entry(2, 2, Optional.of(ReportKind.NEW)));

        var ofOwner = store.ask(new Owner(ALICE), view -> {
            var before = view.sources();
            var other = meanwhile(reading);
            assertEquals(before, view.sources(), "one question of the owner read from two moments");
            return other;
        });
        StoreContract.resultOf(ofOwner);
        var ofProject = store.ask(APPLE, view -> {
            var before = view.reports();
            var other = meanwhile(() -> read(FOR_ALL, at(3), entry(3, 3, Optional.of(ReportKind.NEW))));
            assertEquals(before, view.reports(), "one question of a project read from two moments");
            return other;
        });
        StoreContract.resultOf(ofProject);
    }

    @Test
    void theRefusedRecordsAreFromTheMomentOfTheReports() {
        read(FOR_ALL, at(1), asking(1, 1, 1, Optional.of(ReportKind.NEW)));
        Runnable no = () -> byOwner(changes ->
                changes.answer(at(2), FOR_ALL, asking(2, 1, 1, Optional.of(ReportKind.CHANGED)), false));

        var answered = store.ask(APPLE, view -> {
            view.reports();
            var other = meanwhile(no);
            assertEquals(Map.of(), view.refusedRecords(), "refusedRecords() is from a later moment than reports()");
            return other;
        });
        StoreContract.resultOf(answered);

        assertRefused(APPLE, Map.of(FOR_ALL, Set.of(1)));
    }

    @Test
    void aCallFromInsideACallOfAReaderIsRefused() {
        List<Function<Runnable, Object>> calls = List.of(
                inside -> store.ask(APPLE, view -> run(inside)),
                inside -> store.ask(new Owner(ALICE), view -> run(inside)),
                inside -> store.change(APPLE, changes -> run(inside)),
                inside -> store.change(new Owner(ALICE), changes -> run(inside)),
                inside -> store.change(FOR_ALL, changes -> run(inside)));
        var reader = calls.getLast();

        for (var other : calls) {
            other.apply(() -> assertThrows(IllegalStateException.class, () -> reader.apply(() -> {}),
                    "a reading from inside a call must throw IllegalStateException"));
            reader.apply(() -> assertThrows(IllegalStateException.class, () -> other.apply(() -> {}),
                    "a call from inside a reading must throw IllegalStateException"));
        }
    }

    @Test
    void aReadingAfterClosingIsRefused() {
        store.close();

        assertThrows(IllegalStateException.class, () -> store.change(FOR_ALL, changes -> null),
                "a call after closing must throw IllegalStateException");
    }

    private static Object run(Runnable inside) {
        inside.run();
        return null;
    }

    /** Starts the change on another thread and gives a store that does not hold it back time to store it. */
    private static Future<Object> meanwhile(Runnable change) {
        var other = StoreContract.onAnotherThread(() -> run(change));
        StoreContract.waitAShortTimeFor(other);
        return other;
    }

    /**
     * The first change waits inside its function while the second starts. The second returns how much it sees of
     * what the first stored, which must be 1.
     */
    private static void oneAfterTheOther(Consumer<Runnable> first, Supplier<Integer> second) {
        var starts = new CountDownLatch(1);
        var runs = new CountDownLatch(1);
        var other = new FutureTask<>(() -> {
            starts.countDown();
            var seen = second.get();
            runs.countDown();
            return seen;
        });

        first.accept(() -> {
            StoreContract.start(other);
            StoreContract.await(starts, TimeUnit.SECONDS.toMillis(LONG_SECONDS));
            StoreContract.await(runs, SHORT_MILLIS);
        });
        StoreContract.resultOf(other);

        assertEquals(1, other.resultNow(), "the second change ran its function before the first was stored");
    }

    private void reopen() {
        store.close();
        store = place.get();
    }

    private void read(SourceKey source, Instant at, Noticed entry) {
        store.change(source, changes -> {
            changes.noticed(at, entry);
            return null;
        });
    }

    private void byOwner(Consumer<OwnerChanges> change) {
        store.change(new Owner(ALICE), changes -> {
            change.accept(changes);
            return null;
        });
    }

    private void answer(SourceKey source, Noticed now, boolean yes) {
        byOwner(changes -> changes.answer(at(2), source, now, yes));
    }

    private Map<Integer, EntryId> leftOut(SourceKey reader) {
        return store.change(reader, changes -> changes.leftOutRecords(_ -> true));
    }

    private List<Past> past(SourceKey reader, int number) {
        return store.change(reader, changes -> pastIn(changes, number));
    }

    private static List<Past> pastIn(SourceChanges changes, int number) {
        var found = new ArrayList<Past>();
        changes.past(number, _ -> true, found::add);
        return found;
    }

    private KnownSource known(SourceKey key) {
        return sorted(store.change(key, SourceChanges::known));
    }

    private void assertSources(String message, KnownSource... expected) {
        var sources = store.ask(new Owner(ALICE), OwnerView::sources);
        assertEquals(expected.length, sources.size(), message);
        assertEquals(Set.of(expected),
                sources.stream().map(SourceRecordsContract::sorted).collect(Collectors.toSet()), message);
    }

    /** A project sees the same in a question and in a change. */
    private void assertReports(ProjectId project, VisibleReport... expected) {
        for (var reports : List.of(store.ask(project, ProjectView::reports),
                store.change(project, ProjectChanges::reports))) {
            var message = "reports() of project " + project.value() + " differs";
            assertEquals(expected.length, reports.size(), message);
            assertEquals(Set.of(expected), new HashSet<>(reports), message);
        }
    }

    private static LastReport lastReport(SourceKey source, Noticed reported, Noticed newest) {
        return new LastReport(source, reported.number(), reported.id(),
                Offer.holds(reported.standings(), newest.standings()));
    }

    /**
     * In a question and in a change.
     *
     * @param expected one of these, as it is not promised which one comes for an identifier that is not there. None if
     *     there is none
     */
    private void assertReport(ProjectId project, Set<SourceKey> among, Noticed named, LastReport... expected) {
        for (var report : List.of(store.ask(project, view -> view.report(among, named.id())),
                store.change(project, changes -> changes.report(among, named.id())))) {
            assertTrue(report.map(List.of(expected)::contains).orElse(expected.length == 0),
                    () -> "report() of project " + project.value() + " differs for entry " + named.id().value()
                            + ": " + report);
        }
    }

    /** A project gets the same in a question and in a change. */
    private void assertRefused(ProjectId project, Map<SourceKey, Set<Integer>> expected) {
        for (var refused : List.of(store.ask(project, ProjectView::refusedRecords),
                store.change(project, ProjectChanges::refusedRecords))) {
            assertEquals(expected, refused, "refusedRecords() of project " + project.value() + " differs");
        }
    }

    private void assertRulesAndMarks(int rules, int marks) {
        assertEquals(rules, store.ask(new Owner(ALICE), OwnerView::rules).size(), "the number of rules");
        assertEquals(marks, known(FOR_ALL).records().getFirst().marks().size(), "the number of marks");
    }

    /** Records by number and marks by project, the owner's first, as {@link #record} wants them. */
    private static KnownSource sorted(KnownSource source) {
        return new KnownSource(source.key(), source.state(), records(source));
    }

    private static List<KnownRecord> records(KnownSource source) {
        return source.records().stream()
                .sorted(Comparator.comparingInt(record -> record.newest().number()))
                .map(record -> new KnownRecord(record.newest(), record.reported(), some(record.reportedAt()),
                        some(record.askedAt()), record.answers(), record.marks().stream()
                                .sorted(Comparator.comparing(mark -> mark.project().map(ProjectId::value).orElse("")))
                                .toList()))
                .toList();
    }

    private static KnownRecord record(Noticed newest, Optional<Noticed> reported) {
        return record(newest, reported, Map.of());
    }

    private static KnownRecord record(Noticed newest, Optional<Noticed> reported, Map<QuestionId, Answer> answers,
            Mark... marks) {
        return new KnownRecord(newest, reported, some(reported.map(entry -> Instant.EPOCH)),
                some(newest.question().map(question -> Instant.EPOCH)), answers, List.of(marks));
    }

    /** Only whether a time is there. The tests of the times compare the times themselves. */
    private static Optional<Instant> some(Optional<Instant> time) {
        return time.map(at -> Instant.EPOCH);
    }

    private static SourceKey source(String name, Optional<ProjectId> project) {
        return new SourceKey(name, "https://example.org/" + name + ".git", "main", "docs", project);
    }

    private static SourceState state(String revision) {
        return new SourceState(Optional.of(revision), Optional.of(at(1)), Optional.empty(), Optional.empty(), "");
    }

    private static EntryId id(int number) {
        return new EntryId(new UUID(3, number));
    }

    private static QuestionId question(int number) {
        return new QuestionId(new UUID(4, number));
    }

    private static Noticed entry(int id, int number, Optional<ReportKind> report) {
        return new Noticed(id(id), number, "docs/adr-" + number + ".md", "rev " + id, "text " + id + AWKWARD,
                STANDINGS + "differs decision " + id + "\n", report, Optional.empty());
    }

    private static Noticed asking(int id, int number, int question, Optional<ReportKind> report) {
        var entry = entry(id, number, report);
        return new Noticed(entry.id(), number, entry.file(), entry.revision(), entry.text(), entry.standings(),
                report, Optional.of(question(question)));
    }
}
