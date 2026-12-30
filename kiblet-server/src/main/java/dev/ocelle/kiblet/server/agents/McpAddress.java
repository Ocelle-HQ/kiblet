// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.agents;

import dev.ocelle.kiblet.core.ProjectDesk;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.server.access.LongText;
import io.modelcontextprotocol.common.McpTransportContext;
import io.modelcontextprotocol.server.McpServer;
import io.modelcontextprotocol.server.McpStatelessServerFeatures.SyncToolSpecification;
import io.modelcontextprotocol.spec.McpSchema;
import java.time.InstantSource;
import java.util.Map;
import java.util.Objects;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** Where the agents of a project use the tools, over MCP. There is no session and no stream. */
@RestController
class McpAddress {

    // The names in the context of the library.
    private static final String DESK = "desk";
    private static final String PROJECT = "project";

    private final Transport transport = new Transport();
    private final Turns turns = new Turns(Turns.LONGEST_WAIT);

    McpAddress(InstantSource clock) {
        McpServer.sync(transport)
                .serverInfo("kiblet", "0.1")
                .instructions(Tools.INSTRUCTIONS)
                .capabilities(McpSchema.ServerCapabilities.builder().tools(false).build())
                .jsonMapper(Transport.MAPPER)
                .jsonSchemaValidator(new Tools.FirstMistake())
                // On the thread of the request. Otherwise the library takes one of a small number of its own.
                .immediateExecution(true)
                .tools(Tools.all(new ProposalLimits(clock)).stream().map(this::forTheLibrary).toList())
                .build();
    }

    @PostMapping(path = "/agents/{project}/mcp", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<String> message(@PathVariable String project, @RequestBody LongText content, ProjectDesk desk) {
        // The door has compared this project with the one of the key.
        return transport.answer(content,
                McpTransportContext.create(Map.of(DESK, desk, PROJECT, new ProjectId(project))));
    }

    Turns turns() {
        return turns;
    }

    private SyncToolSpecification forTheLibrary(Tools.Tool tool) {
        var described = McpSchema.Tool.builder(tool.name(), tool.schema()).description(tool.description())
                .annotations(McpSchema.ToolAnnotations.builder().readOnlyHint(!tool.changes()).build()).build();
        return new SyncToolSpecification(described, (context, request) -> {
            var desk = (ProjectDesk) context.get(DESK);
            var sent = Objects.requireNonNullElse(request.arguments(), Map.<String, Object>of());
            return Transport.result(turns.take((ProjectId) context.get(PROJECT), () -> tool.call(desk, sent)));
        });
    }
}
