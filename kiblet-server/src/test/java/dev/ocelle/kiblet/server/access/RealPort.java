// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.access;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.boot.test.context.SpringBootTest.WebEnvironment.RANDOM_PORT;

import com.sun.management.HotSpotDiagnosticMXBean;
import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.Kiblet;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.access.AccessStore;
import dev.ocelle.kiblet.core.access.AgentKey;
import dev.ocelle.kiblet.core.access.OwnerAccount;
import dev.ocelle.kiblet.core.access.SignIn;
import dev.ocelle.kiblet.server.access.TestAddresses.TestClock;
import dev.ocelle.kiblet.store.tests.Keys;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.management.ManagementFactory;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * A server for tests with {@link TestAddresses}, reached with plain text over a real port. Tests with the same
 * settings share one server, so each test makes the sign-ins and keys that it needs.
 */
@SpringBootTest(webEnvironment = RANDOM_PORT, properties = "server.address=127.0.0.1")
@Import(TestAddresses.class)
public abstract class RealPort {

    protected static final String PASSWORD = "made-up password of the owner";
    protected static final String HASH = new Passwords(4).hash(new Secret(PASSWORD));
    protected static final Instant NOW = TestClock.START;
    protected static final Duration TWELVE_HOURS = Duration.ofHours(12);
    protected static final ProjectId PROJECT = new ProjectId("test");

    private static final Pattern CODE = Pattern.compile("\"code\":\"([^\"]*)\"");
    private static final Pattern LENGTH = Pattern.compile("(?i)\r\nContent-Length: (\\d+)\r\n");

    /** The whole answer as it came, without the date. */
    public record Received(String head, String content) {

        public int status() {
            return Integer.parseInt(head.split(" ")[1]);
        }

        /** Null if it is not there. */
        public String header(String name) {
            return head.lines().filter(line -> line.regionMatches(true, 0, name + ": ", 0, name.length() + 2))
                    .map(line -> line.substring(name.length() + 2)).reduce((one, two) -> one + "|" + two).orElse(null);
        }
    }

    /** What happens while a request waits. */
    protected interface Change {
        void run() throws Exception;
    }

    @Value("${local.server.port}")
    protected int port;
    @Value("${kiblet.database}")
    protected Path database;
    @Autowired
    protected AccessStore access;
    @Autowired
    protected Kiblet kiblet;
    @Autowired
    protected TestClock clock;

    @DynamicPropertySource
    static void files(DynamicPropertyRegistry registry) throws IOException {
        // Not a @TempDir: the server outlives the test class. Gradle has the folder in its build folder.
        var folder = Files.createTempDirectory("server");
        registry.add("kiblet.database", () -> folder.resolve("kiblet.db").toString());
        registry.add("kiblet.access-file", () -> folder.resolve("access.db").toString());
    }

    protected Path accessFile() {
        return database.resolveSibling("access.db");
    }

    @BeforeEach
    void ownerAndProject() {
        clock.set(NOW);
        access.makeOwner(new OwnerAccount("Test Owner", HASH, NOW));
        var desk = kiblet.forOwner(new Identity("Test Owner", Identity.Kind.PERSON));
        if (desk.projects().isEmpty()) {
            desk.makeProject(PROJECT, "Test project", Set.of());
            desk.makeProject(new ProjectId("other"), "Other project", Set.of());
        }
    }

    protected Secret signIn(Instant end, Optional<Instant> provenAt) {
        var secret = Secrets.newSignIn();
        access.addSignIn(new SignIn(UUID.randomUUID(), Secrets.fingerprint(secret), "Test app", end.minus(TWELVE_HOURS),
                end, provenAt), HASH);
        return secret;
    }

    protected Secret signIn() {
        return signIn(NOW.plus(TWELVE_HOURS), Optional.empty());
    }

    protected Secret key(String project, Instant end, Optional<Instant> withdrawnAt) {
        var secret = Secrets.newKey();
        Keys.add(access, new AgentKey(UUID.randomUUID(), Secrets.fingerprint(secret), new ProjectId(project),
                "Test key", NOW.minus(TWELVE_HOURS), end, withdrawnAt));
        return secret;
    }

    protected Secret key(String project) {
        return key(project, NOW.plus(TWELVE_HOURS), Optional.empty());
    }

    protected static String bearer(Secret secret) {
        return "Authorization: Bearer " + secret.text();
    }

    protected static String codeOf(Received answer) {
        var code = CODE.matcher(answer.content());
        return code.find() ? code.group(1) : answer.content();
    }

    /** @param request method and address, for example {@code GET /owner/projects} */
    protected Received send(String request, String... headers) throws IOException {
        return sendWith("", request, headers);
    }

    protected Received sendWith(String content, String request, String... headers) throws IOException {
        return sendRaw(text(content, request, headers));
    }

    private String text(String content, String request, String... headers) {
        var bytes = content.getBytes(StandardCharsets.UTF_8);
        var all = new StringBuilder(request + " HTTP/1.1\r\nHost: 127.0.0.1:" + port + "\r\n");
        for (var header : headers) {
            all.append(header).append("\r\n");
        }
        if (bytes.length > 0) {
            all.append("Content-Length: ").append(bytes.length).append("\r\n");
        }
        return all + "\r\n" + new String(bytes, StandardCharsets.ISO_8859_1);
    }

