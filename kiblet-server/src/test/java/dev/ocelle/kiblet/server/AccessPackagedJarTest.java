// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.server.PackagedServer.Typed;
import dev.ocelle.kiblet.store.sqlite.SqliteAccessStore;
import java.io.IOException;
import java.net.InetAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;

/** The owner, the commands on a real terminal and a restore, with the packaged jar. Few starts, as each costs time. */
@EnabledOnOs(OS.LINUX)
@Execution(ExecutionMode.CONCURRENT)
class AccessPackagedJarTest {

    private static final Map<String, String> UTF_8 = Map.of("LC_ALL", "C.UTF-8");
    private static final String FIRST = "made-up first password with ä";
    private static final String SECOND = "made-up second password";
    private static final String RULE = "Write the made-up tests first.";
    private static final String NO_TERMINAL = "The password is asked on a terminal, and there is none here.";

    @TempDir
    private Path temp;

    private PackagedServer jar;
    private Path folder;
    private Path accessFile;

    /** What the first server leaves behind: a key that stays good and one that is withdrawn after the backup. */
    private String keptKey;
    private String withdrawnKey;

    /** {@link PackagedJarTest} restores where there is no access file. */
    @Test
    void anOwnerIsMadeAndARestoreBringsNothingBack() throws Exception {
        jar = new PackagedServer(temp);
        folder = Files.createDirectory(temp.resolve("data")).toRealPath();
        accessFile = folder.resolve("kiblet-access.db");

        var piped = jar.runWithInput(folder, UTF_8, "Robin Example\n" + FIRST + "\n" + FIRST + "\n", "make-owner");
        assertEquals(1, piped.code(), piped.output());
        assertTrue(piped.output().startsWith(NO_TERMINAL), piped.output());
        try (var made = Files.list(folder)) {
            assertEquals(List.of(), made.toList());
        }

        var log = jar.whileRunning(folder, UTF_8, List.of(), this::beforeTheRestore);
        assertTrue(log.contains(accessFile + ": there is no owner account yet"), log);
        assertFalse(log.contains(FIRST) || log.contains(SECOND), log);

        var access = Files.readAllBytes(accessFile);
        Files.createDirectory(folder.resolve("restored"));
        var restored = jar.run(folder, UTF_8, "restore", "before.kiblet.gz", "restored/kiblet.db");
        assertEquals(0, restored.code(), restored.output());
        jar.whileRunning(folder, UTF_8,
                List.of("--kiblet.database=restored/kiblet.db", "--kiblet.access-file=kiblet-access.db"), port -> {
                    assertHealthUp(port);
                    assertRefused(call(port, "GET /agents/demo", withdrawnKey, null));
                    assertEquals(200, call(port, "GET /agents/demo", keptKey, null).statusCode());
                    // Before the sign-in, which writes into it.
                    assertArrayEquals(access, Files.readAllBytes(accessFile));
                    var rules = call(port, "GET /owner/rules", secret(signIn(port, SECOND), "signIn"), null);
                    assertTrue(rules.body().contains(RULE), rules.body());
                });
    }

