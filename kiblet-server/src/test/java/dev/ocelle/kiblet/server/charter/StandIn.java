// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.charter;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigInteger;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Stands in for the charter service, in what Kiblet uses of it. {@link CharterServiceContract} says what that is, and
 * runs against the released service too. A test can also let it fail in every way, and look at what it holds.
 */
public final class StandIn implements AutoCloseable {

    public static final String TOKEN = "made-up-token-0123456789";

    private static final String PACKS = "/api/v1/packs/";
    private static final String ACTIVATIONS = "/api/v1/activations/";
    private static final String REGISTRATIONS = "/api/v1/pack-registrations/";
    private static final Pattern VERSION = Pattern.compile("[vV]?(?:(\\d+)!)?(\\d+(?:\\.\\d+)*)([^+]*)(?:\\+.*)?");
    private static final int MOST_UNPACKED = 32 * 1024 * 1024;
    private static final JsonMapper JSON = JsonMapper.shared();

    /** @param headers by their names in small letters */
    public record Request(int number, String method, String path, Map<String, String> headers, byte[] body) {

        public String call() {
            return method + " " + path;
        }

        public String text() {
            return new String(body, StandardCharsets.UTF_8);
        }

        /** The files of an uploaded pack, by their paths. */
        public Map<String, String> unpacked() {
            return PackArchiveTest.unpack(body);
        }
    }

    /** @param files by path, with the name of the pack before it */
    public record Pack(String packId, String version, String state, Map<String, String> files) {

        String revision() {
            return StandIn.revision(packId + version + new TreeMap<>(files));
        }
    }

    public record Answer(int status, String body, Map<String, String> headers) {

        public static Answer of(int status, String body) {
            return new Answer(status, body, Map.of());
        }

        public static Answer problem(int status, String code) {
            return of(status, "{\"title\":\"Made up\",\"status\":" + status + ",\"code\":\"" + code + "\"}");
        }
    }

    /** One call, and what can be done with it. */
    public final class Call {

        public final Request request;
        private final HttpExchange exchange;

        private Call(Request request, HttpExchange exchange) {
            this.request = request;
            this.exchange = exchange;
        }

        /** Does what the service does. */
        public Answer real() {
            return StandIn.this.real(request);
        }

        public void send(Answer answer) throws IOException {
            var body = answer.status() == 204 ? new byte[0] : answer.body().getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            begin(answer, body.length == 0 ? -1 : body.length);
            if (body.length > 0) {
                exchange.getResponseBody().write(body);
            }
            exchange.close();
        }

        /** Sends its body, then a byte now and then, and never ends. */
        void drip(Answer answer) throws IOException, InterruptedException {
            begin(answer, 0);
            exchange.getResponseBody().write(answer.body().getBytes(StandardCharsets.UTF_8));
            while (!closed.await(5, TimeUnit.MILLISECONDS)) {
                exchange.getResponseBody().write(' ');
                exchange.getResponseBody().flush();
            }
        }

        private void begin(Answer answer, long length) throws IOException {
            answer.headers().forEach(exchange.getResponseHeaders()::set);
            // So that no call depends on the connection of another.
            exchange.getResponseHeaders().set("Connection", "close");
            exchange.sendResponseHeaders(answer.status(), length);
        }
    }

    /** What happens with a call. A connection without an answer is cut. */
    public interface Fault {

        /** The call never arrives. */
        Fault CUT = _ -> { };
        /** The service does it, and the answer is lost. */
        Fault LOST = Call::real;

        void handle(Call call) throws IOException, InterruptedException;

        static Fault answers(Answer answer) {
            return call -> call.send(answer);
        }

        /** Before the service does the call, something else happens there. */
        static Fault after(Runnable first) {
            return call -> {
                first.run();
                call.send(call.real());
            };
        }
    }

    private record Planned(int[] times, Predicate<Request> which, Fault fault) {}

    private record Upload(String name, Request request, String[] end) {}

    private final HttpServer server;
    private final ExecutorService threads = Executors.newVirtualThreadPerTaskExecutor();
    private final CountDownLatch closed = new CountDownLatch(1);
    private final List<Planned> plans = new CopyOnWriteArrayList<>();
    private final List<Request> requests = new CopyOnWriteArrayList<>();
    private final Map<String, Pack> packs = new TreeMap<>();
    private final Map<String, JsonNode> activations = new TreeMap<>();
    /** The content of each number that a pack ever had. */
    private final Map<String, String> history = new HashMap<>();
    private final Map<String, Upload> uploads = new HashMap<>();
    private final List<Upload> held = new ArrayList<>();
    private int calls;
    private boolean isHolding;
    private boolean isLying;
    private String version = "0.3.0";
    private String token = TOKEN;

