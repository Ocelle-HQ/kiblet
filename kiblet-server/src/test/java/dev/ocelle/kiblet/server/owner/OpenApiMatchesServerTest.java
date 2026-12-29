// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.owner;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import dev.ocelle.kiblet.server.access.Doors;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.TestPropertySource;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.mvc.method.RequestMappingInfoHandlerMapping;

@TestPropertySource(properties = "made-up.server=projects")
class OpenApiMatchesServerTest extends AgainstTheFile {

    @Autowired
    private WebApplicationContext context;

    /** Every address of the owner's door that the server has, without those of the tests. */
    private Set<String> ofTheServer() {
        var all = new TreeSet<String>();
        context.getBeansOfType(RequestMappingInfoHandlerMapping.class).values()
                .forEach(mapping -> mapping.getHandlerMethods().forEach((info, method) -> {
                    if (method.getBeanType().getPackageName().equals("dev.ocelle.kiblet.server.owner")) {
                        info.getPatternValues().stream().filter(path -> path.startsWith("/owner/"))
                                .forEach(path -> info.getMethodsCondition().getMethods()
                                        .forEach(verb -> all.add(verb + " " + path)));
                    }
                }));
        return all;
    }

    @Test
    void theFileAndTheServerHaveTheSameAddresses() {
        assertEquals(operations().keySet(), ofTheServer());
    }

    @Test
    void theAddressesThatNeedAProofAreThoseOfTheDoors() {
        var marked = new TreeSet<String>();
        var saying = new TreeSet<String>();
        operations().forEach((request, place) -> {
            var operation = FILE.at(place);
            if (operation.path("x-fresh-proof").asBoolean(false)) {
                marked.add(request);
            }
            for (var response : operation.get("responses")) {
                var said = response.has("$ref") ? FILE.at(response.get("$ref").asString().substring(1)) : response;
                if (said.toString().contains("fresh-proof-needed")) {
                    saying.add(request);
                }
            }
        });

        assertFalse(marked.isEmpty());
        assertEquals(new TreeSet<>(Doors.NEED_PROOF), marked);
        assertEquals(marked, saying, "these answer fresh-proof-needed by the file");
    }
}
