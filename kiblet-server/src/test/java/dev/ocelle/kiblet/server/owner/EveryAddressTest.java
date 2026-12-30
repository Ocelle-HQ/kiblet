// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.owner;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.OwnerDesk;
import dev.ocelle.kiblet.core.ProjectDesk;
import dev.ocelle.kiblet.server.access.Asker;
import dev.ocelle.kiblet.server.access.Secret;
import dev.ocelle.kiblet.server.access.TestAddresses;
import dev.ocelle.kiblet.server.access.Visitors.Visitor;
import jakarta.servlet.http.Part;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.MethodParameter;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.support.MultipartResolutionDelegate;
import org.springframework.web.servlet.HandlerMapping;
import org.springframework.web.servlet.function.RouterFunctions;
import org.springframework.web.servlet.function.ServerResponse;
import org.springframework.web.servlet.function.support.RouterFunctionMapping;
import org.springframework.web.servlet.handler.AbstractUrlHandlerMapping;
import org.springframework.web.servlet.handler.SimpleUrlHandlerMapping;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.RequestMappingInfoHandlerMapping;

/**
 * Takes every address from the running server, so a new one is looked at without a change here. It must stand behind
 * one of the two doors, in the package of that door, and open to the right secret and to no other.
 */
class EveryAddressTest extends AgainstTheFile {

    /**
     * @param request method and address, as in the OpenAPI file; without a method if it has none
     * @param onlyGet whether its mapping names GET and no other method
     */
    private record Address(String request, Class<?> code, boolean onlyGet, List<MethodParameter> takes) {

        private boolean isFrom(Class<?> addresses) {
            return code.getNestHost() == addresses;
        }
    }

    private static final String SERVER = "dev.ocelle.kiblet.server.";
    private static final String OPEN = "GET /actuator/health";
    private static final String SIGN_IN = "POST /owner/sign-ins";
    /** Not ours, and closed to everybody who asks: the page for errors, and the parts of health. */
    private static final Set<String> CLOSED = Set.of("/error", "GET /actuator/health/**");

    private static final Set<Class<?>> KNOWN = Set.of(Visitor.class, Asker.class, Asker.Owner.class,
            Asker.Agent.class, OwnerDesk.class, ProjectDesk.class);

    @Autowired
    private WebApplicationContext context;

    private static List<Address> addresses(Collection<HandlerMapping> kinds) {
        var all = new ArrayList<Address>();
        for (var kind : kinds) {
            switch (kind) {
                case RequestMappingInfoHandlerMapping methods -> methods.getHandlerMethods().forEach((info, method) ->
                        requests(info).forEach(request -> all.add(new Address(request, method.getBeanType(),
                                info.getMethodsCondition().getMethods().equals(Set.of(RequestMethod.GET)),
                                List.of(method.getMethodParameters())))));
                case RouterFunctionMapping routes -> assertEquals(null, routes.getRouterFunction());
                case AbstractUrlHandlerMapping files -> {
                    assertEquals(Map.of(), files.getHandlerMap());
                    assertEquals(null, files.getRootHandler());
                    assertEquals(null, files.getDefaultHandler());
                }
                default -> throw new AssertionError("a kind of address that this test does not know: " + kind);
            }
        }
        return all;
    }

    private static Stream<String> requests(RequestMappingInfo info) {
        var methods = info.getMethodsCondition().getMethods();
        return info.getPatternValues().stream().flatMap(address -> methods.isEmpty() ? Stream.of(address)
                : methods.stream().map(method -> method + " " + address));
    }

    private List<Address> addresses() {
        return addresses(context.getBeansOfType(HandlerMapping.class).values());
    }

    /**
     * After any other way to read the content, such as {@code @RequestParam} for a form, {@code HttpEntity} or the
     * request itself, the door is not asked again, and what ended meanwhile still gets in. Whoever needs one more
     * kind says here why it does not read the content, or how the door is asked after it. Content is a record of
     * ours: Spring gives a text or bytes without the limit for content.
     *
     * <p>A {@code @RequestParam} is the query and no content where the mapping names GET alone, because Tomcat reads a
     * form only for POST. A file or a part would be content also then. That none is read for other types relies on
     * {@code spring.servlet.multipart.enabled=false}: with it, Spring reads multipart content of every method.
     */
    private static boolean isKnown(Address address, MethodParameter taken) {
        return taken.hasParameterAnnotation(RequestParam.class) && address.onlyGet()
                && !MultipartResolutionDelegate.isMultipartArgument(taken)
                || taken.hasParameterAnnotation(RequestBody.class) && taken.getParameterType().isRecord()
                || taken.hasParameterAnnotation(PathVariable.class) || KNOWN.contains(taken.getParameterType());
    }

