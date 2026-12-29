// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server;

import static java.nio.charset.StandardCharsets.ISO_8859_1;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.sun.net.httpserver.HttpsConfigurator;
import com.sun.net.httpserver.HttpsServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.zip.GZIPInputStream;
import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;

/** The packaged server with sources, as a process of its own. */
@Execution(ExecutionMode.CONCURRENT)
class PackagedSourceTest {

    private static final String KEY = "made-up-key-4f81c0d2";
    private static final String PASSWORD = "test-password";

    @TempDir
    private Path temp;

    /** The walk of the quickstart: a local repository, a backup, and a change while the server is off. */
    @Test
    void anOperatorConnectsARepository() throws Exception {
        var folder = Files.createDirectory(temp.resolve("kiblet"));
        var repository = temp.resolve("team");
        Repositories.commit(repository, "0002.md", Repositories.record(2, "active", "Times are in UTC."));
        var first = Repositories.commit(repository, "0001.md",
                Repositories.record(1, "active", "Logs are plain text."));
        Files.writeString(folder.resolve("application.properties"), """
                kiblet.sources[0].name=team
                kiblet.sources[0].address=%s
                kiblet.sources[0].branch=main
                kiblet.sources[0].folder=docs/adr
                kiblet.sources[0].project=all
                """.formatted(repository));

        var output = run(folder, Map.of(), List.of(), log -> {
            awaitLine(log, "Source team: read revision " + first + ", 2 reports, 0 questions");
            var backup = new PackagedServer(temp).run(folder, Map.of(), "backup", "kiblet.db", "one.kiblet.gz");
            assertThat(backup.code()).as(backup.output()).isZero();
        });
        assertThat(output).doesNotContain("cannot be");

        var second = Repositories.commit(repository, "0001.md",
                Repositories.record(1, "superseded", "Logs are plain text."));
        run(folder, Map.of(), List.of(),
                log -> awaitLine(log, "Source team: read revision " + second + ", 0 reports, 1 questions"));
    }

    /** Beside it a second source, which shows that the size of a fetch is that of the setting. */
    @Test
    void theKeyIsInNoLogDatabaseOrBackup() throws Exception {
        var folder = Files.createDirectory(temp.resolve("kiblet"));
        var certificate = certificate();
        var sent = new CopyOnWriteArrayList<String>();
        var host = host(certificate, 401, sent);
        var large = host(certificate, 200, new CopyOnWriteArrayList<>());
        try {
            var environment = Map.of("JAVA_TOOL_OPTIONS", "-Djavax.net.ssl.trustStore=" + certificate
                    + " -Djavax.net.ssl.trustStorePassword=" + PASSWORD);
            var arguments = List.of("--debug", "--logging.level.root=trace",
                    "--logging.level.org.eclipse.jgit.transport.PacketLineIn=trace",
                    "--kiblet.sources[0].name=far",
                    "--kiblet.sources[0].address=https://localhost:" + host.getAddress().getPort() + "/team.git",
                    "--kiblet.sources[0].branch=main", "--kiblet.sources[0].folder=.",
                    "--kiblet.sources[0].project=all", "--kiblet.sources[0].key=" + KEY,
                    "--kiblet.source-fetch.size=1B", "--kiblet.sources[1].name=large",
                    "--kiblet.sources[1].address=https://localhost:" + large.getAddress().getPort() + "/team.git",
                    "--kiblet.sources[1].branch=main", "--kiblet.sources[1].folder=.",
                    "--kiblet.sources[1].project=all");

            var output = run(folder, environment, arguments, log -> {
                awaitLine(log, "Source far: cannot be read: REFUSED");
                awaitLine(log, "Source large: cannot be read: TOO_MUCH");
                var backup = new PackagedServer(temp).run(folder, Map.of(), "backup", "kiblet.db", "one.kiblet.gz");
                assertThat(backup.code()).as(backup.output()).isZero();
            });

            var header = Base64.getEncoder().encodeToString(("x-access-token:" + KEY).getBytes(UTF_8));
            // The host got it, so the search below looks for something that was there.
            assertThat(sent).contains("Basic " + header);
            var database = Files.readString(folder.resolve("kiblet.db"), ISO_8859_1);
            String backup;
            try (var packed = new GZIPInputStream(Files.newInputStream(folder.resolve("one.kiblet.gz")))) {
                backup = new String(packed.readAllBytes(), ISO_8859_1);
            }
            assertThat(database).contains("REFUSED");
            for (var text : List.of(output, database, backup)) {
                assertThat(text).doesNotContain(KEY, header,
                        Base64.getEncoder().encodeToString(KEY.getBytes(UTF_8)));
            }
        } finally {
            host.stop(0);
            large.stop(0);
        }
    }

