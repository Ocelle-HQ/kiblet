// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.security.auth.module.UnixSystem;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.server.access.Passwords;
import dev.ocelle.kiblet.server.access.RealPort;
import dev.ocelle.kiblet.server.access.Secret;
import dev.ocelle.kiblet.server.access.Secrets;
import dev.ocelle.kiblet.server.access.TestAddresses;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.Isolated;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.logging.LogLevel;
import org.springframework.boot.logging.LoggingSystem;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.test.context.TestPropertySource;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

/**
 * Every address with good and broken requests and both commands, with the whole log at {@code TRACE}. Then no
 * password, key or sign-in is in the log, in an answer, in a file of either store or in a backup. Also, the server
 * takes itself for one in a cloud. It runs alone: the level is that of the whole process, and everything that
 * another test would write meanwhile is kept too.
 */
@TestPropertySource(properties = {"logging.level.root=TRACE", "spring.mvc.log-request-details=true",
        "spring.main.cloud-platform=kubernetes", "kiblet.origins=https://app.example"})
@ExtendWith(OutputCaptureExtension.class)
@EnabledOnOs(OS.LINUX)
@Isolated
class NoReadableSecretTest extends RealPort {

    private static final String JSON = "Content-Type: application/json";
    private static final String NEW_PASSWORD = "made-up-new-password-of-the-owner";
    private static final String OTHER_PASSWORD = "made-up-password-of-another-owner";
    private static final String WRONG_PASSWORD = "made-up-password-that-is-wrong";
    /** Not {@code test}: the addresses for tests stand in the way there. */
    private static final String MADE = "made-up";

    @Autowired
    private RequestMappingHandlerMapping requestMappingHandlerMapping;

    @TempDir
    private Path temp;

    /** What was typed, sent or made, and what came back apart from the two answers that hand out a secret. */
    private final List<String> secrets = new ArrayList<>(
            List.of(PASSWORD, NEW_PASSWORD, OTHER_PASSWORD, WRONG_PASSWORD));
    private final StringBuilder answers = new StringBuilder();
    private final ByteArrayOutputStream commands = new ByteArrayOutputStream();

    @AfterAll
    static void backToTheUsualLevel() {
        LoggingSystem.get(NoReadableSecretTest.class.getClassLoader()).setLogLevel(LoggingSystem.ROOT_LOGGER_NAME,
                LogLevel.INFO);
    }

    @Test
    void noSecretCanBeRead(CapturedOutput output) throws Exception {
        command(accessFile(), "new-password", NEW_PASSWORD, NEW_PASSWORD);
        var otherFile = temp.resolve("other-access.db");
        command(otherFile, "make-owner", "Robin Example", OTHER_PASSWORD, OTHER_PASSWORD);

        everyAddressWithGoodRequests();
        everyAddressWithBrokenRequests();

        var backup = temp.resolve("kiblet.gz");
        var made = new PackagedServer(temp).run(temp, Map.of(), "backup", database.toString(), backup.toString());
        assertEquals(0, made.code(), made.output());

        LoggerFactory.getLogger(NoReadableSecretTest.class).trace("the log is at TRACE");
        assertTrue(output.getAll().contains("the log is at TRACE"));
        var places = new LinkedHashMap<String, byte[]>();
        places.put("the log", bytes(output.getAll() + made.output()));
        places.put("the answers", bytes(answers.toString()));
        places.put("the commands", commands.toByteArray());
        for (var folder : List.of(database.getParent(), temp)) {
            try (var all = Files.list(folder)) {
                for (var file : all.filter(Files::isRegularFile).toList()) {
                    places.put(file.toString(), Files.readAllBytes(file));
                }
            }
        }
        places.put("the journal of the database", journal(database, "CREATE TABLE made_up (x)"));
        places.put("the journal of the access file", journal(accessFile(), "UPDATE sign_in SET app = app || 'x'",
                "UPDATE agent_key SET name = name || 'x'",
                "UPDATE owner SET name = name || 'x'"));
        var unpacked = unpacked(Files.readAllBytes(backup));
        places.put("the backup, unpacked", unpacked);
        assertEquals(List.of(), found(places, secrets));

        // The log and a backup hold nothing of the access file, also not in a form that is no secret.
        var stored = new ArrayList<>(List.of(HASH, access.owner().orElseThrow().passwordHash()));
        secrets.stream().filter(secret -> secret.startsWith("kiblet_"))
                .forEach(secret -> stored.add(Secrets.fingerprint(new Secret(secret)).value()));
        assertTrue(stored.size() > 3, "no sign-in or key to look for");
        access.signIns().forEach(signIn -> stored.add(signIn.fingerprint().value()));
        access.keys(new ProjectId(MADE)).forEach(key -> stored.add(key.fingerprint().value()));
        assertEquals(List.of(), found(Map.of("the backup", unpacked, "the log", places.get("the log")), stored));

        theSearchFindsWhatIsPlanted();
    }

