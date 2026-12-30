// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.access;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.Kiblet;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.access.AccessStore;
import dev.ocelle.kiblet.core.store.Store;
import dev.ocelle.kiblet.store.sqlite.SqliteStore;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.web.authentication.preauth.PreAuthenticatedAuthenticationToken;

/** Everybody who does not get in receives the same bytes, and no code of an address runs. */
class OneRefusalTest extends RealPort {

    private static final Optional<Instant> NEVER = Optional.empty();
    private static final List<String> ADDRESSES = List.of("/owner", "/owner/test/asker", "/owner/projects/test/keys",
            "/owner/sign-ins", "/owner/unknown", "/agents/test", "/agents/test/test/asker", "/agents/other",
            "/agents/no-such-project", "/agents", "/agents/", "/agents/Not_An_Identifier", "/", "/unknown", "/error",
            "/logout", "/login", "/test-without-a-door", "/actuator", "/actuator/", "/actuator/env",
            "/actuator/health/", "/actuator/health/liveness", "/actuator/health/storeHealth", "/favicon.ico");

    private Received refusal;

    @BeforeEach
    void askForTheRefusal() throws Exception {
        refusal = send("GET /agents/no-such-project");
        assertEquals(401, refusal.status());
    }

    private void assertRefused(String request, String... headers) throws Exception {
        assertEquals(refusal, send(request, headers), () -> request + " " + String.join(", ", headers));
    }

    @Test
    void theRefusalSaysNothing() throws Exception {
        assertEquals("{\"type\":\"about:blank\",\"title\":\"Unauthorized\",\"status\":401,\"code\":\"refused\"}",
                refusal.content());
        assertEquals("Bearer", refusal.header("WWW-Authenticate"));
        assertEquals("application/problem+json", refusal.header("Content-Type"));
        assertEquals(null, refusal.header("Set-Cookie"));
        assertEquals(null, refusal.header("Vary"));
    }

    /** What opens the doors, so that the other tests are not refused for another reason. */
    @Test
    void theRightSecretGetsIn() throws Exception {
        // Other test classes can have made projects on the same server.
        var projects = kiblet.forOwner(new Identity("Test Owner", Identity.Kind.PERSON)).projects().size();
        assertTrue(projects >= 2, "projects: " + projects);
        assertEquals("Identity[name=Test Owner, kind=PERSON] true " + projects,
                send("GET /owner/test/asker", bearer(signIn())).content());
        assertEquals(200, send("GET /agents/test/test/asker", bearer(key("test"))).status());
        assertEquals(200, send("GET /owner/test/asker", "authorization: bEARER " + signIn().text()).status());
    }

    @Test
    void everyWrongSecretIsRefusedEverywhere() throws Exception {
        var runs = TestAddresses.RUNS.get();
        var good = signIn();
        var key = key("test");
        var ended = signIn();
        access.endSignIn(access.signIn(Secrets.fingerprint(ended)).orElseThrow().id());
        var wrong = new ArrayList<List<String>>(List.of(
                List.of(),
                List.of("Authorization:"),
                List.of("Authorization: Bearer"),
                List.of("Authorization: Bearer x"),
                List.of("Authorization: " + key.text()),
                List.of("Authorization: Basic " + key.text()),
                List.of("Authorization: Bearer, Bearer " + good.text()),
                List.of("Authorization: Bearer " + good.text() + ", Bearer " + key.text()),
                List.of("Authorization: Bearer  " + good.text()),
                List.of("Authorization: Bearer " + good.text() + "\u0085"),
                List.of(bearer(good), bearer(good)),
                List.of(bearer(key), bearer(key)),
                List.of(bearer(good), bearer(key)),
                List.of("Authorization: Basic x", bearer(good)),
                List.of("Cookie: Authorization=" + good.text() + "; JSESSIONID=" + good.text()),
                List.of("X-Authorization: Bearer " + good.text()),
                List.of(bearer(new Secret(good.text().toUpperCase()))),
                List.of(bearer(new Secret(good.text() + "x")))));
        for (var secret : List.of(Secrets.newKey(), Secrets.newSignIn(), ended, new Secret("kiblet_key_"),
                new Secret("kiblet_signin_"), key("test", NOW, NEVER),
                key("test", NOW.plusSeconds(9), Optional.of(NOW)), key("no-such-project"), signIn(NOW, NEVER),
                new Secret(Secrets.fingerprint(good).value()), new Secret(Secrets.fingerprint(key).value()))) {
            wrong.add(List.of(bearer(secret)));
        }
        for (var headers : wrong) {
            for (var address : ADDRESSES) {
                assertRefused("GET " + address, headers.toArray(String[]::new));
            }
        }
        assertEquals(runs, TestAddresses.RUNS.get());
    }