    private interface Walk {
        void run(Path logs) throws Exception;
    }

    /** Runs the server while the walk reads its output, and gives all of it. */
    private String run(Path folder, Map<String, String> environment, List<String> arguments, Walk walk)
            throws Exception {
        var logs = Files.createTempDirectory(temp, "logs");
        return new PackagedServer(logs).whileRunning(folder, environment, arguments, port -> walk.run(logs));
    }

    private static void awaitLine(Path logs, String line) {
        // Not an assertion at each try: its message would hold the whole log every time.
        await().alias(line).atMost(Duration.ofSeconds(30)).until(() -> {
            try (var files = Files.list(logs)) {
                for (var file : files.filter(Files::isRegularFile).toList()) {
                    if (!new String(Files.readAllBytes(file), UTF_8).contains(line)) {
                        return false;
                    }
                }
            }
            return true;
        });
    }

    /** A key store with a certificate for localhost, which the server is told to trust. */
    private Path certificate() throws Exception {
        var file = temp.resolve("certificate.p12");
        var keytool = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "keytool").toString(),
                "-genkeypair", "-keystore", file.toString(), "-storetype", "PKCS12", "-storepass", PASSWORD,
                "-alias", "test", "-keyalg", "EC", "-dname", "CN=localhost", "-ext", "san=dns:localhost")
                .redirectErrorStream(true).start();
        var output = new String(keytool.getInputStream().readAllBytes(), UTF_8);
        assertThat(keytool.waitFor()).as(output).isZero();
        return file;
    }

    /** Answers every request with this status, and notes what was sent to prove who asks. */
    private static HttpsServer host(Path certificate, int status, List<String> sent) throws Exception {
        var store = KeyStore.getInstance(certificate.toFile(), PASSWORD.toCharArray());
        var keys = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        keys.init(store, PASSWORD.toCharArray());
        var tls = SSLContext.getInstance("TLS");
        tls.init(keys.getKeyManagers(), null, null);
        var server = HttpsServer.create(new InetSocketAddress(InetAddress.getByName("localhost"), 0), 0);
        server.setHttpsConfigurator(new HttpsConfigurator(tls));
        var posts = new AtomicInteger();
        server.createContext("/", exchange -> {
            var key = exchange.getRequestHeaders().getFirst("Authorization");
            if (key != null) {
                sent.add(key);
            }
            exchange.getRequestBody().readAllBytes();
            var post = exchange.getRequestMethod().equals("POST");
            // As much of git's protocol as leads to a fetch: what the server can do, then, asked first, its branch.
            var text = !post
                    ? packet("version 2\n") + packet("ls-refs\n") + packet("fetch=shallow\n") + "0000"
                    : posts.getAndIncrement() == 0 ? packet("1".repeat(40) + " refs/heads/main\n") + "0000"
                    : packet("packfile\n") + "0000";
            exchange.getResponseHeaders().add("Content-Type",
                    "application/x-git-upload-pack-" + (post ? "result" : "advertisement"));
            var body = text.getBytes(UTF_8);
            exchange.sendResponseHeaders(status, body.length);
            try (var answer = exchange.getResponseBody()) {
                answer.write(body);
            } catch (IOException e) {
                // The other side may be gone.
            }
        });
        server.start();
        return server;
    }

    private static String packet(String text) {
        return "%04x%s".formatted(text.length() + 4, text);
    }
}
