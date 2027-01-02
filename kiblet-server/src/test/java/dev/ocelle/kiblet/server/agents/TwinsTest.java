// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.agents;

import static dev.ocelle.kiblet.server.agents.Twins.CLOSED;
import static dev.ocelle.kiblet.server.agents.Twins.CLOSED_OF_SHOP;
import static dev.ocelle.kiblet.server.agents.Twins.ENDED;
import static dev.ocelle.kiblet.server.agents.Twins.FOR_ALL;
import static dev.ocelle.kiblet.server.agents.Twins.FOR_OTHER;
import static dev.ocelle.kiblet.server.agents.Twins.FOR_SHOP;
import static dev.ocelle.kiblet.server.agents.Twins.OUT_OF_SETTINGS;
import static dev.ocelle.kiblet.server.agents.Twins.OF_OTHER;
import static dev.ocelle.kiblet.server.agents.Twins.OPEN;
import static dev.ocelle.kiblet.server.agents.Twins.OTHER;
import static dev.ocelle.kiblet.server.agents.Twins.SHOP;
import static dev.ocelle.kiblet.server.agents.Twins.STORED;
import static dev.ocelle.kiblet.server.agents.Twins.WAITS;
import static dev.ocelle.kiblet.server.agents.Twins.replaces;
import static dev.ocelle.kiblet.server.agents.Twins.rule;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.AskAnswer;
import dev.ocelle.kiblet.core.Asked;
import dev.ocelle.kiblet.core.Case;
import dev.ocelle.kiblet.core.ExceptionRequest;
import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.Limit;
import dev.ocelle.kiblet.core.Link;
import dev.ocelle.kiblet.core.OwnProposal;
import dev.ocelle.kiblet.core.OwnProposals;
import dev.ocelle.kiblet.core.Owner;
import dev.ocelle.kiblet.core.ProjectDesk;
import dev.ocelle.kiblet.core.Proposal;
import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.RequestState;
import dev.ocelle.kiblet.core.RequestTexts;
import dev.ocelle.kiblet.core.RuleId;
import dev.ocelle.kiblet.core.SourceView;
import dev.ocelle.kiblet.core.State;
import dev.ocelle.kiblet.core.Version;
import dev.ocelle.kiblet.core.VersionId;
import dev.ocelle.kiblet.core.WorkKind;
import dev.ocelle.kiblet.core.source.EntryId;
import dev.ocelle.kiblet.core.source.SourceKey;
import dev.ocelle.kiblet.server.agents.Twins.Leak;
import dev.ocelle.kiblet.server.agents.Twins.Server;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * No answer to an agent depends on something that its project may not see (FR-014 and SC-002 of the mission
 * {@code kiblet-agents-01MB0V5J}). Each pair is one hidden thing. The planted leaks show that the pairs can fail, and
 * the exceptions that the core and the specification name are written down with both answers.
 */
@Execution(ExecutionMode.CONCURRENT)
class TwinsTest {

    private static final String OLD = "Old.";
    private static final Consumer<Server> NOTHING = _ -> {
        // The other server has nothing in place of what is hidden.
    };

    /**
     * @param hidden is there on one server
     * @param instead is there on the other
     * @param ownAgain what the shop is told when it sends its proposal again
     */
    record Pair(String name, boolean isPublic, Consumer<Server> hidden, Consumer<Server> instead, String ownAgain) {

        Twins twins(Leak leak) {
            return new Twins(isPublic, hidden, instead, leak);
        }

        @Override
        public String toString() {
            return name + (isPublic ? ", public" : ", private");
        }
    }

    private static Pair inPublic(String name, Consumer<Server> hidden, Consumer<Server> instead, String ownAgain) {
        return new Pair(name, true, hidden, instead, ownAgain);
    }

    private static Pair inPublic(String name, Consumer<Server> hidden) {
        return inPublic(name, hidden, NOTHING, WAITS);
    }

    static Stream<Pair> pairs() {
        return Stream.concat(Stream.of(false, true).flatMap(TwinsTest::alwaysHidden), hiddenInPublic());
    }

    // issue 28, criteria 4 and 5: what is hidden has the words of the question

    private static final List<String> WORDS_OF_OTHERS = List.of("walnoot", "vlinder", "trompet", "kapstok");

    /** One that has more of the words than all others, and enough to make a rare word a common one. */
    private static List<String> better(String name) {
        return Stream.concat(Stream.of("vlinder trompet kapstok zeilboot walnoot " + name),
                IntStream.range(0, 11).mapToObj(number -> Twins.FILLER + "walnoot vlinder " + name + number)).toList();
    }

    /**
     * Several hidden things in one story, as each story takes long.
     *
     * @param names a word in the text of each, so that a leak of that one alone can be planted
     * @param ofShop how many of them are a hidden yes to a proposal of the shop
     */
    record Alike(Pair pair, List<String> names, int ofShop) {

        @Override
        public String toString() {
            return pair.toString();
        }
    }

    static Stream<Alike> alike() {
        var withoutPermission = new Pair("without permission, with the same words", true,
                amongRules(s -> withoutPermission(s, true)), amongRules(s -> withoutPermission(s, false)), STORED);
        return Stream.of(ofOthers(false), ofOthers(true), new Alike(withoutPermission,
                List.of("before", "never", "gone", "yes", "withdrawn", "newer", "older"), 4));
    }

    /** Between rules that the shop gets, so that the order of storing counts too. */
    private static Consumer<Server> amongRules(Consumer<Server> story) {
        return server -> {
            Twins.ALIKE_ONE.forEach(text -> server.release(rule(text, FOR_ALL)));
            story.accept(server);
            Twins.ALIKE_TWO.forEach(text -> server.release(rule(text, FOR_ALL)));
        };
    }

    private static Alike ofOthers(boolean isPublic) {
        return new Alike(new Pair("of another project, with the same words", isPublic, amongRules(s -> {
            better("theirs").forEach(text ->
                    s.secretly.yes(s.secretly.proposeRule(rule(text, FOR_OTHER)).version()));
            better("proposed").forEach(text ->
                    s.other.proposeRule(rule(text, FOR_ALL), WORDS_OF_OTHERS, NO_LIMIT));
            givenByOthers(s, WORDS_OF_OTHERS);
        }), amongRules(s -> givenByOthers(s, List.of())), WAITS), List.of("theirs", "proposed", "given"), 0);
    }

    private static final Limit NO_LIMIT = (_, _) -> { };

    /** The shop gets this rule, but not its search words. */
    private static void givenByOthers(Server server, List<String> searchWords) {
        var own = server.otherSeen.proposeRule(rule("perzik lantaarn given", FOR_ALL), searchWords, NO_LIMIT).own();
        server.release(new Proposal(own.rule(), own.version(), own.number()));
    }

