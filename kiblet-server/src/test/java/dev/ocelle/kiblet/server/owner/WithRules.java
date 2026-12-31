// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.owner;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.AskAnswer;
import dev.ocelle.kiblet.core.Case;
import dev.ocelle.kiblet.core.Content;
import dev.ocelle.kiblet.core.ExceptionId;
import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.Link;
import dev.ocelle.kiblet.core.OwnerDesk;
import dev.ocelle.kiblet.core.Priority;
import dev.ocelle.kiblet.core.ProjectDesk;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.Proposal;
import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.RequestTexts;
import dev.ocelle.kiblet.core.RuleId;
import dev.ocelle.kiblet.core.Version;
import dev.ocelle.kiblet.core.VersionId;
import dev.ocelle.kiblet.core.WorkKind;
import dev.ocelle.kiblet.server.access.Secret;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/** For tests that read rules: projects of their own, and rules that the core takes directly. */
abstract class WithRules extends AgainstTheFile {

    protected static final String OWNER = "Test Owner";

    protected OwnerDesk desk() {
        return kiblet.forOwner(new Identity(OWNER, Identity.Kind.PERSON));
    }

    protected ProjectDesk agent(ProjectId project, String name) {
        return kiblet.forProject(project, new Identity(name, Identity.Kind.AGENT));
    }

    protected ProjectId project() {
        var id = new ProjectId("p-" + UUID.randomUUID());
        desk().makeProject(id, "Example shop", Set.of(new WorkKind("code"), new WorkKind("docs")));
        return id;
    }

    protected ProjectId publicProject() {
        var id = project();
        desk().setPublic(id, true);
        return id;
    }

    /** @param project null for all projects */
    protected static Content content(ProjectId project, String text, Link... links) {
        return new Content(text, "Mistakes show early.", Priority.P2,
                project == null ? new Reach.AllProjects() : new Reach.OneProject(project), Set.of(), Set.of(),
                List.of(links));
    }

    protected static Content with(Content content, Priority priority, Set<String> paths) {
        return new Content(content.text(), content.reason(), priority, content.reach(), content.kinds(), paths,
                content.links());
    }

    protected Proposal approved(Content content) {
        var proposal = desk().proposeRule(content);
        desk().yes(proposal.version());
        return proposal;
    }

    /** A request for an exception that waits, from an agent of this project. */
    protected ExceptionId asked(ProjectId project, VersionId version, String work, String place, String wrong,
            RequestTexts texts) {
        var answer = agent(project, "Example agent")
                .askException(version, new Case(work, place), wrong, texts, _ -> {});
        return assertInstanceOf(AskAnswer.Waits.class, answer).id();
    }

    protected static RequestTexts texts(String reason) {
        return new RequestTexts(reason, "Nothing else changes.", Optional.empty());
    }

    /** A sign-in with a proof that is fresh now. */
    protected Secret proven() {
        return signIn(NOW.plus(TWELVE_HOURS), Optional.of(NOW));
    }

    protected Received asOwner(String request, String content) throws IOException {
        return ask(request, content, JSON, bearer(proven()));
    }

    protected static JsonNode succeeded(Received answer) {
        assertEquals(200, answer.status(), answer.content());
        return contentOf(answer);
    }

    /** What an app sends to write a rule that is new. Tests change its fields. */
    protected static ObjectNode written(ProjectId project, String text) {
        var content = JsonMapper.shared().createObjectNode().put("text", text).put("reason", "Mistakes show early.")
                .put("priority", "P2").put("project", project.value());
        for (var name : List.of("rule", "inForce", "source")) {
            content.putNull(name);
        }
        for (var name : List.of("kinds", "paths", "links")) {
            content.putArray(name);
        }
        return content;
    }

    protected static ObjectNode link(String kind, RuleId rule, VersionId version, String part) {
        return JsonMapper.shared().createObjectNode().put("kind", kind)
                .put("rule", rule == null ? null : rule.value().toString())
                .put("version", version == null ? null : version.value().toString()).put("part", part);
    }

    /** @param what for example {@code /approval} */
    protected static String put(VersionId version, String what) {
        return "PUT /owner/versions/" + version.value() + what;
    }

    protected Version stored(VersionId version) {
        return desk().look(version).version();
    }

    protected JsonNode get(String address) throws IOException {
        var answer = ask("GET " + address, "", bearer(signIn()));
        assertEquals(200, answer.status(), answer.content());
        return contentOf(answer);
    }

    protected static String encoded(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    protected static List<JsonNode> items(JsonNode page) {
        return page.get("items").valueStream().toList();
    }

    protected static List<String> each(JsonNode page, String field) {
        return items(page).stream().map(item -> item.get(field).asString()).toList();
    }

    /** Every entry of all pages of a list whose address has a query already. */
    protected List<JsonNode> allPages(String address) throws IOException {
        var all = new ArrayList<JsonNode>();
        var page = get(address);
        all.addAll(items(page));
        // A mark that repeats an entry would go on for ever.
        for (var pages = 1; !page.get("next").isNull(); pages++) {
            assertTrue(pages < 100, "the list does not end");
            page = get(address + "&after=" + page.get("next").asString());
            all.addAll(items(page));
        }
        return all;
    }
}