    private Received sendTo(Address address, Secret secret, String... more) throws Exception {
        // No such project, so nothing is changed. An agent needs one that exists.
        var project = address.request().contains("/agents/") ? "test" : "no-such-project";
        var filled = address.request().replace("{project}", project).replaceAll("\\{\\w+}",
                UUID.randomUUID().toString());
        return send(filled.startsWith("/") ? "GET " + filled : filled, Stream.concat(Stream.of(more),
                Stream.ofNullable(secret).map(EveryAddressTest::bearer)).toArray(String[]::new));
    }

    /** Everything that is wrong with it. */
    private List<String> mistakes(Address address) throws Exception {
        var path = address.request().replaceFirst("^[A-Z]+ ", "");
        var refusal = send("GET /unknown");
        var owner = signIn(NOW.plus(TWELVE_HOURS), Optional.of(NOW));
        var agent = key("test");
        var found = new ArrayList<String>();
        if (address.request().equals(OPEN)) {
            return found;
        }
        var isOwners = path.startsWith("/owner/");
        var isAgents = path.startsWith("/agents/{project}");
        if (!isOwners && !isAgents && !CLOSED.contains(address.request())) {
            found.add("no door");
        }
        if (isOwners && !address.code().getPackageName().equals(SERVER + "owner")
                || isAgents && !address.code().getPackageName().equals(SERVER + "agents")) {
            found.add("wrong package");
        }
        if ((isOwners || isAgents) && !address.takes().stream().allMatch(taken -> isKnown(address, taken))) {
            found.add("takes something else");
        }
        if (isOwners && !operations().containsKey(address.request())) {
            found.add("not in the file");
        }
        if (!address.request().equals(SIGN_IN) && !sendTo(address, null).equals(refusal)) {
            found.add("open to everybody");
        }
        if (!address.request().equals(SIGN_IN) && !isAgents && !sendTo(address, agent).equals(refusal)) {
            found.add("open to an agent");
        }
        if (!isOwners && !sendTo(address, owner).equals(refusal)) {
            found.add("open to the owner");
        }
        if (isOwners && sendTo(address, owner).equals(refusal) || isAgents && sendTo(address, agent).equals(refusal)) {
            found.add("closed to the right secret");
        }
        // Without content, so an address that looks at Accept only at its end answers 400 or something else.
        if (hasAnswer(address.request()) && sendTo(address, owner, "Accept: text/plain").status() != 406) {
            found.add("runs before it looks at Accept");
        }
        return found;
    }

    @Test
    void everyAddressStandsBehindItsDoor() throws Exception {
        var real = addresses().stream().filter(address -> !address.isFrom(TestAddresses.class)).toList();

        for (var address : real) {
            assertEquals(List.of(), mistakes(address), address::toString);
        }
        // So that the list is not empty by mistake.
        var requests = real.stream().map(Address::request).collect(Collectors.toSet());
        for (var known : List.of(OPEN, SIGN_IN, "GET /owner/sign-ins", "DELETE /owner/sign-ins/{signIn}",
                "POST /owner/proof", "GET /agents/{project}", "/error")) {
            assertTrue(requests.contains(known), known);
        }
    }