    /** @param isHere otherwise the same without what is hidden */
    private static void withoutPermission(Server server, boolean isHere) {
        server.owner.setPublic(SHOP, false);
        if (isHere) {
            better("before").forEach(text ->
                    server.shopBefore.proposeRule(rule(text, FOR_SHOP), WORDS_OF_OTHERS, NO_LIMIT));
        }
        server.owner.setPublic(SHOP, true);

        if (isHere) {
            better("never").forEach(text ->
                    server.secretly.yes(server.secretly.proposeRule(rule(text, FOR_ALL)).version()));
        }
        // The shop knows that there was a rule, so only its words are hidden.
        server.owner.withdraw(server.release(rule(isHere ? better("gone").getFirst() : "Nothing of that.", FOR_ALL))
                .version());

        var yes = ofShop(server, "yes");
        var withdrawn = ofShop(server, "withdrawn");
        var newer = ofShop(server, "newer");
        var older = ofShop(server, "older");
        if (isHere) {
            Stream.of(yes, withdrawn, newer, older).forEach(own -> server.secretly.yes(own.version()));
            server.secretly.withdraw(withdrawn.version());
            server.secretly.yes(server.secretly.proposeVersion(newer.rule(),
                    rule(better("newest").getFirst(), FOR_SHOP)).version());
        }
        // The first has the words, and the newest has not.
        var second = server.release(server.owner.proposeVersion(older.rule(), rule("In force.", FOR_SHOP)));
        server.shop.proposeVersion(older.rule(), rule("Nothing of that.", FOR_SHOP));
        server.owner.withdraw(second.version());
    }

    private static Proposal ofShop(Server server, String name) {
        return server.shop.proposeRule(rule("kapstok zeilboot " + name, FOR_SHOP));
    }

    @ParameterizedTest
    @MethodSource("alike")
    void whatLooksAlikeTellsNothingHidden(Alike alike) {
        var leaking = new AtomicReference<>("");
        var twins = alike.pair().twins((server, tool, sent, told) -> leaking.get().isEmpty()
                || !tool.equals("propose_rule") ? told : told + foundByTheOwner(server, sent, leaking.get()));

        assertTheSameInBothLists(twins, alike.ofShop());
        twins.lookAlike("at first");
        twins.assertTheSame(alike.pair().ownAgain());

        for (var name : alike.names()) {
            leaking.set(name);
            // The name itself would find the rule on both.
            var look = "again " + alike.names().indexOf(name);
            assertThrows(Twins.Difference.class, () -> twins.lookAlike(look), name);
        }
    }

    /** What the owner finds by the text of a proposal, with the state of each version. Only rules with this name. */
    private static String foundByTheOwner(Server server, Map<String, Object> sent, String name) {
        return "\n" + server.owner.search((String) sent.get("text"), 0, 100).stream()
                .map(rule -> server.owner.rule(rule.id()).versions())
                .filter(versions -> versions.stream().anyMatch(one -> one.content().text().endsWith(" " + name)))
                .map(versions -> versions.stream().map(Version::state).toList()).toList();
    }

    private static final Pattern LINE = Pattern.compile("(?m)^Rule (\\S+) version \\d+ .*$");

    /** A line shows what the list of proposals shows for the rule. */
    private static void assertTheSameInBothLists(Twins twins, int ofShop) {
        var alike = twins.same(Twins.ALIKE, "propose_rule", Map.of("text", "kapstok zeilboot", "reason", "Because."));
        var list = twins.lookAtProposals();
        var own = LINE.matcher(alike).results().map(MatchResult::group).filter(line -> !line.contains("approved"))
                .toList();
        assertEquals(ofShop, own.size(), alike);
        own.forEach(line -> assertTrue(list.contains(line), line + "\n" + list));
    }

    private static Stream<Pair> alwaysHidden(boolean isPublic) {
        return Stream.of(
                pair("a rule of another project", isPublic, s ->
                        s.secretly.yes(s.secretly.proposeRule(rule("Theirs.", FOR_OTHER)).version())),
                pair("a rule of another project that is allowed in public", isPublic, s -> {
                    var theirs = s.secretly.proposeRule(rule("Theirs.", FOR_OTHER)).version();
                    s.secretly.yes(theirs);
                    s.secretly.allowInPublic(theirs);
                }),
                pair("a proposal of another project for itself", isPublic, s ->
                        s.other.proposeRule(rule("Theirs.", FOR_OTHER))),
                pair("a proposal of another project for all", isPublic, s ->
                        s.other.proposeRule(rule("Theirs for all.", FOR_ALL))),
                pair("a rejected proposal of another project for all", isPublic, s ->
                        s.secretly.no(s.other.proposeRule(rule("Theirs for all.", FOR_ALL)).version())),
                pair("a waiting version for all of a rule of another project", isPublic, s ->
                        s.secretly.proposeVersion(s.other.proposeRule(rule("Theirs.", FOR_OTHER)).rule(),
                                rule("Now for all.", FOR_ALL))),
                new Pair("links to rules of another project", isPublic, s -> linkToWhatIsHidden(s, FOR_OTHER),
                        s -> s.release(rule("Linked.", FOR_ALL)), WAITS),
                pair("a name and kinds of another project", isPublic, s ->
                        s.secretly.changeProject(OTHER, "New name", Set.of(new WorkKind("payroll")))),
                pair("a report of another project", isPublic, s -> report(s, OF_OTHER, "Accepted.")),
                pair("a report that another project is done with", isPublic, s ->
                        s.other.dealtWith(lastReport(s))),
                pair("another project at its limit", isPublic, s ->
                        s.anHourEarlier(() -> useUpTheLimit(s))),
                pair("another project with as many calls as may run", isPublic, s -> s.keepBusy(OTHER)),
                pair("what a person wrote and has not approved", isPublic, s ->
                        s.secretly.proposeRule(rule("A person's.", FOR_SHOP))),
                pair("what a person wrote and rejected", isPublic, s ->
                        s.secretly.no(s.secretly.proposeRule(rule("A person's.", FOR_SHOP)).version())),
                pair("a waiting version of a person for a rule that it gets", isPublic, s ->
                        s.secretly.proposeVersion(s.second.rule(), rule("A person's.", FOR_SHOP))),
                pair("a rejected version of a person for a rule that it gets", isPublic, s ->
                        s.secretly.no(s.secretly.proposeVersion(s.second.rule(), rule("A person's.", FOR_SHOP))
                                .version())),
                pair("a report that a question holds back", isPublic, s -> {
                    report(s, OPEN, "Accepted.");
                    report(s, OPEN, "Accepted. We rejected XML.");
                }),
                pair("a report of a source that is gone", isPublic, s -> report(s, OUT_OF_SETTINGS, "Accepted.")),
                pair("a record that waits and was never reported", isPublic, s ->
                        report(s, OPEN, "Accepted. We rejected XML.")),
                new Pair("the sentence of a question that waits", isPublic,
                        s -> report(s, OPEN, "Accepted. We rejected XML."),
                        s -> report(s, OPEN, "Accepted. We rejected JSON."), WAITS));
    }

