// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.source.git;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpsConfigurator;
import com.sun.net.httpserver.HttpsServer;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.zip.GZIPInputStream;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.transport.PacketLineOut;
import org.eclipse.jgit.transport.RefAdvertiser;
import org.eclipse.jgit.transport.UploadPack;

/** A git server over HTTPS on this computer. A test can put its own answers in place of the right ones. */
final class TestServer implements AutoCloseable {

    /** What was asked: path with query, the key's header, and the body. */
    record Request(String address, String authorization, String accepted, String body) {

        boolean isFetch() {
            return body.contains("command=fetch");
        }
    }

    /** Gives an answer, or false to have the right one given. */
    interface Answer {
        boolean give(HttpExchange exchange, Request request) throws Exception;
    }

    private static final Answer NONE = (exchange, request) -> false;

    private final HttpsServer server;
    private final ExecutorService threads = Executors.newVirtualThreadPerTaskExecutor();
    private final Repository repository;
    private final List<Request> requests = new CopyOnWriteArrayList<>();
    private volatile Answer answer = NONE;

    TestServer(Repository repository) throws IOException {
        this.repository = repository;
        server = HttpsServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.setHttpsConfigurator(new HttpsConfigurator(TestCertificate.context()));
        server.createContext("/", this::handle);
        server.setExecutor(threads);
        server.start();
    }

    String address() {
        return "https://localhost:" + server.getAddress().getPort() + "/team/rules.git";
    }

    void answer(Answer own) {
        answer = own;
    }

    void answerRight() {
        answer = NONE;
    }

    /** What was asked since the last call. */
    List<Request> takeRequests() {
        var taken = List.copyOf(requests);
        requests.clear();
        return taken;
    }

    /** Answers with this status and body, and with headers given as name, value, name, value. */
    static boolean send(HttpExchange exchange, int status, byte[] body, String... headers) throws IOException {
        for (var i = 0; i < headers.length; i += 2) {
            exchange.getResponseHeaders().add(headers[i], headers[i + 1]);
        }
        exchange.sendResponseHeaders(status, body.length == 0 ? -1 : body.length);
        exchange.getResponseBody().write(body);
        return true;
    }

    private void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            var headers = exchange.getRequestHeaders();
            var body = "gzip".equals(headers.getFirst("Content-Encoding"))
                    ? new GZIPInputStream(exchange.getRequestBody()).readAllBytes()
                    : exchange.getRequestBody().readAllBytes();
            var request = new Request(exchange.getRequestURI().toString(), headers.getFirst("Authorization"),
                    headers.getFirst("Accept-Encoding"), new String(body, StandardCharsets.ISO_8859_1));
            requests.add(request);
            if (!answer.give(exchange, request)) {
                send(exchange, 200, right(exchange, body), "Content-Type", type(exchange));
            }
        } catch (InterruptedException e) {
            // The server is closed.
        } catch (Exception e) {
            // Mostly the client, which is gone: many tests want that.
        }
    }

    static String type(HttpExchange exchange) {
        return "application/x-git-upload-pack-" + (isQuestion(exchange) ? "advertisement" : "result");
    }

    static boolean isQuestion(HttpExchange exchange) {
        return exchange.getRequestURI().getPath().endsWith("/info/refs");
    }

    /** The answer of JGit's own server. */
    byte[] right(HttpExchange exchange, byte[] body) throws IOException {
        var out = new ByteArrayOutputStream();
        var git = new UploadPack(repository);
        git.setBiDirectionalPipe(false);
        var protocol = exchange.getRequestHeaders().getFirst("Git-Protocol");
        if (protocol != null) {
            git.setExtraParameters(List.of(protocol));
        }
        if (isQuestion(exchange)) {
            var lines = new PacketLineOut(out);
            lines.writeString("# service=git-upload-pack\n");
            lines.end();
            git.sendAdvertisedRefs(new RefAdvertiser.PacketLineOutRefAdvertiser(lines));
        } else {
            git.upload(new ByteArrayInputStream(body), out, null);
        }
        return out.toByteArray();
    }

    @Override
    public void close() {
        server.stop(0);
        threads.shutdownNow();
    }
}
