// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.charter;

import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.AfterEach;

class StandInTest extends CharterServiceContract {

    /** What Kiblet sets, but not the token, and what Java adds. */
    static Map<String, String> ownHeaders(StandIn.Request request) {
        var headers = new TreeMap<>(request.headers());
        headers.keySet().removeAll(List.of("authorization", "host", "content-length", "user-agent"));
        return headers;
    }

    private final StandIn service = StandIn.start();

    @Override
    URI address() {
        return service.address();
    }

    @Override
    String token() {
        return StandIn.TOKEN;
    }

    @AfterEach
    @Override
    void removeWhatWasMade() throws Exception {
        super.removeWhatWasMade();
        service.close();
    }
}