    private StandIn() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.setExecutor(threads);
        server.createContext("/", this::handle);
        server.start();
    }

    public static StandIn start() {
        try {
            return new StandIn();
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    public URI address() {
        return URI.create("http://127.0.0.1:" + server.getAddress().getPort());
    }

    @Override
    public void close() {
        closed.countDown();
        server.stop(0);
        threads.shutdownNow();
    }

    // Failures

    public void fault(Predicate<Request> which, Fault fault) {
        fault(Integer.MAX_VALUE, which, fault);
    }

    /** The first calls of this kind. */
    public void fault(int times, Predicate<Request> which, Fault fault) {
        plans.add(new Planned(new int[] {times}, which, fault));
    }

    /**
     * The {@code number}-th call from now on, from 1. Java asks a second time by itself when a {@code GET} got nothing,
     * so this holds for the same question behind it too.
     */
    public synchronized void faultAt(int number, Fault fault) {
        var at = calls + number;
        var isWithoutAnswer = fault == Fault.CUT || fault == Fault.LOST;
        fault(request -> request.number() == at || isWithoutAnswer && request.number() == at + 1
                && request.method().equals("GET") && requests.get(at - 1).call().equals(request.call()), fault);
    }

    /** Never answers. */
    public Fault hangs() {
        return _ -> closed.await();
    }

    /** Answers right, but a byte now and then after it, and never ends. */
    public Fault drips() {
        return call -> call.drip(call.real());
    }

    /** All calls are done again as the service does them. */
    public synchronized void heal() {
        plans.clear();
        isHolding = false;
        isLying = false;
    }

    /** Uploads are accepted and wait until {@link #release}, which may never come. */
    public synchronized void hold() {
        isHolding = true;
    }

    public synchronized void release() {
        isHolding = false;
        held.forEach(this::store);
        held.clear();
    }

    /** Uploads are said to have succeeded, and nothing is stored. */
    public synchronized void lie() {
        isLying = true;
    }

    public synchronized void version(String now) {
        version = now;
    }

    public synchronized void token(String now) {
        token = now;
    }

    // What it got and what it holds

    public List<Request> requests() {
        return List.copyOf(requests);
    }

    public synchronized Map<String, Pack> packs() {
        return Map.copyOf(packs);
    }

    /** The document of each. */
    public synchronized Map<String, String> activations() {
        var all = new TreeMap<String, String>();
        activations.forEach((name, config) -> all.put(name, config.toString()));
        return all;
    }

    /** As by hand; {@code null} removes it. */
    public synchronized void pack(String name, Pack pack) {
        packs.remove(name);
        if (pack != null) {
            packs.put(name, pack);
        }
    }

    /** As by hand; {@code null} removes it. */
    public synchronized void activation(String name, String config) {
        activations.remove(name);
        if (config != null) {
            activations.put(name, JSON.readTree(config));
        }
    }

    // The service

    private void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            var head = new Request(0, exchange.getRequestMethod(), exchange.getRequestURI().toString(),
                    headers(exchange), new byte[0]);
            // The service too can answer before it has read a long body.
            var isEarly = head.headers().containsKey("content-length") && plans.stream().anyMatch(plan ->
                    plan.times()[0] > 0 && plan.fault() instanceof Early && plan.which().test(head));
            var body = isEarly ? new byte[0] : exchange.getRequestBody().readAllBytes();
            Request request;
            synchronized (this) {
                request = new Request(++calls, head.method(), head.path(), head.headers(), body);
                requests.add(request);
            }
            planned(request).orElse(call -> call.send(call.real())).handle(new Call(request, exchange));
        } catch (InterruptedException _) {
            Thread.currentThread().interrupt();
        }
    }

    /** Answers before it reads the body. */
    public record Early(Answer answer) implements Fault {

        @Override
        public void handle(Call call) throws IOException {
            call.send(answer);
        }
    }

    private static Map<String, String> headers(HttpExchange exchange) {
        var headers = new TreeMap<String, String>();
        exchange.getRequestHeaders().forEach((name, values) ->
                headers.put(name.toLowerCase(Locale.ROOT), String.join(", ", values)));
        return headers;
    }

    private synchronized Optional<Fault> planned(Request request) {
        for (var plan : plans) {
            if (plan.times()[0] > 0 && plan.which().test(request)) {
                plan.times()[0]--;
                return Optional.of(plan.fault());
            }
        }
        return Optional.empty();
    }

    private synchronized Answer real(Request request) {
        if (!("Bearer " + token).equals(request.headers().get("authorization"))) {
            return Answer.of(401, "{\"title\":\"Unauthorized\",\"status\":401}");
        }
        var path = request.path();
        var last = path.substring(path.lastIndexOf('/') + 1);
        if (path.equals("/api/v1/info")) {
            return Answer.of(200, "{\"contractVersion\":\"1\",\"serviceVersion\":\"" + version + "\"}");
        } else if (path.startsWith(REGISTRATIONS)) {
            return registration(last);
        } else if (path.startsWith(ACTIVATIONS)) {
            return activation(last, request);
        } else if (path.contains("/artifacts/directive/")) {
            return edit(path.substring(PACKS.length(), path.indexOf("/artifacts/")), last, request);
        } else if (path.startsWith(PACKS)) {
            return pack(last, request);
        }
        return Answer.of(404, "{\"status\":404}");
    }

    private Answer pack(String name, Request request) {
        var stored = packs.get(name);
        if (request.method().equals("PUT")) {
            return stale(request, stored == null ? null : stored.revision()).orElseGet(() -> accept(name, request));
        } else if (stored == null) {
            return Answer.problem(404, "pack_not_found");
        } else if (request.method().equals("DELETE")) {
            if (activations.values().stream().anyMatch(config -> named(config).anyMatch(name::equals))) {
                return Answer.problem(409, "pack_has_dependents");
            }
            packs.remove(name);
            return Answer.of(204, "");
        }
        return with(stored.revision(), "{\"packId\":\"%s\",\"descriptorPackId\":\"%s\",\"name\":\"%s\",\"version\":%s,"
                .formatted(name, stored.packId(), name, JSON.writeValueAsString(stored.version()))
                + "\"revision\":\"%s\",\"registrationState\":\"%s\"}".formatted(stored.revision(), stored.state()));
    }

    private Answer accept(String name, Request request) {
        var id = "01STANDJN" + "%017d".formatted(uploads.size());
        var upload = new Upload(name, request, new String[] {"\"state\":\"pending\""});
        uploads.put(id, upload);
        if (isHolding) {
            held.add(upload);
        } else {
            store(upload);
        }
        return new Answer(202, status(id, "\"state\":\"pending\""), Map.of("Location", REGISTRATIONS + id));
    }

    private Answer registration(String id) {
        var upload = uploads.get(id);
        return upload == null ? Answer.problem(404, "registration_not_found")
                : Answer.of(200, status(id, upload.end()[0]));
    }

    private static String status(String id, String end) {
        return "{\"registrationId\":\"" + id + "\"," + end + "}";
    }

    private void store(Upload upload) {
        var refused = isLying ? null : refusal(upload);
        upload.end()[0] = refused == null ? "\"state\":\"succeeded\"" : "\"state\":\"refused\",\"problem\":" + refused;
    }

    /** In the order of the service: the identifier and a used number before the condition. */
    private String refusal(Upload upload) {
        var name = upload.name();
        var stored = packs.get(name);
        var files = PackArchiveTest.unpack(upload.request().body());
        if (files.values().stream().mapToLong(String::length).sum() > MOST_UNPACKED) {
            return "{\"status\":422,\"code\":\"validation_failed\",\"violations\":[{\"code\":\"expanded_too_large\"}]}";
        }
        var descriptor = JSON.readTree(files.get(name + "/pack.yaml"));
        var pack = new Pack(descriptor.get("pack_id").stringValue(), descriptor.get("pack_version").stringValue(),
                "registered", files);
        if (stored != null && !stored.packId().equals(pack.packId())) {
            return Answer.problem(422, "validation_failed").body();
        }
        if (packs.entrySet().stream().anyMatch(other -> !other.getKey().equals(name)
                && other.getValue().packId().equals(pack.packId()))) {
            return Answer.problem(409, "registration_conflict").body();
        }
        var number = name + " " + pack.version().split("\\+")[0];
        if (stored != null && stored.revision().equals(pack.revision())) {
            return null;
        }
        if (!history.getOrDefault(number, pack.revision()).equals(pack.revision())) {
            return Answer.problem(409, "pack_version_conflict").body();
        }
        var stale = stale(upload.request(), stored == null ? null : stored.revision());
        if (stale.isPresent()) {
            return stale.get().body();
        }
        if (stored != null && !isHigher(pack.version(), stored.version())) {
            return Answer.problem(409, "pack_version_conflict").body();
        }
        if (packs.values().stream().anyMatch(other -> isLeftBy(pack, other))) {
            return Answer.problem(422, "pack_dependency_out_of_range").body();
        }
        packs.put(name, pack);
        history.put(number, pack.revision());
        return null;
    }

    /** Knows only ranges of the form {@code ==1.5}. */
    private static boolean isLeftBy(Pack pack, Pack other) {
        return other.files().entrySet().stream().filter(file -> file.getKey().endsWith("/pack.yaml"))
                .flatMap(file -> JSON.readTree(file.getValue()).path("depends_on").valueStream())
                .anyMatch(needed -> needed.get("pack_id").stringValue().equals(pack.packId())
                        && !needed.get("range").stringValue().equals("==" + pack.version().split("\\+")[0]));
    }

    private static boolean isHigher(String version, String than) {
        var one = VERSION.matcher(version.strip());
        var other = VERSION.matcher(than.strip());
        if (!one.matches() || !other.matches()) {
            throw new IllegalArgumentException(version + " or " + than);
        }
        var parts = parts(one);
        var others = parts(other);
        for (var at = 0; at < Math.max(parts.size(), others.size()); at++) {
            var order = (at < parts.size() ? parts.get(at) : BigInteger.ZERO)
                    .compareTo(at < others.size() ? others.get(at) : BigInteger.ZERO);
            if (order != 0) {
                return order > 0;
            }
        }
        return one.group(3).isEmpty() && !other.group(3).isEmpty();
    }

    private static List<BigInteger> parts(Matcher version) {
        return Stream.concat(Stream.of(Objects.requireNonNullElse(version.group(1), "0")),
                Stream.of(version.group(2).split("\\."))).map(BigInteger::new).toList();
    }

    private Answer edit(String name, String id, Request request) {
        var stored = packs.get(name);
        var files = new TreeMap<>(stored.files());
        files.put(name + "/directives/" + id + ".directive.yaml", request.text());
        packs.put(name, new Pack(stored.packId(), stored.version(), "modified", files));
        return Answer.of(201, "{}");
    }

    private Answer activation(String name, Request request) {
        var stored = activations.get(name);
        var revision = stored == null ? null : revision(stored.toString());
        if (request.method().equals("PUT")) {
            var stale = stale(request, revision);
            if (stale.isPresent()) {
                return stale.get();
            }
            var config = JSON.readTree(request.body());
            if (!packs.keySet().containsAll(named(config).toList())) {
                return Answer.problem(422, "activation_invalid");
            }
            activations.put(name, config);
            return activation(stored == null ? 201 : 200, name, config);
        } else if (stored == null) {
            return Answer.problem(404, "activation_not_found");
        } else if (request.method().equals("DELETE")) {
            activations.remove(name);
            return Answer.of(204, "");
        }
        return packs.keySet().containsAll(named(stored).toList()) ? activation(200, name, stored)
                : Answer.problem(500, "pack_unreadable");
    }

    private Answer activation(int status, String name, JsonNode config) {
        var revision = revision(config.toString());
        // The tag of a read is another one, and changes with the packs.
        var tag = revision(revision + named(config).map(pack -> packs.get(pack).revision()).toList());
        return new Answer(status, "{\"activationId\":\"" + name + "\",\"revision\":\"" + revision + "\",\"config\":"
                + config + "}", Map.of("ETag", '"' + (status == 200 ? tag : revision) + '"'));
    }

    private static Stream<String> named(JsonNode config) {
        return config.path("packs").valueStream().map(pack -> pack.path("packId").stringValue(""));
    }

    /** @param revision of what is stored; null if nothing is */
    private static Optional<Answer> stale(Request request, String revision) {
        var match = request.headers().get("if-match");
        var isStale = match == null ? request.headers().containsKey("if-none-match") && revision != null
                : revision == null || !match.equals("*") && !match.equals('"' + revision + '"');
        // It has no code.
        return isStale ? Optional.of(Answer.of(412, "{\"title\":\"Precondition Failed\",\"status\":412}"))
                : Optional.empty();
    }

    private static Answer with(String revision, String body) {
        return new Answer(200, body, Map.of("ETag", '"' + revision + '"'));
    }

    static String revision(String content) {
        return "sha256:" + HexFormat.of().formatHex(
                PackVersion.sha256().digest(content.getBytes(StandardCharsets.UTF_8)));
    }
}