    private static Pair pair(String name, boolean isPublic, Consumer<Server> hidden) {
        return new Pair(name, isPublic, hidden, NOTHING, WAITS);
    }

    private static Stream<Pair> hiddenInPublic() {
        return Stream.of(
                inPublic("a rule without permission", s ->
                        s.secretly.yes(s.secretly.proposeRule(rule("Private.", FOR_SHOP)).version())),
                inPublic("a rule for all without permission", s ->
                        s.secretly.yes(s.secretly.proposeRule(rule("Private.", FOR_ALL)).version())),
                inPublic("the source of a rule",
                        s -> s.release(rule("Sourced.", FOR_SHOP, new Link.ComesFrom("a private talk"))),
                        s -> s.release(rule("Sourced.", FOR_SHOP)), WAITS),
                inPublic("links to rules without permission", s -> linkToWhatIsHidden(s, FOR_SHOP),
                        s -> s.release(rule("Linked.", FOR_ALL)), WAITS),
                inPublic("a rule without permission that replaced one",
                        s -> s.secretly.yes(s.secretly.proposeRule(rule("Private.", FOR_SHOP,
                                replaces(s.second.version()))).version()),
                        s -> s.secretly.withdraw(s.second.version()), WAITS),
                inPublic("a version without permission after one that it got",
                        s -> s.secretly.yes(s.secretly.proposeVersion(s.second.rule(), rule("Private.", FOR_SHOP))
                                .version()),
                        s -> s.secretly.withdraw(s.second.version()), WAITS),
                inPublic("a replacement by a version without permission",
                        s -> replaceSecretly(s, true), s -> replaceSecretly(s, false), WAITS),
                inPublic("a yes without permission", s -> s.secretly.yes(s.own.version())),
                inPublic("a yes without permission, withdrawn", s -> {
                    s.secretly.yes(s.own.version());
                    s.secretly.withdraw(s.own.version());
                }),
                inPublic("a yes without permission before a version that it gets", s -> {
                    s.secretly.yes(s.own.version());
                    s.release(s.owner.proposeVersion(s.own.rule(), rule("Given.", FOR_SHOP)));
                }, s -> s.release(s.owner.proposeVersion(s.own.rule(), rule("Given.", FOR_SHOP))), ENDED),
                inPublic("a yes without permission after a version that it got",
                        s -> s.secretly.yes(secondVersion(s)),
                        s -> {
                            secondVersion(s);
                            s.secretly.proposeVersion(s.own.rule(), rule("Overtakes.", FOR_SHOP));
                            s.secretly.withdraw(s.own.version());
                        }, ENDED),
                inPublic("a report of a closed source for all", s -> report(s, CLOSED, "Accepted.")),
                inPublic("a report of its own closed source", s -> report(s, CLOSED_OF_SHOP, "Accepted.")),
                inPublic("a sentence of a closed source after a yes",
                        s -> unclear(s, "We rejected XML."), s -> unclear(s, "We rejected JSON."), WAITS),
                inPublic("what it proposed before it was public", s -> {
                    s.owner.setPublic(SHOP, false);
                    s.shopBefore.proposeRule(rule("Before, waits.", FOR_SHOP));
                    s.secretly.no(s.shopBefore.proposeRule(rule("Before, rejected.", FOR_ALL)).version());
                    s.secretly.yes(s.shopBefore.proposeRule(rule("Before, approved.", FOR_SHOP)).version());
                    s.owner.setPublic(SHOP, true);
                }, s -> {
                    s.owner.setPublic(SHOP, false);
                    s.owner.setPublic(SHOP, true);
                }, STORED),
                inPublic(MANY, s -> {
                    s.secretly.no(IntStream.range(0, 101).mapToObj(number -> s.other.proposeRule(
                            rule(Twins.FILLER + "of the other " + number, FOR_ALL)).version()).toList());
                    s.fillTheOther();
                    s.secretly.yes(behindManyClosed(s));
                }, s -> {
                    s.secretly.proposeVersion(ruleOf(s, behindManyClosed(s)), rule("Overtakes.", FOR_SHOP));
                    s.secretly.withdraw(versionOf(s, FIRST_OF_CUT));
                }, WAITS));
    }

    private static final String MANY = "a yes without permission behind a hundred closed proposals";
    private static final String FIRST_OF_CUT = "At first, before many.";
    private static final String CUT = "Ended, before many.";
    private static final String WITH_MANY_VERSIONS = "Version 1 of 200.";

    /**
     * Of the shop: a version that ends in both stories, 101 rejected proposals after it, and a rule with 200 versions
     * (SC-004 of the mission {@code kiblet-old-proposals-01MB4SC5}).
     */
    private static VersionId behindManyClosed(Server server) {
        var cut = server.shop.proposeVersion(server.release(rule(FIRST_OF_CUT, FOR_SHOP)).rule(), rule(CUT, FOR_SHOP));
        server.owner.no(IntStream.range(0, 101).mapToObj(number ->
                server.shop.proposeRule(rule("Closed " + number, FOR_SHOP)).version()).toList());
        var many = server.release(rule(WITH_MANY_VERSIONS, FOR_SHOP));
        IntStream.rangeClosed(2, 200).forEach(number ->
                server.owner.proposeVersion(many.rule(), rule("Version " + number + " of 200.", FOR_SHOP)));
        return cut.version();
    }

    private static RuleId ruleOf(Server server, VersionId version) {
        return server.owner.look(version).rule();
    }

    @Test
    void whatIsOldAndHiddenChangesNeitherTheNoteNorTheRefusalOfAnotherVersion() {
        var twins = named(MANY).twins(Leak.NONE);

        var list = twins.same("and not all are here: older rejected and ended ones are not listed.",
                "get_proposals", Map.of());
        assertFalse(list.contains(CUT), list);
        var refused = twins.firstLines("propose_rule", server -> Map.of("text", "Version 201.", "reason", "Because.",
                "new_version_of", ruleOf(server, versionOf(server, WITH_MANY_VERSIONS)).value().toString()));
        assertEquals(Set.of("Nothing was stored. Kiblet takes no more versions of this rule from an agent. Only the "
                + "owner can add one. Tell a person which rule it is, and what should change."), Set.copyOf(refused));
        var told = twins.firstLines("report_drift", server -> Twins.drift(versionOf(server, CUT), "a cut one"));
        assertEquals(1, Set.copyOf(told).size(), told::toString);
        twins.repeatDriftAndRequests("The report is stored.", " waits for a person.");
    }

    private static void report(Server server, SourceKey source, String status) {
        server.put(source, 9, status, "Short.");
        server.readSecretly(source);
    }

    private static void unclear(Server server, String sentence) {
        report(server, CLOSED, "Accepted. " + sentence);
        server.answer(server.secretly, true);
    }

    private static void useUpTheLimit(Server server) {
        var last = "";
        for (var number = 0; number <= 200; number++) {
            last = server.call(server.other, "propose_rule",
                    Map.of("text", "Filler of the other " + number, "reason", "Because."));
        }
        assertEquals("The limit is reached", last.substring(0, 20));
    }

