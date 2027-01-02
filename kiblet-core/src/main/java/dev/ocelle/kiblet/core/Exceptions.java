// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.summingInt;

import dev.ocelle.kiblet.core.DriftAnswer.Stored;
import dev.ocelle.kiblet.core.source.Cause;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * What the requests of a project mean now, and what follows from a drift report or a new request. The rows and the
 * order are in the contract {@code kitty-specs/kiblet-exceptions-01MB3P6E/contracts/core.md}, and where it says
 * otherwise in {@code kitty-specs/kiblet-short-exceptions-01MBB8ER/contracts/tools.md}. An exception counts only for
 * its version and its case, so every look for one compares both.
 */
final class Exceptions {

    private static final int ALLOWED_SHOWN = 10;
    private static final int ASKED_SHOWN = 5;
    private static final int ELSEWHERE_SHOWN = 3;
    private static final int LISTED = 100;
    private static final int MAX_WAITING_FOR_A_CASE = 3;
    private static final int MAX_WAITING = 20;

    private record Compared(Asked asked, Case about) { }

    private final Sight sight;
    /** The newest first. */
    private final List<Asked> all;

    /** @param requests as the view of the project gives them */
    Exceptions(Sight sight, List<ExceptionRequest> requests) {
        this.sight = sight;
        this.all = requests.stream()
                .map(request -> new Asked(request, RequestState.of(request, sight.gets(request.version())))).toList();
    }

    List<Asked> newest() {
        return all.stream().limit(LISTED).toList();
    }

    Optional<Asked> find(ExceptionId id) {
        return all.stream().filter(asked -> asked.request().id().equals(id)).findFirst();
    }

    /** How many exceptions count now, for each version that has one. */
    Map<VersionId, Integer> given() {
        return in(all, RequestState.APPROVED)
                .collect(groupingBy(asked -> asked.request().version(), summingInt(_ -> 1)));
    }

    /** As {@link ProjectDesk#exceptionsThatCount}. */
    List<Asked> thatCount(Optional<VersionId> version, Optional<String> work, Optional<String> place) {
        // Once, not for each exception: a call can bring very long ones, and the store waits meanwhile.
        var named = compared(new Case(work.orElse(""), place.orElse("")));
        return in(all, RequestState.APPROVED).filter(asked -> {
            var request = asked.request();
            return version.map(request.version()::equals).orElse(true)
                    && (work.isEmpty() || request.about().comparedWork().equals(named.work()))
                    && (place.isEmpty() || request.about().comparedPlace().equals(named.place()));
        }).toList();
    }

    /** Rows 3 to 5; empty if the project gets this version. */
    Optional<DriftAnswer> notGiven(VersionId version) {
        if (sight.gets(version)) {
            return Optional.empty();
        }
        if (sight.knows(version)) {
            return Optional.of(new DriftAnswer.CountedBefore(sight.insteadOf(version)));
        }
        return Optional.of(sight.ownProposal(version).<DriftAnswer>map(own -> own).orElseGet(DriftAnswer.Unknown::new));
    }

    /** Rows 1 and 2. What is wrong in the report plays no part: Kiblet does not judge whether it is allowed. */
    DriftAnswer inForce(DriftReport report, Stored stored) {
        var about = compared(report.about());
        // Each case is brought into its compared form once: with long texts that takes time.
        var ofVersion = all.stream().filter(asked -> asked.request().version().equals(report.version()))
                .map(asked -> new Compared(asked, compared(asked.request().about()))).toList();
        var here = ofVersion.stream().filter(one -> one.about().equals(about)).map(Compared::asked).toList();
        var allowed = in(here, RequestState.APPROVED).map(Asked::request).toList();
        var answered = here.stream().filter(other ->
                other.state() == RequestState.REJECTED || other.state() == RequestState.WITHDRAWN);
        var asked = Stream.concat(in(here, RequestState.WAITING), answered)
                .filter(other -> allowed.stream().noneMatch(yes -> isSameBreak(yes.wrong(), other.request().wrong())))
                .toList();
        var notHere = ofVersion.stream()
                .filter(one -> one.asked().state() == RequestState.APPROVED && !one.about().equals(about)).toList();
        // Only if nothing is allowed here: what may be this very case, written in another way.
        var near = allowed.isEmpty() ? notHere.stream().filter(one -> one.about().work().equals(about.work())
                || one.about().place().equals(about.place())).toList() : List.<Compared>of();
        // Of those, the ones for other work at this place are shown.
        var elsewhere = first(ELSEWHERE_SHOWN, near.stream().filter(one -> one.about().place().equals(about.place()))
                .map(one -> one.asked().request()).toList());
        return new DriftAnswer.InForce(first(ALLOWED_SHOWN, allowed), besides(ALLOWED_SHOWN, allowed),
                first(ASKED_SHOWN, asked), besides(ASKED_SHOWN, asked), elsewhere, near.size() - elsewhere.size(),
                notHere.size() - near.size(), stored);
    }