    /** Spring Boot would switch it on by itself in a cloud, and trust every private network. */
    @Test
    void nobodyCanInventAnAddress() throws Exception {
        // The other test sets another password.
        access.newPassword(HASH, NOW);

        assertEquals("127.0.0.1", send("GET /owner/test/visitor", bearer(signIn()), "X-Forwarded-For: 192.0.2.7")
                .content());
    }

    private void theSearchFindsWhatIsPlanted() throws IOException {
        var secret = secrets.getLast();
        var zipped = new ByteArrayOutputStream();
        try (var out = new GZIPOutputStream(zipped)) {
            out.write(bytes("before " + secret + " after"));
        }
        for (var planted : List.of(bytes("a line with " + secret + " in it"),
                bytes("x " + Base64.getEncoder().encodeToString(bytes("a" + secret + "b")) + " y"),
                bytes("x " + Base64.getEncoder().encodeToString(bytes("ab" + secret)) + " y"),
                bytes(Base64.getUrlEncoder().encodeToString(bytes(secret))),
                unpacked(zipped.toByteArray()))) {
            assertFalse(found(Map.of("planted", planted), secrets).isEmpty(), new String(planted));
        }
    }

    private void everyAddressWithGoodRequests() throws IOException {
        var first = signIn(NEW_PASSWORD, "");
        var second = signIn(NEW_PASSWORD, ",\"earlier\":\"" + first.text() + "\"");
        var owner = bearer(second);
        assertOk(200, sendWith("{\"password\":\"" + NEW_PASSWORD + "\"}", "POST /owner/proof", owner, JSON));
        var list = assertOk(200, send("GET /owner/sign-ins", owner));
        assertOk(204, send("DELETE /owner/sign-ins/" + value(list.content(), "\"id\":\"([^\"]*)\",\"app\":\"App\","
                + "\"begin\":\"[^\"]*\",\"end\":\"[^\"]*\",\"current\":false"), owner));

        assertOk(200, send("GET /owner/projects", owner));
        assertOk(200, send("GET /owner/charters", owner));
        assertOk(201, sendWith("{\"id\":\"" + MADE + "\",\"name\":\"Made up\",\"kinds\":[]}", "POST /owner/projects",
                owner, JSON));
        var project = "/owner/projects/" + MADE;
        assertOk(200, sendWith("{\"name\":\"Made up\",\"kinds\":[\"code\"]}", "PUT " + project, owner, JSON));
        assertOk(204, send("PUT " + project + "/public", owner));
        assertOk(204, send("DELETE " + project + "/public", owner));

        var withdrawn = makeKey(owner);
        var key = makeKey(owner);
        var keys = assertOk(200, send("GET " + project + "/keys", owner));
        assertOk(204, send("DELETE " + project + "/keys/" + value(keys.content(), "\"id\":\"([^\"]*)\""), owner));
        // One of the two is withdrawn now. Which one does not matter.
        var statuses = List.of(send("GET /agents/" + MADE, bearer(withdrawn)).status(),
                send("GET /agents/" + MADE, bearer(key)).status());
        assertEquals(List.of(200, 401), statuses.stream().sorted().toList());
        assertOk(401, send("GET /agents/other", bearer(key)));
        assertOk(200, send("GET /actuator/health"));
    }