    /**
     * Sends a request of the owner while something else holds the store, as the reading of a source does for seconds.
     *
     * @param change runs while the request waits; then the store is let go
     */
    protected Received whileTheStoreIsHeld(String request, String content, Secret secret, Change change)
            throws Exception {
        // Other tests come in too.
        TestAddresses.ENTERED.drainPermits();
        try (var other = DriverManager.getConnection("jdbc:sqlite:" + database);
                var holding = other.createStatement()) {
            holding.execute("BEGIN EXCLUSIVE");
            try (var socket = begin(text(content, request, "Content-Type: application/json", bearer(secret)))) {
                assertTrue(TestAddresses.ENTERED.tryAcquire(1, TimeUnit.MINUTES), "it did not come in");
                until(() -> ownersWaitingForTheStore() > 0, "the request did not get to the store");
                change.run();
                holding.execute("ROLLBACK");
                return receive(socket, false);
            }
        }
    }

    /** Sends two requests while something else holds the store, so that both are there at once. Either may win. */
    protected List<Received> atOnce(String request, String content, String other, String otherContent, Secret secret)
            throws Exception {
        var second = new AtomicReference<Socket>();
        try {
            var first = whileTheStoreIsHeld(request, content, secret, () -> {
                second.set(begin(text(otherContent, other, "Content-Type: application/json", bearer(secret))));
                until(() -> ownersWaitingForTheStore() == 2, "the second request did not get to the store");
            });
            return List.of(first, receive(second.get(), false));
        } finally {
            if (second.get() != null) {
                second.get().close();
            }
        }
    }

    /** Sends everything but the last byte of the content, and that one after the change. */
    protected Received whileTheLastByteIsHeld(String request, String content, Secret secret, Change change)
            throws Exception {
        TestAddresses.READING.drainPermits();
        var all = text(content, request, "Content-Type: application/json", bearer(secret));
        try (var socket = begin(all.substring(0, all.length() - 1))) {
            assertTrue(TestAddresses.READING.tryAcquire(1, TimeUnit.MINUTES), "it is not read");
            change.run();
            socket.getOutputStream().write(all.charAt(all.length() - 1));
            return receive(socket, false);
        }
    }

    /** By a dump, because the thread of a request is a virtual one, and the other ways to its stack leave those out. */
    private static long ownersWaitingForTheStore() throws IOException {
        var folder = Files.createTempDirectory("threads");
        var dump = folder.resolve("dump.txt");
        ManagementFactory.getPlatformMXBean(HotSpotDiagnosticMXBean.class).dumpThreads(dump.toString(),
                HotSpotDiagnosticMXBean.ThreadDumpFormat.TEXT_PLAIN);
        var threads = Files.readString(dump).split("\\R\\R");
        Files.delete(dump);
        Files.delete(folder);
        return Stream.of(threads)
                .filter(stack -> stack.contains("OwnerDesk.") && stack.contains("SqliteStore.")).count();
    }

    protected static void until(Callable<Boolean> condition, String failure) throws Exception {
        var end = System.nanoTime() + TimeUnit.MINUTES.toNanos(1);
        while (!condition.call()) {
            assertTrue(System.nanoTime() < end, failure);
            Thread.onSpinWait();
        }
    }

    /** Sends each character as one byte, and reads one answer. */
    protected Received sendRaw(String text) throws IOException {
        try (var socket = begin(text)) {
            return receive(socket, text.startsWith("HEAD "));
        }
    }

    /** Sends the text, and leaves the connection open for the rest of the request. */
    protected Socket begin(String text) throws IOException {
        var socket = new Socket(Proxy.NO_PROXY);
        socket.connect(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), port), 5_000);
        socket.setSoTimeout(60_000);
        socket.getOutputStream().write(text.getBytes(StandardCharsets.ISO_8859_1));
        return socket;
    }

    protected static Received receive(Socket socket, boolean isHead) throws IOException {
        var in = socket.getInputStream();
        var head = new ByteArrayOutputStream();
        while (!head.toString(StandardCharsets.ISO_8859_1).endsWith("\r\n\r\n")) {
            var next = in.read();
            if (next < 0) {
                throw new IOException("no whole answer: " + head);
            }
            head.write(next);
        }
        var shown = head.toString(StandardCharsets.ISO_8859_1);
        return new Received(shown.replaceFirst("\r\nDate: [^\r]*", ""), isHead ? "" : content(in, shown));
    }

    private static String content(InputStream in, String head) throws IOException {
        var length = LENGTH.matcher(head);
        if (length.find()) {
            return new String(in.readNBytes(Integer.parseInt(length.group(1))), StandardCharsets.UTF_8);
        }
        // A character can lie across two chunks.
        var all = new ByteArrayOutputStream();
        if (head.contains("Transfer-Encoding: chunked")) {
            for (var size = Integer.parseInt(line(in), 16); size > 0; size = Integer.parseInt(line(in), 16)) {
                all.write(in.readNBytes(size));
                line(in);
            }
        }
        return all.toString(StandardCharsets.UTF_8);
    }

    private static String line(InputStream in) throws IOException {
        var line = new StringBuilder();
        for (var next = in.read(); next != '\n'; next = in.read()) {
            line.append((char) next);
        }
        return line.toString().strip();
    }
}