    /** The addresses for tests have every mistake that this test must notice. */
    @Test
    void aMistakeIsNoticed() throws Exception {
        var found = new TreeMap<String, List<String>>();
        for (var address : addresses()) {
            if (address.isFrom(TestAddresses.class)) {
                found.put(address.request(), mistakes(address));
            }
        }

        assertEquals(List.of("no door"), found.get("/test-without-a-door"));
        assertEquals(List.of("wrong package", "not in the file"), found.get("GET /owner/test/asker"));
        assertEquals(List.of("wrong package", "not in the file", "closed to the right secret"),
                found.get("GET /owner/test/wrong-desk"));
        assertEquals(List.of("wrong package"), found.get("GET /agents/{project}/test/asker"));
        assertEquals(List.of("wrong package", "closed to the right secret"),
                found.get("GET /agents/{project}/test/wrong-desk"));
        for (var other : List.of("POST /owner/test/form", "GET /owner/test/visitor", "POST /owner/test/text",
                "POST /owner/test/bytes")) {
            assertTrue(found.get(other).contains("takes something else"), other);
        }
        assertEquals(List.of("no door", "open to everybody", "open to an agent", "open to the owner"),
                mistakes(new Address("GET /actuator/health?made-up", getClass(), true, List.of())));
    }

    private interface MadeUp {
        void takes(@RequestParam String text, @RequestParam MultipartFile file, @RequestParam Part part,
                @RequestParam List<MultipartFile> files);
    }

    @Test
    void aQueryIsKnownOnlyWhereNoContentCanFillIt() throws Exception {
        var method = MadeUp.class.getMethod("takes", String.class, MultipartFile.class, Part.class, List.class);
        var takes = IntStream.range(0, 4).mapToObj(at -> new MethodParameter(method, at)).toList();
        var onlyGet = new Address("GET /made-up", getClass(), true, takes);

        assertEquals(List.of(true, false, false, false), takes.stream().map(taken -> isKnown(onlyGet, taken)).toList());
        // GET and another method, or another method alone.
        assertFalse(isKnown(new Address("GET /made-up", getClass(), false, takes), takes.getFirst()));
    }

    /** The content is announced and begun, and never ends: an address that read it would not answer. */
    @Test
    void theContentOfAGetIsNotRead() throws Exception {
        var secret = signIn();
        for (var type : List.of("application/x-www-form-urlencoded", "multipart/form-data; boundary=made-up")) {
            try (var socket = begin("GET /owner/proposals HTTP/1.1\r\nHost: 127.0.0.1:" + port + "\r\n"
                    + bearer(secret) + "\r\nContent-Type: " + type + "\r\nContent-Length: 1000\r\n\r\nlimit=0")) {
                var answer = receive(socket, false);

                // With limit=0 as a parameter it would be 400.
                assertEquals(200, answer.status(), type + " " + answer.content());
                check("GET /owner/proposals", answer);
            }
        }
    }

    /** For the other tests, which leave the look at each answer to {@link AgainstTheFile}. */
    @Test
    void anAnswerThatIsNotInTheFileIsNoticed() {
        for (var wrong : List.of(answer(403, 403, "fresh-proof-needed"), answer(403, 400, "wrong-password"),
                answer(404, 404, "unknown-project"), answer(418, 418, "wrong-password"))) {
            assertThrows(AssertionError.class, () -> check(SIGN_IN, wrong), wrong::toString);
        }
        check(SIGN_IN, answer(403, 403, "wrong-password"));
        check(SIGN_IN, answer(404, 404, "not-found"));
    }

    private static Received answer(int status, int statusInContent, String code) {
        return new Received("HTTP/1.1 " + status + " \r\nContent-Type: application/problem+json\r\n",
                "{\"type\":\"about:blank\",\"title\":\"Made up\",\"status\":" + statusInContent + ",\"code\":\"" + code
                        + "\"}");
    }

    @Test
    void anotherKindOfAddressIsNoticed() {
        var function = new RouterFunctionMapping(RouterFunctions.route()
                .GET("/owner/made-up", request -> ServerResponse.ok().build()).build());
        var handler = new SimpleUrlHandlerMapping();
        handler.setRootHandler(new Object());
        for (var other : List.<HandlerMapping>of(request -> null, function, handler)) {
            assertThrows(AssertionError.class, () -> addresses(List.of(other)), other::toString);
        }
    }

    /** What does not go through Spring's own servlet is not in the list above. */
    @Test
    void thereIsNoOtherServlet() {
        assertEquals(Map.of("dispatcherServlet", List.of("/")),
                context.getServletContext().getServletRegistrations().entrySet().stream().collect(Collectors.toMap(
                        Map.Entry::getKey, servlet -> List.copyOf(servlet.getValue().getMappings()))));
    }
}