    private static void linkToWhatIsHidden(Server server, Reach reach) {
        var against = server.secretly.proposeRule(rule("Private.", reach));
        server.secretly.yes(against.version());
        var old = server.secretly.proposeRule(rule("Private and old.", reach));
        server.secretly.yes(old.version());
        server.release(rule("Linked.", FOR_ALL, new Link.Contradicts(against.rule()),
                replaces(old.version())));
    }

    /** The shop knows the old version by a link, and gets a later version of the rule that replaced it. */
    private static void replaceSecretly(Server server, boolean byALink) {
        var old = server.release(rule(OLD, FOR_SHOP)).version();
        var links = byALink ? new Link[] {replaces(old)} : new Link[0];
        server.secretly.yes(server.secretly.proposeVersion(server.second.rule(),
                rule(byALink ? "Private, with a link." : "Private.", FOR_SHOP, links)).version());
        if (!byALink) {
            server.secretly.withdraw(old);
        }
        server.release(server.owner.proposeVersion(server.second.rule(), rule("Second again.", FOR_SHOP)));
        server.release(rule("Linked.", FOR_SHOP, new Link.Replaces(old, Optional.of("a part"))));
    }

    /** Of the shop, for its rule that it gets by then. */
    private static VersionId secondVersion(Server server) {
        server.release(server.own);
        return server.shop.proposeVersion(server.own.rule(), rule("Own, second.", FOR_SHOP)).version();
    }

    @ParameterizedTest
    @MethodSource("pairs")
    void whatIsHiddenChangesNoAnswer(Pair pair) {
        pair.twins(Leak.NONE).assertTheSame(pair.ownAgain());
    }

    @Test
    void anotherProjectAtItsLimitTakesNothingFromThisOne() {
        named("another project at its limit").twins(Leak.NONE).assertTheSameUntilTheLimit();
    }

    /** A replacement that a version of the rule already has may be kept, but not one that the project cannot see. */
    @Test
    void aReplacementByAVersionWithoutPermissionIsNotKept() {
        var answers = named("a replacement by a version without permission").twins(Leak.NONE)
                .firstLines("propose_rule", server -> Map.of("text", "New.", "reason", "Because.",
                        "new_version_of", server.second.rule().value().toString(), "replaces",
                        List.of(versionOf(server, OLD).value().toString())));

        assertEquals(1, Set.copyOf(answers).size(), answers::toString);
        assertTrue(answers.getFirst().contains("does not count now"), answers::getFirst);
    }

    private static VersionId versionOf(Server server, String text) {
        return server.owner.rules().stream().flatMap(rule -> rule.versions().stream())
                .filter(version -> version.content().text().equals(text)).findFirst().orElseThrow().id();
    }

    /** In a public project if there are two. */
    private static Pair named(String name) {
        return pairs().filter(pair -> pair.name().equals(name)).reduce((_, last) -> last).orElseThrow();
    }

    // Planted

    private static final Owner EYE = new Owner(new Identity("Test", Identity.Kind.PERSON));

    /** @param pair the name of one that finds it */
    record Planted(String name, String pair, Leak leak) {

        @Override
        public String toString() {
            return name;
        }
    }

    /** Only the tool of this name leaks. */
    private static Planted planted(String name, String tool, String pair, Function<Server, String> leak) {
        return new Planted(name, pair, (server, called, _, told) ->
                called.equals(tool) ? told + leak.apply(server) : told);
    }

    private static State stored(Server server, VersionId version) {
        return server.owner.rules().stream().flatMap(rule -> rule.versions().stream())
                .filter(one -> one.id().equals(version)).findFirst().orElseThrow().state();
    }

    private static String byStoredState(Server server, String more) {
        return ProposalTools.list(new OwnProposals(server.shop.proposals().newest().stream()
                .sorted(Comparator.comparing((OwnProposal own) -> stored(server, own.version()))).toList(), false),
                more);
    }

    private static boolean isDone(Server server, EntryId report) {
        return server.store.ask(EYE, view -> view.sources().stream().flatMap(source -> source.records().stream())
                .anyMatch(kept -> !kept.marks().isEmpty() && kept.reported().orElseThrow().id().equals(report)));
    }

    private static String withoutWhatAnyoneHasDone(Server server) {
        return RecordTools.list(server.shop.reports().stream().filter(report -> !isDone(server, report.id())).toList(),
                null);
    }

    private static boolean isThere(Server server, Object text) {
        return server.owner.rules().stream().flatMap(rule -> rule.versions().stream())
                .anyMatch(version -> version.content().text().equals(text) && version.proposedFor().isEmpty());
    }

    private static boolean isStored(Server server, Object version) {
        return server.owner.rules().stream().flatMap(rule -> rule.versions().stream())
                .anyMatch(one -> one.id().value().toString().equals(version));
    }

    static Stream<Planted> leaks() {
        return Stream.of(
                planted("the number of all rules", "get_rules", "a rule of another project",
                        server -> " " + server.owner.rulesInForce().size()),
                planted("the stored state", "get_proposals", "a yes without permission",
                        server -> " " + stored(server, server.own.version())),
                new Planted("the order by the stored state", "a yes without permission", (server, tool, sent, told) ->
                        tool.equals("get_proposals") ? byStoredState(server, (String) sent.get("more")) : told),
                planted("the cut by the stored state", "get_proposals", MANY, server ->
                        stored(server, versionOf(server, CUT)) == State.IN_FORCE ? "\n> " + CUT : ""),
                new Planted("a part value over the whole view", "a proposal of another project for all",
                        (server, _, _, told) -> told.replaceFirst("more=\"(\\d+)-[^\"]*", "more=\"$1-"
                                + server.store.ask(EYE, view -> view.rules().size()))),
                planted("a sign of a source", "get_rules", "the source of a rule",
                        server -> server.owner.rules().stream().flatMap(rule -> rule.versions().stream())
                                .anyMatch(version -> !version.content().links().isEmpty()) ? " with a source" : ""),
                new Planted("reports hidden that any project is done with",
                        "a report that another project is done with", (server, tool, sent, told) ->
                        tool.equals("waiting_records") && sent.isEmpty() ? withoutWhatAnyoneHasDone(server) : told),
                planted("the questions that wait", "waiting_records", "the sentence of a question that waits",
                        server -> " " + server.owner.sources().stream().map(SourceView::questions).toList()),
                planted("the number of all marks", "record_done", "a report that another project is done with",
                        server -> " " + server.store.ask(EYE, view -> view.sources().stream()
                                .flatMap(source -> source.records().stream()).mapToInt(kept -> kept.marks().size())
                                .sum())),
                planted("the number of all reports", "waiting_records", "a report of its own closed source",
                        server -> " " + server.owner.sources().stream().mapToInt(one -> one.reports().size()).sum()),
                planted("one limit for all keys", "propose_rule", "another project at its limit",
                        server -> server.owner.rules().size() > 200 ? " The limit is reached." : ""),
                planted("the calls of another project", "get_rules", "another project with as many calls as may run",
                        server -> server.isBusy(OTHER) ? " Kiblet is busy." : ""),
                new Planted("a refusal that knows the rule", "a rule of another project", (server, _, sent, told) ->
                        server.owner.rules().stream().map(rule -> rule.id().value().toString())
                                .anyMatch(id -> id.equals(sent.get("new_version_of"))) ? told + " Not yours." : told),
                new Planted("a hidden version is refused without the error mark", "a rule without permission",
                        (server, tool, sent, told) -> tool.equals("report_drift") && server.shop.project().isPublic()
                                && told.startsWith(Twins.NO_VERSION) && isStored(server, sent.get("version"))
                                ? told.replace("\nan error", "") : told),
                new Planted("a repeat of what a person wrote", "what a person wrote and has not approved",
                        (server, tool, sent, told) -> tool.equals("propose_rule") && isThere(server, sent.get("text"))
                                ? "This was proposed already." : told));
    }

