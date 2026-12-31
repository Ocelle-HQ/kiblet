// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

import dev.ocelle.kiblet.core.DriftAnswer.InForce;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.stream.IntStream;

/** Short words for drift reports and requests, on the desks of a {@link DeskFixture}. */
final class ExceptionFixture {

    static final String WORK = "https://git.example/shop/pull/42";
    static final String OTHER_WORK = "https://git.example/shop/pull/50";
    static final String PLACE = "src/export/Csv.java";
    static final Case CASE_1 = new Case(WORK, PLACE);
    static final Case SAME_PLACE = new Case(OTHER_WORK, PLACE);
    static final Case SAME_WORK = new Case(WORK, "src/export/Xml.java");
    static final RequestTexts TEXTS = new RequestTexts("The format needs it.", "None.", Optional.empty());
    static final Consumer<Identity> NO_LIMIT = _ -> { };

    private ExceptionFixture() {}

    static RequestTexts because(String reason) {
        return new RequestTexts(reason, "None.", Optional.empty());
    }

    static DriftAnswer drift(ProjectDesk desk, VersionId version, Case about) {
        return desk.reportDrift(version, about, "It rounds up.", _ -> true);
    }

    static DriftAnswer drift(ProjectDesk desk, Proposal rule, Case about) {
        return drift(desk, rule.version(), about);
    }

    static InForce inForce(ProjectDesk desk, Proposal rule, Case about) {
        return assertInstanceOf(InForce.class, drift(desk, rule, about));
    }

    static AskAnswer answerTo(ProjectDesk desk, Proposal rule, Case about, String wrong, RequestTexts texts) {
        return desk.askException(rule.version(), about, wrong, texts, NO_LIMIT);
    }

    /** Asks for an exception that has to be stored. */
    static ExceptionId ask(ProjectDesk desk, Proposal rule, Case about, String wrong) {
        return ask(desk, rule, about, wrong, TEXTS);
    }

    static ExceptionId ask(ProjectDesk desk, Proposal rule, Case about, String wrong, RequestTexts texts) {
        return assertInstanceOf(AskAnswer.Waits.class, answerTo(desk, rule, about, wrong, texts)).id();
    }

    static ExceptionId allowed(DeskFixture desks, Proposal rule, Case about, String wrong) {
        var id = ask(desks.apple, rule, about, wrong);
        desks.owner.yes(id);
        return id;
    }

    static ExceptionId rejected(DeskFixture desks, Proposal rule, Case about, String wrong) {
        var id = ask(desks.apple, rule, about, wrong);
        desks.owner.no(id);
        return id;
    }

    static ExceptionId withdrawn(DeskFixture desks, Proposal rule, Case about, String wrong) {
        var id = allowed(desks, rule, about, wrong);
        desks.owner.withdraw(id);
        return id;
    }

    /** So many that wait, each for work of its own. */
    static List<ExceptionId> askInOtherWork(ProjectDesk desk, Proposal rule, int count) {
        return IntStream.range(0, count)
                .mapToObj(i -> ask(desk, rule, new Case("shop pull request " + i, PLACE), "It rounds up.")).toList();
    }

    static void assertRequests(List<ExceptionId> expected, List<ExceptionRequest> requests) {
        assertEquals(expected, requests.stream().map(ExceptionRequest::id).toList());
    }

    static void assertAsked(List<ExceptionId> expected, List<Asked> asked) {
        assertRequests(expected, asked.stream().map(Asked::request).toList());
    }

    static List<RequestState> states(List<Asked> asked) {
        return asked.stream().map(Asked::state).toList();
    }
}
