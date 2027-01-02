// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.owner;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.server.access.Doors;
import java.lang.reflect.Parameter;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.mvc.method.RequestMappingInfoHandlerMapping;
import tools.jackson.databind.JsonNode;

@ServerWithProjects
class OpenApiMatchesServerTest extends AgainstTheFile {

    @Autowired
    private WebApplicationContext context;

    /** Every address of the owner's door that the server has, without those of the tests. */
    private Set<String> ofTheServer() {
        var all = new TreeSet<String>();
        context.getBeansOfType(RequestMappingInfoHandlerMapping.class).values()
                .forEach(mapping -> mapping.getHandlerMethods().forEach((info, method) -> {
                    if (method.getBeanType().getPackageName().equals("dev.ocelle.kiblet.server.owner")) {
                        info.getPatternValues().stream().filter(path -> path.startsWith("/owner/"))
                                .forEach(path -> info.getMethodsCondition().getMethods()
                                        .forEach(verb -> all.add(verb + " " + path)));
                    }
                }));
        return all;
    }

    @Test
    void theFileAndTheServerHaveTheSameAddresses() {
        assertEquals(operations().keySet(), ofTheServer());
    }

    /** Spring leaves out a parameter that it does not know, so an app that follows the file would not notice. */
    @Test
    void theQueryOfEachAddressOfTheOverviewIsThatOfTheServer() {
        var ofTheServer = new TreeMap<String, Set<String>>();
        for (var method : MapAddresses.class.getDeclaredMethods()) {
            if (method.isAnnotationPresent(GetMapping.class)) {
                ofTheServer.put("GET " + method.getAnnotation(GetMapping.class).path()[0],
                        Stream.of(method.getParameters()).filter(sent -> sent.isAnnotationPresent(RequestParam.class))
                                .map(Parameter::getName).collect(Collectors.toCollection(TreeSet::new)));
            }
        }
        var ofTheFile = new TreeMap<String, Set<String>>();
        operations().forEach((request, place) -> {
            if (request.startsWith("GET /owner/map/")) {
                ofTheFile.put(request, FILE.at(place + "/parameters").valueStream()
                        .map(sent -> FILE.at(sent.get("$ref").asString().substring(1)))
                        .filter(sent -> sent.get("in").asString().equals("query"))
                        .map(sent -> sent.get("name").asString()).collect(Collectors.toCollection(TreeSet::new)));
            }
        });
        assertEquals(ofTheServer, ofTheFile);
    }

    /** What an app has to know before it meets it: what each number counts, and that it can meet another kind. */
    @Test
    void theFileSaysHowThingsAreCountedAndThatMoreKindsCanCome() {
        var said = FILE.at("/info/description").asString();
        var counted = said.substring(said.indexOf("**How things are counted.**"));
        FILE.at("/components/schemas/Numbers/properties").propertyNames()
                .forEach(number -> assertTrue(counted.contains("\n| `" + number + "` | "), number));
        assertTrue(FILE.at("/components/schemas/ShortItem/properties/kind/description").asString()
                .contains("New values can come"));
    }

    /** An app can rely on every field of a success. */
    @Test
    void everyFieldOfASuccessIsRequired() {
        operations().forEach((request, place) -> FILE.at(place + "/responses").properties().stream()
                .filter(status -> status.getKey().startsWith("2"))
                .forEach(status -> assertAllRequired(request, status.getValue())));
    }

    private static void assertAllRequired(String request, JsonNode node) {
        if (node.has("$ref")) {
            var named = node.get("$ref").asString();
            // A problem has only the data of its code.
            if (!"#/components/schemas/ItemProblem".equals(named)) {
                assertAllRequired(request, FILE.at(named.substring(1)));
            }
            return;
        }
        if (node.path("properties").isObject()) {
            var required = node.path("required").valueStream().map(JsonNode::asString).toList();
            assertEquals(new TreeSet<>(node.get("properties").propertyNames()), new TreeSet<>(required),
                    request + " " + node);
        }
        node.forEach(child -> assertAllRequired(request, child));
    }

    /** With every field, also those that are null. */
    @Test
    void theExampleOfEachAddressOfTheOverviewFitsItsSchema() {
        var overview = operations().entrySet().stream().filter(known -> known.getKey().startsWith("GET /owner/map/"))
                .toList();
        assertEquals(10, overview.size());
        overview.forEach(known -> {
            var answer = known.getValue() + "/responses/200/content/application~1json";
            assertFits(answer + "/schema", FILE.at(answer + "/example").toString(), known.getKey());
        });
    }

    /** A query in the request, and content that is left out where the file lets it be. */
    @Test
    void aQueryAndContentThatIsLeftOutAreAsTheFileSays() throws Exception {
        var version = "PUT /owner/versions/" + UUID.randomUUID();

        checkContent(version + "/approval", "");
        assertThrows(AssertionError.class, () -> checkContent(version, ""), "this content is required");
        assertEquals(200, ask("GET /owner/projects?limit=1", "", bearer(signIn())).status());
    }

    @Test
    void theAddressesThatNeedAProofAreThoseOfTheDoors() {
        var marked = new TreeSet<String>();
        var saying = new TreeSet<String>();
        operations().forEach((request, place) -> {
            var operation = FILE.at(place);
            if (operation.path("x-fresh-proof").asBoolean(false)) {
                marked.add(request);
            }
            for (var response : operation.get("responses")) {
                var said = response.has("$ref") ? FILE.at(response.get("$ref").asString().substring(1)) : response;
                if (said.toString().contains("fresh-proof-needed")) {
                    saying.add(request);
                }
            }
        });

        assertFalse(marked.isEmpty());
        assertEquals(new TreeSet<>(Doors.NEED_PROOF), marked);
        assertEquals(marked, saying, "these answer fresh-proof-needed by the file");
    }
}