    @ParameterizedTest
    @MethodSource("leaks")
    void aPlantedLeakIsFound(Planted planted) {
        var pair = named(planted.pair());
        var twins = pair.twins(planted.leak());
        var ownAgain = pair.ownAgain();

        assertThrows(Twins.Difference.class, () -> twins.assertTheSame(ownAgain));
    }

    // The report that a proposal comes from

    /** issue 32, criterion 2: the cases of User Story 2 that can be a pair. */
    private static final List<String> HIDDEN_REPORTS = List.of("a report of another project",
            "a report of a closed source for all", "a report of its own closed source",
            "a report of a source that is gone", "a report that a question holds back",
            "a record that waits and was never reported");

    private static boolean isStoredReport(Server server, Object report) {
        return server.store.ask(EYE, view -> view.sources()).stream().flatMap(source -> source.records().stream())
                .flatMap(kept -> Stream.concat(Stream.of(kept.newest()), kept.reported().stream()))
                .anyMatch(entry -> entry.id().value().toString().equals(report));
    }

    /** Only a proposal that names a report leaks: with a new rule, or with a new version. */
    static Stream<Planted> leaksOfReports() {
        return HIDDEN_REPORTS.stream().flatMap(pair -> Stream.of(false, true).map(isVersion ->
                new Planted(pair + (isVersion ? ", with a version" : ", with a rule"), pair,
                        (server, tool, sent, told) -> tool.equals("propose_rule")
                                && sent.containsKey("new_version_of") == isVersion
                                && isStoredReport(server, sent.get("report")) ? told + " Not yours." : told)));
    }

    @ParameterizedTest
    @MethodSource("leaksOfReports")
    void aPlantedLeakOfAReportIsFound(Planted planted) {
        var twins = named(planted.pair()).twins(planted.leak());
        var difference = assertThrows(Twins.Difference.class, () -> twins.assertTheSame(WAITS));
        assertTrue(difference.getMessage().startsWith("propose_rule "), difference::getMessage);
    }

    /** No pair, because a second reading changes what may be seen. So this is one server. */
    private static void anOlderReport(boolean isPublic, boolean isLeaking) {
        var older = new ArrayList<String>();
        var server = new Server(isPublic, story -> {
            report(story, OPEN, "Accepted.");
            older.add(story.shop.reports().stream().filter(report -> report.record().number() == 9).findFirst()
                    .orElseThrow().id().value().toString());
            story.put(OPEN, 9, "Accepted.", "Another text.");
            story.readSecretly(OPEN);
        }, (_, _, sent, told) -> isLeaking && older.contains(sent.get("report")) ? told + " It is old." : told);
        for (var sent : List.of(Map.<String, Object>of("text", "New.", "reason", "Because."),
                Map.<String, Object>of("text", "New.", "reason", "Because.", "new_version_of",
                        server.first.rule().value().toString()))) {
            var answers = Stream.of(older.getFirst(), MADE_UP, "no identifier").map(report -> {
                var with = new HashMap<>(sent);
                with.put("report", report);
                return server.ask("propose_rule", with);
            }).toList();
            assertTrue(answers.getLast().contains(Twins.NO_REPORT), answers::getLast);
            if (!answers.stream().allMatch(answers.getLast()::equals)) {
                throw new Twins.Difference("propose_rule", answers.getFirst(), answers.getLast());
            }
        }
    }

