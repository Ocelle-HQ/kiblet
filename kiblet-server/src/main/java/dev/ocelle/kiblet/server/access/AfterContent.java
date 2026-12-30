// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.access;

import java.lang.reflect.Type;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpInputMessage;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.RequestBodyAdviceAdapter;

/**
 * Asks the door again when the content is read. Whoever sends the content slowly could otherwise come in with a secret
 * or a proof that ended long ago. It is for content that an address takes as {@code @RequestBody}; a test allows no
 * other way.
 */
@ControllerAdvice
@ConditionalOnWebApplication
final class AfterContent extends RequestBodyAdviceAdapter {

    private final DoorAgain door;

    AfterContent(DoorAgain door) {
        this.door = door;
    }

    @Override
    public boolean supports(MethodParameter parameter, Type type,
            Class<? extends HttpMessageConverter<?>> converter) {
        return true;
    }

    @Override
    public Object afterBodyRead(Object content, HttpInputMessage message, MethodParameter parameter, Type type,
            Class<? extends HttpMessageConverter<?>> converter) {
        door.ask();
        return content;
    }

    /** Content that is missing can be held open as long as any other. */
    @Override
    public Object handleEmptyBody(Object content, HttpInputMessage message, MethodParameter parameter, Type type,
            Class<? extends HttpMessageConverter<?>> converter) {
        door.ask();
        return content;
    }
}
