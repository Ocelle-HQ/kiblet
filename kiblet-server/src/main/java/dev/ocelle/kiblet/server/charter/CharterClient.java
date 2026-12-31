// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.charter;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.ProtocolException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Flow;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.MissingNode;

/**
 * Asks the charter service. Only this class sees its address and the token, so the token goes nowhere else: no
 * redirect is followed, and an answer can name no address. The limits and what it throws are in the contract
 * {@code kitty-specs/kiblet-charter-01MB4SAF/contracts/publication.md}.
 */
final class CharterClient {

    private static final int MOST_IN_ANSWER = 1024 * 1024;
    private static final Pattern ONE_LINE = Pattern.compile("([!-~]+)(?:\r?\n)?");

    private final String address;
    private final Path tokenFile;
    private final CharterLimits limits;

    CharterClient(URI address, Path tokenFile, CharterLimits limits) {
        var end = address.toString();
        while (end.endsWith("/")) {
            end = end.substring(0, end.length() - 1);
        }
        this.address = end;
        this.tokenFile = tokenFile;
        this.limits = limits;
    }

    /** Nothing but a reason: the text or cause of an exception of Java can hold the token. */
    static final class Failed extends Exception {

        private static final long serialVersionUID = 1L;

        final CharterReason reason;
        /** The first time in a publication this is no failure, and it reads everything once more. */
        final boolean isWorthAnotherLook;

        Failed(CharterReason reason) {
            this(reason, false);
        }

        Failed(CharterReason reason, boolean isWorthAnotherLook) {
            super(reason.word());
            this.reason = reason;
            this.isWorthAnotherLook = isWorthAnotherLook;
        }
    }

    /**
     * @param body {@code MissingNode} if it is not JSON or too long
     * @param location as it was sent, so not to be called
     */
    record Answer(int status, JsonNode body, Optional<String> location) {}

    /** Reads the token and starts the time. Each publication has its own: too little memory can end one. */
    Calls begin() throws Failed {
        return new Calls(token());
    }

    private String token() throws Failed {
        // A pipe would be read until somebody writes into it. A link is followed, so a mounted secret is read.
        if (!Files.isRegularFile(tokenFile)) {
            throw new Failed(CharterReason.TOKEN_FILE);
        }
        try {
            var line = ONE_LINE.matcher(Files.readString(tokenFile, StandardCharsets.ISO_8859_1));
            if (line.matches()) {
                return line.group(1);
            }
        } catch (IOException _) {
            // The same for the owner as a file with something else in it.
        }
        throw new Failed(CharterReason.TOKEN_FILE);
    }

    static boolean isOutOfMemory(Throwable failure) {
        return Stream.iterate(failure, Objects::nonNull, Throwable::getCause)
                .anyMatch(OutOfMemoryError.class::isInstance);
    }

    /** The calls of one publication. */
    final class Calls implements AutoCloseable {

        private final String token;
        private final long start = System.nanoTime();
        private final HttpClient http;

        private Calls(String token) {
            this.token = token;
            var builder = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1)
                    .followRedirects(HttpClient.Redirect.NEVER).connectTimeout(limits.connect());
            // Over https the proxy of Java sees nothing; over http it would see the token.
            if (!"https".equalsIgnoreCase(URI.create(address).getScheme())) {
                builder.proxy(HttpClient.Builder.NO_PROXY);
            }
            http = builder.build();
        }

        Answer get(String path) throws Failed, InterruptedException {
            return send(HttpRequest.newBuilder(URI.create(address + path)));
        }

        /** @param revision what it replaces, or empty if there must be nothing yet */
        Answer put(String path, String type, byte[] body, Optional<String> revision)
                throws Failed, InterruptedException {
            return send(HttpRequest.newBuilder(URI.create(address + path)).PUT(BodyPublishers.ofByteArray(body))
                    .header("Content-Type", type)
                    .header(revision.isPresent() ? "If-Match" : "If-None-Match",
                            revision.map(one -> '"' + one + '"').orElse("*")));
        }

        /** Waits, but not longer than the publication may take. */
        void pause(Duration wait) throws InterruptedException {
            Thread.sleep(shorter(wait, left()));
        }

        private Duration left() {
            return limits.publication().minusNanos(System.nanoTime() - start);
        }

        private Answer send(HttpRequest.Builder request) throws Failed, InterruptedException {
            var wait = shorter(limits.answer(), left());
            if (!wait.isPositive()) {
                throw new Failed(CharterReason.TOO_SLOW);
            }
            var call = http.sendAsync(request.header("Authorization", "Bearer " + token).build(), _ -> new Whole());
            try {
                // The time limit of a request of Java ends with the headers.
                var answer = call.get(wait.toNanos(), TimeUnit.NANOSECONDS);
                return new Answer(answer.statusCode(), json(answer.body()), answer.headers().firstValue("Location"));
            } catch (TimeoutException _) {
                throw new Failed(CharterReason.TOO_SLOW);
            } catch (ExecutionException e) {
                if (isOutOfMemory(e)) {
                    throw new Failed(CharterReason.TOO_LARGE);
                }
                throw new Failed(switch (e.getCause()) {
                    case ProtocolException _ -> CharterReason.BAD_ANSWER;
                    case IOException _ -> CharterReason.UNREACHABLE;
                    case null, default -> CharterReason.OTHER;
                });
            } finally {
                call.cancel(true);
            }
        }

        /** Waits for nothing, as {@code close()} of Java would. */
        @Override
        public void close() {
            http.shutdownNow();
        }
    }

    private static Duration shorter(Duration one, Duration other) {
        return one.compareTo(other) < 0 ? one : other;
    }

    /** @param body null if a proxy refused to connect to the service */
    private static JsonNode json(byte[] body) {
        try {
            return body == null ? MissingNode.getInstance() : JsonMapper.shared().readTree(body);
        } catch (JacksonException _) {
            return MissingNode.getInstance();
        }
    }

    /** The whole body of an answer, or nothing if it is too long. */
    private static final class Whole implements HttpResponse.BodySubscriber<byte[]> {

        private final CompletableFuture<byte[]> body = new CompletableFuture<>();
        private final ByteArrayOutputStream read = new ByteArrayOutputStream();
        private Flow.Subscription source;

        @Override
        public CompletionStage<byte[]> getBody() {
            return body;
        }

        @Override
        public void onSubscribe(Flow.Subscription subscription) {
            source = subscription;
            source.request(Long.MAX_VALUE);
        }

        @Override
        public void onNext(List<ByteBuffer> parts) {
            for (var part : parts) {
                if (read.size() + part.remaining() > MOST_IN_ANSWER) {
                    source.cancel();
                    body.complete(new byte[0]);
                    return;
                }
                var bytes = new byte[part.remaining()];
                part.get(bytes);
                read.writeBytes(bytes);
            }
        }

        @Override
        public void onError(Throwable failure) {
            body.completeExceptionally(failure);
        }

        @Override
        public void onComplete() {
            body.complete(read.toByteArray());
        }
    }
}