    /**
     * Each address of the server, so that a new one is looked at without a change here. No real one reads a form or
     * cookies, so three of the addresses for tests are with them.
     */
    private void everyAddressWithBrokenRequests() throws IOException {
        var signedIn = signIn(NEW_PASSWORD, "");
        var key = new Secret(secrets.get(secrets.size() - 2));
        var requests = requestMappingHandlerMapping.getHandlerMethods().entrySet().stream()
                .filter(mapping -> mapping.getValue().getBeanType().getNestHost() != TestAddresses.class)
                .flatMap(mapping -> mapping.getKey().getMethodsCondition().getMethods().stream()
                        .flatMap(method -> mapping.getKey().getPatternValues().stream()
                                .map(path -> method + " " + path.replace("{project}", MADE)
                                        .replaceAll("\\{\\w+}", UUID.randomUUID().toString()))))
                .sorted().collect(Collectors.toCollection(ArrayList::new));
        assertTrue(requests.size() >= 13, requests.toString());
        requests.addAll(List.of("POST /owner/test/content", "POST /owner/test/form", "GET /owner/test/cookies"));
        var content = "{\"password\":\"" + NEW_PASSWORD + "\",\"app\":\"App\",\"earlier\":\"" + signedIn.text()
                + "\",\"name\":\"" + key.text() + "\"";
        var form = "secret=" + NEW_PASSWORD + "&earlier=" + signedIn.text();
        var multipart = "--x\r\nContent-Disposition: form-data; name=\"password\"\r\n\r\n" + NEW_PASSWORD
                + "\r\n--x--";
        var basic = "Authorization: Basic " + Base64.getEncoder().encodeToString(bytes("owner:" + NEW_PASSWORD));
        for (var request : requests) {
            for (var asker : List.of(bearer(signedIn), bearer(key))) {
                answer(sendWith(content, request, asker, JSON));
                answer(sendWith("{\"password\":" + NEW_PASSWORD, request, asker, JSON));
                answer(sendWith("{\"number\":\"" + NEW_PASSWORD + "\"}", request, asker, JSON));
                answer(sendWith("[" + content + "}]", request, asker, JSON));
                answer(sendWith(content + ",\"end\":\"" + NEW_PASSWORD + "\",\"kinds\":\"" + key.text() + "\"}",
                        request, asker, JSON));
                answer(sendWith(form, request, asker, "Content-Type: application/x-www-form-urlencoded"));
                answer(sendWith(form + "%zz", request, asker, "Content-Type: application/x-www-form-urlencoded"));
                answer(sendWith(multipart, request, asker, "Content-Type: multipart/form-data; boundary=x"));
                answer(sendWith(content + " ".repeat(20_000) + "}", request, asker, JSON));
                answer(send(request, asker, "Accept: text/" + NEW_PASSWORD.charAt(0), "Cookie: a=" + NEW_PASSWORD
                        + "\"x"));
                answer(send(request, asker.replace(":", " :")));
                answer(send(request, asker + "\u0001"));
                answer(send(request, asker, asker));
                answer(send(request, asker, "Connection: Upgrade, HTTP2-Settings", "Upgrade: h2c",
                        "HTTP2-Settings: AAMAAABkAAQAAP__"));
                answer(send(request, asker, "Origin: https://other.example"));
            }
            answer(sendWith(content + "}", request, basic, JSON));
            answer(send(request.replaceFirst("^[A-Z]+", "PATCH"), bearer(signedIn)));
        }
        var wrong = "{\"password\":\"" + WRONG_PASSWORD + "\",\"app\":\"App\"}";
        assertOk(403, sendWith(wrong, "POST /owner/sign-ins", JSON));
        assertOk(403, sendWith(wrong, "POST /owner/sign-ins", JSON, "X-Forwarded-For: 192.0.2.7"));
        assertOk(403, sendWith(wrong.replace(WRONG_PASSWORD, PASSWORD), "POST /owner/sign-ins", JSON));
        assertOk(403, sendWith(wrong, "POST /owner/proof", bearer(signIn(NEW_PASSWORD, "")), JSON));
        answer(send("OPTIONS /owner/sign-ins", "Origin: https://app.example", "Access-Control-Request-Method: POST"));
    }