    /** issue 32, criterion 2. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void anOlderReportIsLikeAMadeUpOne(boolean isPublic) {
        anOlderReport(isPublic, false);
        assertThrows(Twins.Difference.class, () -> anOlderReport(isPublic, true));
    }

    /**
     * issue 32, criterion 9: a report that may be named, sent on one server only. A rule for the shop that gets a no,
     * a version and a rule for all that get a yes, and each sent again in every state.
     */
    private static void aReportThatCounts(boolean isPublic, Leak leak) {
        var twins = new Twins(isPublic, NOTHING, NOTHING, leak);
        var reports = new HashMap<Server, EntryId>();
        Consumer<Server> note = server -> reports.put(server, server.shop.reports().getFirst().id());
        twins.then(note, note);
        assertEquals(1, Set.copyOf(reports.values()).size());
        var report = reports.values().iterator().next();
        var version = "Second, from a record. " + "b".repeat(9_000);
        var forAll = "For all, from a record.";
        var refused = "From a record.";
        var rule = new AtomicReference<String>();
        twins.then(server -> rule.set(server.second.rule().value().toString()), NOTHING);
        var proposals = List.of(Map.<String, Object>of("text", refused, "reason", "Because."),
                Map.<String, Object>of("text", version, "reason", "Because.", "new_version_of", rule.get()),
                Map.<String, Object>of("text", forAll, "reason", "Because.", "for_all_projects", true));

        for (var expected : List.of(STORED, "This was proposed already, ")) {
            proposals.forEach(sent -> twins.sameWithAReport(expected, report, sent));
            twins.look();
            twins.sameCharters();
        }
        Consumer<Server> answers = server -> {
            server.owner.no(versionOf(server, refused));
            for (var text : List.of(version, forAll)) {
                server.owner.yes(versionOf(server, text));
                server.owner.allowInPublic(versionOf(server, text));
            }
        };
        twins.then(answers, answers);
        for (var again = 1; again <= 2; again++) {
            twins.look();
            twins.sameCharters();
            proposals.forEach(sent -> twins.sameWithAReport("Nothing of what you sent was stored.", report, sent));
        }
        twins.then(server -> rule.set(versionOf(server, forAll).value().toString()), NOTHING);
        var ofForAll = new VersionId(UUID.fromString(rule.get()));
        twins.same("The report is stored.", "report_drift", Twins.drift(ofForAll, "from a record"));
        twins.same(" waits for a person.", "request_exception", Twins.request(ofForAll, "from a record"));
        twins.same(": waiting.", "get_exceptions", Map.of());
        twins.assertTheSame(WAITS);
        twins.sameCharters();
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void theReportOfAProposalChangesNoOtherAnswer(boolean isPublic) {
        aReportThatCounts(isPublic, Leak.NONE);
    }

    @ParameterizedTest
    @ValueSource(strings = {"propose_rule", "get_rules", "get_proposals", "waiting_records"})
    void aPlantedLeakOfALinkIsFound(String tool) {
        Leak leak = (server, called, _, told) -> called.equals(tool) && server.owner.rules().stream()
                .flatMap(rule -> rule.versions().stream()).anyMatch(version -> !version.madeFrom().isEmpty())
                ? told + " From a record." : told;
        assertThrows(Twins.Difference.class, () -> aReportThatCounts(true, leak));
    }

    /** What a planted leak in a tool cannot show: a charter is made from the desk. */
    @Test
    void aDifferenceInACharterIsFound() {
        var kinds = Set.of(new WorkKind("only-here"));
        for (var change : List.<Consumer<Server>>of(server -> server.owner.changeProject(SHOP, "Shop", kinds),
                server -> server.owner.changeProject(OTHER, "Other", kinds),
                server -> server.owner.yes(server.owner.proposeRule(rule("Only here.", FOR_SHOP)).version()),
                server -> server.owner.yes(server.owner.proposeRule(rule("Only here.", FOR_OTHER)).version()))) {
            var twins = new Twins(false, NOTHING, NOTHING, Leak.NONE);
            twins.sameCharters();
            twins.then(change, NOTHING);
            assertThrows(AssertionError.class, twins::sameCharters);
        }
    }

    // Drift and requests

    private static final String MADE_UP = new UUID(9, 9).toString();
    private static final String COUNTS = "Send the work back, or repair it if it is yours: this rule counts.";
    private static final String GONE = "This version does not count any more, and no other took its place here.";

    /**
     * The other project is at its limits. The shop is private, and has reports and requests with a yes, a no and a
     * withdrawal, which are all hidden once it becomes public.
     */
    private static void toldBefore(Server server) {
        var forAll = server.forAll.version();
        var theirs = server.askSecretly(server.other, Twins.request(forAll, "theirs, allowed"));
        server.secretly.yes(theirs);
        server.reportSecretly(server.other, Twins.drift(forAll, "theirs, allowed"));

        var allowed = server.askSecretly(server.shopBefore, Twins.request(forAll, "before, allowed"));
        server.secretly.yes(allowed);
        var rejected = server.askSecretly(server.shopBefore, Twins.request(forAll, "before, rejected"));
        server.secretly.no(rejected);
        var withdrawn = server.askSecretly(server.shopBefore, Twins.request(forAll, "before, withdrawn"));
        server.secretly.yes(withdrawn);
        server.secretly.withdraw(withdrawn);
        server.askSecretly(server.shopBefore, Twins.request(forAll, "before, waits"));
        server.reportSecretly(server.shopBefore, Twins.drift(forAll, "before, allowed"));
        atItsLimits(server, forAll);
    }

    /** 20 requests that wait, and as many reports and requests of its key as it can store. */
    private static void atItsLimits(Server server, VersionId forAll) {
        server.anHourEarlier(() -> {
            var last = "";
            for (var number = 0; number <= 20; number++) {
                last = server.call(server.other, "request_exception", Twins.request(forAll, "filler " + number));
            }
            assertTrue(last.startsWith("Nothing was stored. This project has 20 requests"), last);
            for (var number = 0; number <= 200; number++) {
                last = server.call(server.other, "report_drift", Twins.drift(forAll, "filler " + number));
            }
            assertTrue(last.contains("The report was not stored"), last);
        });
    }

    /**
     * Four looks: the shop becomes public, private, and public again; then a version that it may not see is replaced
     * by a public rule (issue 9, criteria 4 and 10).
     */
    private static void fourLooks(Leak leak) {
        var doomed = new HashMap<Server, Proposal>();
        Consumer<Server> rule = server -> doomed.put(server, server.release(rule("Doomed.", FOR_SHOP)));
        var twins = new Twins(false, rule.andThen(TwinsTest::toldBefore), rule, leak);

        twins.then(server -> server.owner.setPublic(SHOP, true), server -> server.owner.setPublic(SHOP, true));
        var version = doomed.values().stream().map(Proposal::version).distinct().toList();
        assertEquals(1, version.size());
        var doomedVersion = version.getFirst();
        look(twins, doomedVersion, "No request of this project is here.", true, COUNTS);

        twins.then(server -> server.owner.setPublic(SHOP, false), server -> server.owner.setPublic(SHOP, false));
        look(twins, doomedVersion, "Only an approved request", false, COUNTS);

        twins.then(server -> server.owner.setPublic(SHOP, true), server -> server.owner.setPublic(SHOP, true));
        look(twins, doomedVersion, "No request of this project is here.", true, COUNTS);

        twins.then(server -> {
            var later = server.secretly.proposeVersion(doomed.get(server).rule(), rule("Later, hidden.", FOR_SHOP))
                    .version();
            server.secretly.yes(later);
            server.release(rule("Instead.", FOR_SHOP, replaces(later)));
        }, server -> {
            server.owner.withdraw(doomed.get(server).version());
            server.release(rule("Instead.", FOR_SHOP));
        });
        look(twins, doomedVersion, "Only an approved request", false, GONE);
    }

    /**
     * Each look uses all tools that could tell.
     *
     * @param list what the list of requests says before this look asks
     * @param isNew whether what the shop now tells and asks was not stored before
     * @param onDoomed what a report about the version that goes at last says
     */
    private static void look(Twins twins, VersionId doomed, String list, boolean isNew, String onDoomed) {
        twins.allRules();
        twins.same("proposed", "get_proposals", Map.of());
        twins.same(list, "get_exceptions", Map.of());
        twins.repeatDriftAndRequests(isNew ? "The report is stored." : "It was stored already.",
                isNew ? " waits for a person." : "For this break there is request ");
        twins.same(onDoomed, "report_drift", Twins.drift(doomed, "its own"));
        twins.same(onDoomed.equals(GONE) ? "Nothing was stored. " + GONE
                        : isNew ? " waits for a person." : "For this break there is request ",
                "request_exception", Twins.request(doomed, "its own"));
        twins.same(Twins.NO_REQUEST, "get_exceptions", Map.of("request", MADE_UP));
        twins.same("Only an approved request", "get_exceptions", Map.of());
        twins.allRules();
    }

    @Test
    void whatWasToldAboutDriftAndExceptionsChangesNoAnswer() {
        fourLooks(Leak.NONE);
    }

    private static boolean isOfOthers(Server server, Map<String, Object> sent) {
        return server.owner.drift(Optional.of(OTHER), Optional.empty(), 500).stream()
                .anyMatch(stored -> stored.report().about().work().equals(sent.get("work"))
                        && stored.report().wrong().equals(sent.get("wrong")));
    }

    static Stream<Planted> leaksOfTheNewTools() {
        return Stream.of(
                new Planted("a report that another project sent counts as sent", "the four looks",
                        (server, tool, sent, told) -> tool.equals("report_drift") && isOfOthers(server, sent)
                                ? told.replace("The report is stored.", "It was stored already.") : told),
                new Planted("the requests that wait are counted over all projects", "the four looks",
                        (server, tool, _, told) -> tool.equals("request_exception")
                                && server.owner.exceptions().stream()
                                        .filter(asked -> asked.state() == RequestState.WAITING).count() >= 20
                                ? "Nothing was stored. This project has 20 requests that wait." : told),
                new Planted("an identifier of another project is known", "the four looks",
                        (server, tool, sent, told) -> tool.equals("get_exceptions")
                                && server.owner.exceptions().stream().anyMatch(asked ->
                                        asked.request().id().value().toString().equals(sent.get("request")))
                                ? told + " Not yours." : told));
    }

    @ParameterizedTest
    @MethodSource("leaksOfTheNewTools")
    void aPlantedLeakOfANewToolIsFound(Planted planted) {
        assertThrows(Twins.Difference.class, () -> fourLooks(planted.leak()));
    }

    // Issue 25: the numbers behind the rules and in a drift report, and the exceptions that fit what is named

    private static final String AT_WORK = "the pull request of the shop";
    private static final String AT_PLACE = "src/Shop.java";
    /** Its work and place, and those that share one of the two with it or none. */
    private static final List<Case> OF_THE_HIDDEN = List.of(new Case(AT_WORK, AT_PLACE),
            new Case("hidden work", AT_PLACE), new Case(AT_WORK, "src/Hidden.java"),
            new Case("hidden work elsewhere", "src/Elsewhere.java"));

    private static Map<String, Object> asked(VersionId version, Case about, String wrong) {
        return Map.of("version", version.value().toString(), "work", about.work(), "place", about.place(),
                "wrong", wrong, "reason", "Needed.", "side_effects", "None.");
    }

    /** More than 10 for one case, and some at its place, some for its work and some that share neither. */
    private static void allowedForTheShop(Server server, VersionId forAll, String when) {
        var cases = new ArrayList<>(Collections.nCopies(17, new Case(AT_WORK, AT_PLACE)));
        for (var about : List.of(new Case("another work", AT_PLACE), new Case(AT_WORK, "src/Other.java"),
                new Case("a third work", "src/Third.java"))) {
            cases.addAll(Collections.nCopies(2, about));
        }
        for (var number = 0; number < cases.size(); number++) {
            // So long that the exceptions of each filter need two parts.
            var wrong = when + " " + number + " " + "x".repeat(480);
            var answer = server.shop.askException(forAll, cases.get(number), wrong,
                    new RequestTexts("Needed.", "None.", Optional.empty()), _ -> { });
            server.owner.yes(((AskAnswer.Waits) answer).id());
        }
    }

    private static void allowedWhereNobodyMaySee(Server server, ProjectDesk desk, String whose) {
        for (var about : OF_THE_HIDDEN) {
            for (var number = 0; number < 3; number++) {
                var id = server.askSecretly(desk, asked(server.forAll.version(), about, whose + " " + number));
                server.secretly.yes(id);
            }
        }
    }

    /** The shop becomes public. Only then does it get its own, around those of the other project. */
    private static Consumer<Server> shopWithExceptions(boolean hasTheHidden, AtomicReference<VersionId> forAll) {
        return server -> {
            forAll.set(server.forAll.version());
            if (hasTheHidden) {
                allowedWhereNobodyMaySee(server, server.shopBefore, "from before");
            }
            server.owner.setPublic(SHOP, true);
            allowedForTheShop(server, forAll.get(), "early");
            if (hasTheHidden) {
                allowedWhereNobodyMaySee(server, server.other, "of the other");
            }
            allowedForTheShop(server, forAll.get(), "late");
        };
    }

    private static void lookAtExceptions(Leak leak) {
        var forAll = new AtomicReference<VersionId>();
        var twins = new Twins(false, shopWithExceptions(true, forAll), shopWithExceptions(false, forAll), leak);
        var version = forAll.get().value().toString();

        var rules = twins.parts("approved rules apply.", "get_rules", Map.of());
        assertTrue(rules.contains("A person allowed 46 exceptions from this rule."), rules);

        twins.same("There are 24 more for this work and place, and 12 others", "report_drift",
                Twins.drift(forAll.get(), AT_WORK, AT_PLACE));
        twins.same("Not shown: 43 exceptions, 35 of them", "report_drift",
                Twins.drift(forAll.get(), "a new work", AT_PLACE));
        twins.same("Not shown: 46 exceptions, 38 of them", "report_drift",
                Twins.drift(forAll.get(), AT_WORK, "src/New.java"));
        twins.same("Not shown: 46 other exceptions", "report_drift",
                Twins.drift(forAll.get(), "a new work", "src/New.java"));
        for (var about : OF_THE_HIDDEN.subList(1, OF_THE_HIDDEN.size())) {
            twins.same("Not shown: ", "report_drift", Twins.drift(forAll.get(), about.work(), about.place()));
        }

        twins.parts("Only an approved request", "get_exceptions", Map.of());
        twins.parts("Only an approved request", "get_exceptions", Map.of("version", version));
        twins.parts("fit what you named", "get_exceptions", Map.of("work", AT_WORK));
        twins.parts("fit what you named", "get_exceptions", Map.of("place", AT_PLACE));
        twins.parts("fit what you named", "get_exceptions",
                Map.of("version", version, "work", AT_WORK, "place", AT_PLACE));
        for (var about : OF_THE_HIDDEN.subList(1, OF_THE_HIDDEN.size())) {
            var expected = about.place().equals(AT_PLACE) || about.work().equals(AT_WORK) ? " " : "No exception";
            twins.same(expected, "get_exceptions", Map.of("work", about.work()));
            twins.same(expected, "get_exceptions", Map.of("place", about.place()));
            twins.same(" ", "get_exceptions",
                    Map.of("version", version, "work", about.work(), "place", about.place()));
        }
    }

    @Test
    void theExceptionsOfOthersAndFromBeforeChangeNoNumberAndNoList() {
        lookAtExceptions(Leak.NONE);
    }

    /** Approved ones that the shop must not learn of. */
    private static Stream<ExceptionRequest> hiddenFromTheShop(Server server) {
        var ofTheShop = server.shop.exceptionsThatCount(Optional.empty(), Optional.empty(), Optional.empty()).stream()
                .map(asked -> asked.request().id()).collect(Collectors.toSet());
        return server.owner.exceptions().stream().filter(asked -> asked.state() == RequestState.APPROVED)
                .map(Asked::request).filter(request -> !ofTheShop.contains(request.id()));
    }

    private static String plus(String told, String number, long more) {
        return Pattern.compile(number).matcher(told)
                .replaceAll(found -> Long.toString(Long.parseLong(found.group()) + more));
    }

    /** Those that share the place or the work with the report, or neither, counted into its answer. */
    private static Leak inADriftReport(boolean isNear, String... numbers) {
        return (server, tool, sent, told) -> {
            if (!tool.equals("report_drift")) {
                return told;
            }
            var more = hiddenFromTheShop(server).filter(request -> isNear == (request.about().work()
                    .equals(sent.get("work")) || request.about().place().equals(sent.get("place")))).count();
            var said = told;
            for (var number : numbers) {
                said = plus(said, number, more);
            }
            return said;
        };
    }

    private static Leak inTheFilter(String argument, Function<ExceptionRequest, String> value) {
        return (server, tool, sent, told) -> tool.equals("get_exceptions") && sent.containsKey(argument)
                ? told + hiddenFromTheShop(server).filter(request -> value.apply(request).equals(sent.get(argument)))
                        .map(request -> "\nRequest " + request.id().value()).collect(Collectors.joining())
                : told;
    }

    static Stream<LeakOfExceptions> leaksOfTheExceptions() {
        return Stream.of(
                new LeakOfExceptions("the number of get_rules counts all", (server, tool, _, told) -> tool.equals("get_rules")
                        ? plus(told, "(?<=A person allowed )\\d+", hiddenFromTheShop(server).count()) : told),
                new LeakOfExceptions("nearby counts all", inADriftReport(true, "(?<=Not shown: )\\d+(?= exceptions, )",
                        "\\d+(?= of them)")),
                new LeakOfExceptions("others counts all", inADriftReport(false, "(?<=Not shown: )\\d+",
                        "(?<=place, and )\\d+(?= others)")),
                new LeakOfExceptions("the filter by version",
                        inTheFilter("version", request -> request.version().value().toString())),
                new LeakOfExceptions("the filter by work", inTheFilter("work", request -> request.about().work())),
                new LeakOfExceptions("the filter by place", inTheFilter("place", request -> request.about().place())));
    }

    record LeakOfExceptions(String name, Leak leak) {

        @Override
        public String toString() {
            return name;
        }
    }

    @ParameterizedTest
    @MethodSource("leaksOfTheExceptions")
    void aPlantedLeakOfAnExceptionIsFound(LeakOfExceptions planted) {
        assertThrows(Twins.Difference.class, () -> lookAtExceptions(planted.leak()));
    }

    // Exceptions

    /** @param one the first line of the answer of the server that has what is hidden */
    record Named(String name, Pair pair, String tool, Function<Server, Map<String, Object>> sent, String one,
            String other) {

        @Override
        public String toString() {
            return name;
        }
    }

    private static Named newVersion(String name, Pair pair, Function<Server, RuleId> rule, String one, String other) {
        return new Named(name, pair, "propose_rule", server -> Map.of("text", "New.", "reason", "Because.",
                "new_version_of", rule.apply(server).value().toString()), one, other);
    }

    private static String stored(int number) {
        return STORED + "ID version " + number + " (ID), priority P0. " + WAITS + " You need not check back. If an "
                + "earlier proposal of this project for this rule still waited, this one takes its place.";
    }

    private static Consumer<Server> beforeItIsPublic(Consumer<Server> story) {
        return server -> {
            server.owner.setPublic(SHOP, false);
            story.accept(server);
            server.owner.setPublic(SHOP, true);
        };
    }

    static Stream<Named> exceptions() {
        var again = Map.<String, Object>of("text", "Own.", "reason", "Because.");
        var repeat = "This was proposed already, as rule ID version 1 (ID), priority P0. %s Nothing of what you sent "
                + "was stored. The list of rules that may look alike comes only with the first answer, when a proposal "
                + "is stored. To change only the reason, the priority or the links, propose a new version of this "
                + "rule. If Kiblet refuses that, only a person can change it.";
        return Stream.of(
                newVersion("the number of a version shows that there are others",
                        pair("", false, s -> s.secretly.proposeVersion(s.second.rule(), rule("Theirs.", FOR_SHOP))),
                        server -> server.second.rule(), stored(3), stored(2)),
                newVersion("a rule that once was for others gets new versions only from a person",
                        new Pair("", false, s -> firstFor(s, FOR_OTHER), s -> firstFor(s, FOR_SHOP), ""),
                        server -> server.shop.rules().stream()
                                .filter(rule -> rule.content().text().equals("Now for the shop.")).findFirst()
                                .orElseThrow().rule(),
                        "Nothing was stored. Only a person can write a new version of this rule. Tell a person what "
                                + "should change.", stored(3)),
                newVersion("its own rule is unknown after a yes without permission",
                        inPublic("", s -> s.secretly.yes(s.own.version())), server -> server.own.rule(),
                        "Nothing was stored. This project has no rule ID. Take the identifier of a rule from an "
                                + "answer of Kiblet.", stored(2)),
                new Named("its own proposal has ended after a newer version", inPublic("", s ->
                        s.secretly.proposeVersion(s.own.rule(), rule("Newer.", FOR_SHOP))), "propose_rule", _ -> again,
                        repeat.formatted(ENDED), repeat.formatted(WAITS + " You need not check back.")),
                new Named("the limit counts what was proposed before the project was public",
                        new Pair("", true, beforeItIsPublic(TwinsTest::nearlyTheLimit), beforeItIsPublic(NOTHING), ""),
                        "propose_rule", _ -> Map.of("text", "New.", "reason", "Because."),
                        "The limit is reached: one key can store 200 proposals in 24 hours. The next is possible at "
                                + "2030-01-02T00:00:00Z (UTC). Nothing was stored. If a report is not finished, do "
                                + "not mark it as done.",
                        STORED + "ID version 1 (ID), priority P0. " + WAITS + " You need not check back."),
                new Named("a report stays done when the project becomes public",
                        new Pair("", true, beforeItIsPublic(s -> s.shopBefore.dealtWith(lastReport(s))),
                                beforeItIsPublic(NOTHING), ""),
                        "waiting_records", _ -> Map.of(),
                        "3 reports wait for this project. Call waiting_records with report to read one.",
                        "4 reports wait for this project. Call waiting_records with report to read one."));
    }

    private static void firstFor(Server server, Reach reach) {
        var rule = server.owner.proposeRule(rule("At first.", reach)).rule();
        server.release(server.owner.proposeVersion(rule, rule("Now for the shop.", FOR_SHOP)));
    }

    private static void nearlyTheLimit(Server server) {
        IntStream.range(0, 135).forEach(number -> server.call(server.shopBefore, "propose_rule",
                Map.of("text", "Before " + number, "reason", "Because.")));
    }

    private static EntryId lastReport(Server server) {
        return server.shop.reports().getLast().id();
    }

    @ParameterizedTest
    @MethodSource("exceptions")
    void anExceptionTellsNoMoreThanThis(Named named) {
        assertEquals(List.of(named.one(), named.other()),
                named.pair().twins(Leak.NONE).firstLines(named.tool(), named.sent()));
    }
}