    @Test
    void eachDoorRefusesTheOtherVisitor() throws Exception {
        var runs = TestAddresses.RUNS.get();
        for (var address : ADDRESSES) {
            if (!address.startsWith("/agents/test")) {
                assertRefused("GET " + address, bearer(key("test")));
            }
            if (!address.startsWith("/owner")) {
                assertRefused("GET " + address, bearer(signIn(NOW.plusSeconds(60), Optional.of(NOW))));
            }
        }
        for (var method : List.of("POST", "PUT", "PATCH", "DELETE", "OPTIONS", "TRACE")) {
            for (var address : List.of("/owner/projects/test/keys", "/owner/projects/test/public",
                    "/owner/test/content", "/agents/other", "/logout", "/test-without-a-door")) {
                assertRefused(method + " " + address, bearer(key("test")));
            }
            assertRefused(method + " /agents/test", bearer(signIn()));
            assertRefused(method + " /logout", bearer(signIn()));
            assertRefused(method + " /actuator/health", bearer(signIn()));
        }
        assertEquals(runs, TestAddresses.RUNS.get());
    }

    @Test
    void aSecretInTheAddressIsNotLookedAt() throws Exception {
        for (var name : List.of("access_token", "token", "Authorization", "key")) {
            assertRefused("GET /owner/test/asker?" + name + "=" + signIn().text());
            assertRefused("GET /agents/test?" + name + "=" + key("test").text());
            assertRefused("GET /agents/test?" + name + "=Bearer%20" + key("test").text());
        }
    }

    @Test
    void theMethodDoesNotMatter() throws Exception {
        for (var method : List.of("POST", "PUT", "PATCH", "DELETE", "OPTIONS", "TRACE", "MADEUP", "get")) {
            for (var address : ADDRESSES) {
                if (!(method.equals("POST") && address.equals("/owner/sign-ins"))) {
                    assertRefused(method + " " + address);
                    assertRefused(method + " " + address, bearer(Secrets.newKey()));
                }
            }
            assertRefused(method + " /actuator/health");
        }
        assertRefused("TRACE /owner/test/asker", bearer(signIn()));
        assertRefused("TRACE /agents/test", bearer(key("test")));
        var head = send("HEAD /owner/test/asker");
        assertEquals(refusal.head(), head.head());
    }

    /** These ask for another method than the one that the rule saw. */
    @Test
    void theMethodCannotBeReplaced() throws Exception {
        var content = "_method=DELETE";
        var answer = sendWith(content, "POST /owner/projects/test/public?_method=DELETE",
                "Content-Type: application/x-www-form-urlencoded", "X-HTTP-Method-Override: DELETE", bearer(signIn()));

        assertEquals("method-not-allowed", codeOf(answer));
    }