    private void beforeTheRestore(int port) throws Exception {
        assertHealthUp(port);
        for (var request : List.of("GET /owner/projects", "GET /agents/demo", "GET /unknown")) {
            assertRefused(call(port, request, null, null));
        }
        assertRefused(signIn(port, FIRST));

        var made = jar.onTerminal(folder, UTF_8, List.of(new Typed("Name of the owner: ", "Robin Example"),
                new Typed("New password", FIRST), new Typed("The same password again: ", FIRST)), "make-owner");
        assertEquals(0, made.code(), made.output());
        assertTrue(made.output().contains("The owner account is made: " + accessFile), made.output());
        assertFalse(made.output().contains(FIRST), made.output());
        var hash = SqliteAccessStore.open(accessFile).owner().orElseThrow().passwordHash();
        assertTrue(hash.startsWith("$2a$12$"), "the slow hash: " + hash);

        var owner = secret(signIn(port, FIRST), "signIn");
        assertEquals(201, call(port, "POST /owner/projects", owner,
                "{\"id\":\"demo\",\"name\":\"Demo\",\"kinds\":[]}").statusCode());
        assertEquals(200, call(port, "POST /owner/proof", owner, "{\"password\":\"" + FIRST + "\"}").statusCode());
        var key = "{\"name\":\"Agent\",\"end\":\"" + Instant.now().plus(Duration.ofDays(1)) + "\"}";
        keptKey = secret(call(port, "POST /owner/projects/demo/keys", owner, key), "key");
        var second = call(port, "POST /owner/projects/demo/keys", owner, key);
        withdrawnKey = secret(second, "key");

        var rule = call(port, "PUT /owner/versions/" + UUID.randomUUID(), owner, """
                {"rule":null,"inForce":null,"text":"%s","reason":"Mistakes show early.","priority":"P2",\
                "kinds":[],"paths":[],"source":null,"links":[],"project":"demo"}""".formatted(RULE));
        assertEquals(200, rule.statusCode(), rule.body());

        var backup = jar.run(folder, UTF_8, "backup", "kiblet.db", "before.kiblet.gz");
        assertEquals(0, backup.code(), backup.output());

        assertEquals(200, call(port, "GET /agents/demo", withdrawnKey, null).statusCode());
        assertEquals(204, call(port,
                "DELETE /owner/projects/demo/keys/" + field(second.body(), "id"), owner, null).statusCode());
        assertRefused(call(port, "GET /agents/demo", withdrawnKey, null));

        var changed = jar.onTerminal(folder, UTF_8,
                List.of(new Typed("New password", SECOND), new Typed("The same password again: ", SECOND)),
                "new-password");
        assertEquals(0, changed.code(), changed.output());
        assertFalse(changed.output().contains(SECOND), changed.output());

        assertRefused(call(port, "GET /owner/projects", owner, null));
        var old = signIn(port, FIRST);
        assertEquals(403, old.statusCode(), old.body());
        assertTrue(old.body().contains("\"code\":\"wrong-password\""), old.body());
        secret(signIn(port, SECOND), "signIn");
        assertEquals(200, call(port, "GET /agents/demo", keptKey, null).statusCode());
    }

    private static void assertHealthUp(int port) throws Exception {
        PackagedJarTest.assertHealthUp(InetAddress.getByName("127.0.0.1"), port);
    }

    private static void assertRefused(HttpResponse<String> answer) {
        assertEquals(401, answer.statusCode(), answer.body());
    }

    private static HttpResponse<String> signIn(int port, String password) throws IOException, InterruptedException {
        return call(port, "POST /owner/sign-ins", null, "{\"password\":\"" + password + "\",\"app\":\"Test app\"}");
    }

    /** @param request method and address; the secret and the content may be null */
    private static HttpResponse<String> call(int port, String request, String secret, String content)
            throws IOException, InterruptedException {
        var parts = request.split(" ");
        var builder = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + parts[1]))
                .timeout(PackagedServer.START_LIMIT)
                .method(parts[0], content == null ? BodyPublishers.noBody() : BodyPublishers.ofString(content));
        if (secret != null) {
            builder.header("Authorization", "Bearer " + secret);
        }
        if (content != null) {
            builder.header("Content-Type", "application/json");
        }
        try (var client = HttpClient.newBuilder().proxy(HttpClient.Builder.NO_PROXY).build()) {
            return client.send(builder.build(), BodyHandlers.ofString());
        }
    }

    private static String secret(HttpResponse<String> answer, String name) {
        assertEquals(201, answer.statusCode(), answer.body());
        return field(answer.body(), name);
    }

    private static String field(String content, String name) {
        var found = Pattern.compile("\"" + name + "\":\"([^\"]*)\"").matcher(content);
        assertTrue(found.find(), content);
        return found.group(1);
    }
}