    private Secret signIn(String password, String more) throws IOException {
        return handedOut(sendWith("{\"password\":\"" + password + "\",\"app\":\"App\"" + more + "}",
                "POST /owner/sign-ins", JSON), "signIn");
    }

    private Secret makeKey(String owner) throws IOException {
        return handedOut(sendWith("{\"name\":\"Agent\",\"end\":\"" + NOW.plus(TWELVE_HOURS) + "\"}",
                "POST /owner/projects/" + MADE + "/keys", owner, JSON), "key");
    }

    /** The one answer in which a secret belongs. It is looked at with that value taken out. */
    private Secret handedOut(Received answer, String field) {
        assertEquals(201, answer.status(), answer.content());
        var secret = value(answer.content(), "\"" + field + "\":\"([^\"]*)\"");
        answers.append(answer.head()).append(answer.content().replace(secret, "")).append('\n');
        secrets.add(secret);
        return new Secret(secret);
    }

    private Received answer(Received answer) {
        answers.append(answer.head()).append(answer.content()).append('\n');
        return answer;
    }

    private Received assertOk(int status, Received answer) {
        assertEquals(status, answer(answer).status(), answer.content());
        return answer;
    }

    private static String value(String text, String pattern) {
        var found = Pattern.compile(pattern).matcher(text);
        assertTrue(found.find(), text);
        return found.group(1);
    }

    private void command(Path file, String name, String... typed) {
        var next = new ArrayDeque<>(List.of(typed));
        var person = new Terminal() {

            @Override
            public boolean isThere() {
                return true;
            }

            @Override
            public String ask(String question) {
                return next.remove();
            }

            @Override
            public Secret askHidden(String question) {
                return new Secret(next.remove());
            }
        };
        var out = new PrintStream(commands, true, StandardCharsets.UTF_8);
        var code = new Commands(person, () -> new UnixSystem().getUid(), new Passwords(4)).run(new String[] {name,
                "--kiblet.database=" + database, "--kiblet.access-file=" + file, "--logging.level.root=TRACE"}, out,
                out);
        assertEquals(0, code, commands.toString(StandardCharsets.UTF_8));
    }

    /** The journal of a change that is under way, which is then given up. */
    private static byte[] journal(Path file, String... changes) throws Exception {
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + file);
                var statement = connection.createStatement()) {
            statement.execute("BEGIN IMMEDIATE");
            for (var change : changes) {
                statement.executeUpdate(change);
            }
            var journal = Files.readAllBytes(file.resolveSibling(file.getFileName() + "-journal"));
            statement.execute("ROLLBACK");
            assertTrue(journal.length > 0);
            return journal;
        }
    }

    private static byte[] bytes(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }

    private static byte[] unpacked(byte[] zipped) throws IOException {
        try (var in = new GZIPInputStream(new ByteArrayInputStream(zipped))) {
            return in.readAllBytes();
        }
    }

    /**
     * Each secret with or without its prefix, as a form sends it, and as base64 wherever it starts inside a longer
     * text. Anywhere in a line or a file.
     */
    private static List<String> found(Map<String, byte[]> places, List<String> secrets) {
        var found = new ArrayList<String>();
        places.forEach((place, content) -> {
            // One char for each byte, so that bytes which are no text do no harm.
            var text = new String(content, StandardCharsets.ISO_8859_1);
            for (var secret : secrets) {
                // Each form once: the places are long. What has the secret with its prefix has it without, too.
                var bare = secret.replaceFirst("^kiblet_[a-z]+_", "");
                var forms = new HashSet<>(List.of(bare, URLEncoder.encode(bare, StandardCharsets.UTF_8)));
                for (var before = 0; before < 3; before++) {
                    var raw = bytes(" ".repeat(before) + secret);
                    for (var encoder : List.of(Base64.getEncoder(), Base64.getUrlEncoder())) {
                        // Without the chars that also depend on what is before and after.
                        forms.add(encoder.withoutPadding().encodeToString(
                                Arrays.copyOf(raw, raw.length / 3 * 3)).substring((before * 8 + 5) / 6));
                    }
                }
                if (forms.stream().anyMatch(text::contains)) {
                    found.add(place + ": " + secrets.indexOf(secret));
                }
            }
        });
        return found;
    }
}