    @Test
    void unusualAddressesOpenNothing() throws Exception {
        var runs = TestAddresses.RUNS.get();
        var key = bearer(key("test"));
        for (var address : List.of("/agents/other", "/agents/%6fther", "/agents/test/../other",
                "/agents/test/%2e%2e/other", "/agents/test/./test/asker", "/agents//test", "//agents/test",
                "/agents/test;x=y", "/agents/test%3bx",
                "/agents;/test", "/agents/TEST", "/AGENTS/test", "/agents/test%20", "/agents/%20test",
                "/agents/t%65st%0a", "/agents/%2574est", "/owner/../agents/test", "/agents/test/../../owner/test/asker",
                "/agents/test/..;/other", "/agents/test%00")) {
            var answer = send("GET " + address, key);
            // What Tomcat cannot read at all has a page of its own, the same without a key.
            var expected = answer.status() == 400 ? send("GET " + address) : refusal;
            assertEquals(expected, answer, address);
        }
        for (var address : List.of("/%6fwner/test/asker", "/owner/%74est/asker", "/owner//test/asker",
                "/OWNER/test/asker", "/owner;x/test/asker", "/owner/test/asker/", "/actuator/%68ealth/liveness",
                "/test-without-a-doo%72")) {
            assertRefused("GET " + address);
            assertRefused("GET " + address, key);
        }
        assertRefused("GET http://127.0.0.1:" + port + "/owner/test/asker", key);
        assertRefused("GET http://127.0.0.1:" + port + "/agents/other", key);
        assertEquals(runs, TestAddresses.RUNS.get());
        assertEquals(200, send("GET /agents/%74est", key).status());
    }

    /** Each is another writing of an address that needs a proof. */
    @Test
    void unusualAddressesDoNotGoRoundTheProof() throws Exception {
        var runs = TestAddresses.RUNS.get();
        var signIn = bearer(signIn());
        for (var address : List.of("/owner/projects/test/key%73", "/owner/projects/%74est/keys",
                "/%6fwner/projects/test/keys", "/owner/projects/test/keys?x=y", "/owner/projects/test/keys/",
                "/owner/projects/test/keys.json",
                "/owner/projects/test/KEYS", "/owner/projects//test/keys", "/owner/projects/test/keys;x=y",
                "/owner/./projects/test/keys")) {
            send("POST " + address, signIn);
        }
        assertEquals(runs, TestAddresses.RUNS.get());
    }

    @Test
    void theContentIsNotLookedAt() throws Exception {
        var form = "Content-Type: application/x-www-form-urlencoded";
        for (var method : List.of("POST", "PUT", "PATCH", "DELETE")) {
            for (var header : List.of("X-Test: 1", bearer(Secrets.newKey()), bearer(key("other")))) {
                for (var address : List.of("/owner/test/content", "/agents/test/test/content", "/unknown")) {
                    assertEquals(refusal, sendWith("a=%zz&%=&_csrf=%", method + " " + address, form, header));
                    assertEquals(refusal, sendWith("{\"broken", method + " " + address,
                            "Content-Type: application/json", header));
                    // The rest of the content never comes. Whoever waits for it runs into the limit of the test.
                    assertEquals(refusal, send(method + " " + address, form, header, "Content-Length: 50"));
                    assertEquals(refusal, send(method + " " + address,
                            "Content-Type: multipart/form-data; boundary=x", header, "Content-Length: 50"));
                }
            }
        }
    }

    @Test
    void aPageThatIsNotNamedGetsTheRefusal() throws Exception {
        assertRefused("GET /owner/test/asker", "Origin: https://unknown.example", bearer(signIn()));
        assertRefused("GET /owner/test/asker", "Origin: https://a.example", "Origin: https://a.example",
                bearer(signIn()));
        assertRefused("GET /agents/test", "Origin: https://unknown.example", bearer(key("test")));
        assertRefused("GET /actuator/health", "Origin: https://unknown.example");
        assertRefused("POST /owner/sign-ins", "Origin: https://unknown.example");
        assertRefused("GET /owner/test/asker", "Origin: https://unknown\u0085.example", bearer(signIn()));
    }

