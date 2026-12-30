// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.agents;

import dev.ocelle.kiblet.core.ProjectDesk;
import dev.ocelle.kiblet.server.access.LongText;
import io.modelcontextprotocol.common.McpTransportContext;
import io.modelcontextprotocol.json.McpJsonMapper;
import io.modelcontextprotocol.json.jackson3.JacksonMcpJsonMapper;
import io.modelcontextprotocol.server.McpStatelessServerHandler;
import io.modelcontextprotocol.spec.McpSchema;
import io.modelcontextprotocol.spec.McpSchema.JSONRPCMessage;
import io.modelcontextprotocol.spec.McpSchema.JSONRPCNotification;
import io.modelcontextprotocol.spec.McpSchema.JSONRPCRequest;
import io.modelcontextprotocol.spec.McpSchema.JSONRPCResponse;
import io.modelcontextprotocol.spec.McpStatelessServerTransport;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import reactor.core.publisher.Mono;
import tools.jackson.core.StreamReadConstraints;
import tools.jackson.core.json.JsonFactory;
import tools.jackson.databind.json.JsonMapper;

/** Between one request and the MCP library: one JSON message in, at most one out. */
final class Transport implements McpStatelessServerTransport {

    /** The name in the library's context. */
    static final String DESK = "desk";

    /** Very many empty parts need far more memory than their text. */
    static final McpJsonMapper MAPPER = new JacksonMcpJsonMapper(new JsonMapper(JsonFactory.builder()
            .streamReadConstraints(StreamReadConstraints.builder().maxTokenCount(10_000).build()).build()));

    private static final Logger LOG = LoggerFactory.getLogger(Transport.class);

    private static final int LONGEST_NAME = 200;
    private static final int MOST_CHARACTERS = 50_000;
    private static final int MOST_VALUES = 1_000;

    private static final ResponseEntity<String> RECEIVED = ResponseEntity.accepted().build();
    private static final ResponseEntity<String> INVALID = ResponseEntity.badRequest()
            .contentType(MediaType.APPLICATION_JSON)
            .body("{\"jsonrpc\":\"2.0\",\"id\":null,\"error\":{\"code\":-32600,\"message\":\"Invalid request\"}}");

    private McpStatelessServerHandler handler;

    @Override
    public void setMcpHandler(McpStatelessServerHandler given) {
        handler = given;
    }

    @Override
    public Mono<Void> closeGracefully() {
        return Mono.empty();
    }

    /** The store is asked after {@link LongText#with}, so what leaves that is small: an answer or a small request. */
    ResponseEntity<String> answer(LongText content, ProjectDesk desk) {
        return content.with(this::read).apply(desk);
    }

    private Function<ProjectDesk, ResponseEntity<String>> read(String text) {
        JSONRPCMessage message;
        try {
            message = McpSchema.deserializeJsonRpcMessage(MAPPER, text);
        } catch (IOException | RuntimeException _) {
            // Its message holds what was sent.
            return _ -> INVALID;
        }
        return switch (message) {
            case JSONRPCRequest request -> read(request);
            case JSONRPCNotification sent when isTooLong(sent.method()) || isTooMuch(sent.params()) -> _ -> INVALID;
            case JSONRPCResponse sent when isTooLong(sent.id()) -> _ -> INVALID;
            default -> _ -> RECEIVED;
        };
    }

    private Function<ProjectDesk, ResponseEntity<String>> read(JSONRPCRequest request) {
        if (Stream.of(request.jsonrpc(), request.id(), request.method()).anyMatch(Transport::isTooLong)) {
            return _ -> INVALID;
        }
        if (!isTooMuch(request.params())) {
            var kept = withoutMetaData(request);
            return desk -> handle(kept, desk);
        }
        if (!McpSchema.METHOD_TOOLS_CALL.equals(request.method())) {
            return _ -> INVALID;
        }
        var answer = json(JSONRPCResponse.result(request.id(), result(new Tools.Answer(Words.TOO_LONG, true))));
        return _ -> answer;
    }

    /** Nothing of Kiblet reads {@code _meta}, and it would stay in memory while the call waits for the store. */
    private static JSONRPCRequest withoutMetaData(JSONRPCRequest request) {
        if (!(request.params() instanceof Map<?, ?> params) || !params.containsKey("_meta")) {
            return request;
        }
        var kept = new LinkedHashMap<Object, Object>(params);
        kept.remove("_meta");
        return new JSONRPCRequest(request.jsonrpc(), request.method(), request.id(), kept);
    }

    private ResponseEntity<String> handle(JSONRPCRequest request, ProjectDesk desk) {
        JSONRPCResponse answer;
        try {
            answer = handler.handleRequest(McpTransportContext.create(Map.of(DESK, desk)), request).block();
        } catch (RuntimeException failure) {
            // Not its message, which can hold what was sent.
            LOG.info("The MCP library failed with {}", failure.getClass().getName());
            return INVALID;
        }
        var error = answer.error();
        if (error == null) {
            return json(answer);
        }
        LOG.info("The MCP library answered with the error {}", error.code());
        return json(JSONRPCResponse.error(request.id(),
                new JSONRPCResponse.JSONRPCError(error.code(), Words.ofError(error.code()))));
    }

    static McpSchema.CallToolResult result(Tools.Answer answer) {
        return McpSchema.CallToolResult.builder()
                .content(List.of(McpSchema.TextContent.builder(answer.text()).build()))
                .isError(answer.isError()).build();
    }

    private static ResponseEntity<String> json(JSONRPCResponse answer) {
        try {
            return ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON).body(MAPPER.writeValueAsString(answer));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static boolean isTooLong(Object name) {
        return name.toString().length() > LONGEST_NAME;
    }

    private static boolean isTooMuch(Object params) {
        return charactersIn(params) > MOST_CHARACTERS || valuesIn(params) > MOST_VALUES;
    }

    private static int charactersIn(Object value) {
        return value instanceof String text ? text.length()
                : inside(value).mapToInt(Transport::charactersIn).sum() + namesIn(value).mapToInt(String::length).sum();
    }

    private static int valuesIn(Object value) {
        return 1 + inside(value).mapToInt(Transport::valuesIn).sum();
    }

    private static Stream<?> inside(Object value) {
        return switch (value) {
            case Map<?, ?> map -> map.values().stream();
            case List<?> list -> list.stream();
            case null, default -> Stream.of();
        };
    }

    private static Stream<String> namesIn(Object value) {
        return value instanceof Map<?, ?> map ? map.keySet().stream().map(String.class::cast) : Stream.of();
    }
}