    /**
     * Why a request for a version that the project gets is not stored; empty if it can be.
     *
     * @throws Refused {@code TooManyWaiting}
     */
    Optional<AskAnswer> notStored(DriftReport about, String digest) {
        var here = here(about);
        var forThisBreak = here.stream()
                .filter(asked -> asked.state() == RequestState.WAITING || asked.state() == RequestState.APPROVED)
                .filter(asked -> isSameBreak(asked.request().wrong(), about.wrong())).findFirst();
        // What is left of this case with these words was rejected or withdrawn.
        var before = forThisBreak.or(() ->
                here.stream().filter(asked -> asked.request().digest().equals(digest)).findFirst());
        if (before.isPresent()) {
            return before.map(AskAnswer.Already::new);
        }
        var waiting = in(here, RequestState.WAITING).toList();
        if (waiting.size() >= MAX_WAITING_FOR_A_CASE) {
            return Optional.of(new AskAnswer.Full(waiting));
        }
        if (in(all, RequestState.WAITING).count() >= MAX_WAITING) {
            throw new Refused(new Reason.TooManyWaiting(MAX_WAITING));
        }
        return Optional.empty();
    }

    /** All for this version and case, whatever their state. */
    private List<Asked> here(DriftReport about) {
        return all.stream().filter(asked -> asked.request().version().equals(about.version())
                && asked.request().about().isSame(about.about())).toList();
    }

    private static Stream<Asked> in(List<Asked> among, RequestState state) {
        return among.stream().filter(asked -> asked.state() == state);
    }

    private static <T> List<T> first(int most, List<T> all) {
        return all.stream().limit(most).toList();
    }

    private static int besides(int shown, List<?> all) {
        return Math.max(0, all.size() - shown);
    }

    /** With both texts in their compared form, so that two of these are equal if the cases are the same. */
    private static Case compared(Case about) {
        return new Case(about.comparedWork(), about.comparedPlace());
    }

    private static boolean isSameBreak(String wrong, String other) {
        return plain(wrong).equals(plain(other));
    }

    /** Finds the same drift report again. */
    static String digest(DriftReport report) {
        return digest(Stream.of(report.version().value().toString(), report.about().comparedWork(),
                report.about().comparedPlace(), plain(report.wrong())).map(Optional::of));
    }

    /** Finds a request with the same words again, in any case: whoever looks must compare that too. */
    static String digest(String wrong, RequestTexts texts) {
        return digest(Stream.of(Optional.of(wrong), Optional.of(texts.reason()), Optional.of(texts.sideEffects()),
                texts.refutation()).map(text -> text.map(Exceptions::plain)));
    }

    /** With the length before each part, so that no two rows of parts give the same text. */
    private static String digest(Stream<Optional<String>> parts) {
        return Cause.fingerprint(parts.map(part -> part.map(text -> text.length() + ":" + text).orElse("-"))
                .collect(Collectors.joining()));
    }

    /**
     * A text as it is compared: white space around it and the form of its line ends do not count. No other character
     * that ends a line gets past {@link TextRules}.
     */
    private static String plain(String text) {
        return Case.trimmed(text.replace("\r\n", "\n"),
                character -> Case.isWhiteSpace(character) || character == '\n');
    }
}