    @Test
    void withoutTheAccessFileNobodyGetsInAndTheAnswerSaysWhy() throws Exception {
        var key = bearer(key("test"));
        var signIn = bearer(signIn());
        var away = accessFile().resolveSibling("away.db");
        Files.move(accessFile(), away);
        try {
            for (var answer : List.of(send("GET /agents/test", key), send("GET /owner/test/asker", signIn),
                    send("GET /agents/other", key), send("POST /owner/sign-ins"))) {
                assertEquals(503, answer.status());
                assertEquals("{\"type\":\"about:blank\",\"title\":\"Service Unavailable\",\"status\":503,"
                        + "\"code\":\"storage-failed\"}", answer.content());
                assertEquals("application/problem+json", answer.header("Content-Type"));
            }
            assertRefused("GET /agents/test");
            assertFalse(Files.exists(accessFile()));
        } finally {
            Files.move(away, accessFile());
        }
        assertEquals(200, send("GET /agents/test", key).status());
    }

    /** The bearers of an open sign-in and of health send whatever they have. */
    @Test
    void anOldSecretDoesNotCloseWhatIsOpen() throws Exception {
        assertEquals(200, send("GET /actuator/health", bearer(Secrets.newKey())).status());
        assertFalse(send("POST /owner/sign-ins", bearer(Secrets.newSignIn())).content().contains("\"refused\""));
        assertFalse(send("POST /owner/sign-ins").content().contains("\"refused\""));
    }

    @Test
    void everyKeyWithARightBeginningTakesTheSameSteps() throws Exception {
        var calls = new ArrayList<String>();
        var askers = new Askers(watched(AccessStore.class, access, calls::add), clock);
        try (var store = SqliteStore.open(Files.createTempDirectory("rules").resolve("kiblet.db"))) {
            var counted = new Kiblet(watched(Store.class, store, calls::add), InstantSource.system(), UUID::randomUUID);
            var desks = new Desks(counted, new StaticListableBeanFactory().getBeanProvider(DoorAgain.class));
            counted.forOwner(new Identity("Test Owner", Identity.Kind.PERSON))
                    .makeProject(new ProjectId("test"), "Test project", Set.of());

            for (var wrong : List.of(Secrets.newKey(), key("test", NOW, NEVER),
                    key("test", NOW.plusSeconds(60), Optional.of(NOW)), key("other"))) {
                calls.clear();
                assertFalse(isOpen(askers, desks, wrong));
                assertEquals(List.of("key"), calls);
            }
            calls.clear();
            assertTrue(isOpen(askers, desks, key("test")));
            assertEquals(List.of("key", "ask"), calls);
        }
    }

    /** The sign-in and the account are two questions. What happens between them counts. */
    @Test
    void aSignInThatEndsWhileTheAccountIsReadIsRefused() {
        for (var end : List.<Runnable>of(() -> access.newPassword(HASH, NOW),
                () -> access.signIns().forEach(one -> access.endSignIn(one.id())),
                () -> clock.set(NOW.plus(TWELVE_HOURS)))) {
            clock.set(NOW);
            var visitor = new PreAuthenticatedAuthenticationToken("", signIn());
            var askers = new Askers(watched(AccessStore.class, access, call -> {
                if (call.equals("owner")) {
                    end.run();
                }
            }), clock);

            assertThrows(BadCredentialsException.class, () -> askers.authenticate(visitor));
        }
    }

    private static boolean isOpen(Askers askers, Desks desks, Secret secret) {
        try {
            return desks.isOpenTo(askers.authenticate(new PreAuthenticatedAuthenticationToken("", secret)), "test");
        } catch (BadCredentialsException e) {
            return false;
        }
    }

    /** @param before gets the name of each call before it runs */
    private static <T> T watched(Class<T> port, T store, Consumer<String> before) {
        return port.cast(Proxy.newProxyInstance(port.getClassLoader(), new Class<?>[] {port},
                (proxy, method, given) -> {
                    before.accept(method.getName());
                    try {
                        return method.invoke(store, given);
                    } catch (InvocationTargetException e) {
                        throw e.getCause();
                    }
                }));
    }
}
