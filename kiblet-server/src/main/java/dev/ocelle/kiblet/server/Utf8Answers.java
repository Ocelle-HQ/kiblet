// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server;

import java.util.LinkedHashMap;
import java.util.List;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.accept.HeaderContentNegotiationStrategy;
import org.springframework.web.servlet.config.annotation.ContentNegotiationConfigurer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * JSON is always UTF-8, so a wish for another charset is passed over. Otherwise the address does its work, and only
 * then nothing can write the answer: the app would hear of a failure although the change is stored.
 */
@Component
@ConditionalOnWebApplication
final class Utf8Answers implements WebMvcConfigurer {

    private static final String CHARSET = "charset";

    @Override
    public void configureContentNegotiation(ContentNegotiationConfigurer negotiation) {
        var header = new HeaderContentNegotiationStrategy();
        negotiation.strategies(List.of(request ->
                header.resolveMediaTypes(request).stream().map(Utf8Answers::withoutCharset).toList()));
    }

    private static MediaType withoutCharset(MediaType wanted) {
        var others = new LinkedHashMap<>(wanted.getParameters());
        others.keySet().removeIf(CHARSET::equalsIgnoreCase);
        return new MediaType(wanted, others);
    }
}
