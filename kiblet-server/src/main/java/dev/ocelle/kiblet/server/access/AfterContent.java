// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.access;

import dev.ocelle.kiblet.core.access.AccessStore;
import jakarta.servlet.http.HttpServletRequest;
import java.lang.reflect.Type;
import java.time.InstantSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpInputMessage;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.security.authorization.AuthorizationDeniedException;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.servlet.mvc.method.annotation.RequestBodyAdviceAdapter;

/**
 * Looks the secret up again and asks the same rule again when the content is read. Whoever sends the content slowly
 * could otherwise come in with a secret or a proof that ended long ago. It is for content that an address takes as
 * {@code @RequestBody}; a test allows no other way.
 */
@ControllerAdvice
@ConditionalOnWebApplication
final class AfterContent extends RequestBodyAdviceAdapter {

    private final Askers askers;
    private final AuthorizationManager<HttpServletRequest> rules;

    AfterContent(AccessStore access, InstantSource clock, @Qualifier("ownerAndAgents") SecurityFilterChain door) {
        askers = new Askers(access, clock);
        rules = door.getFilters().stream().filter(AuthorizationFilter.class::isInstance)
                .map(AuthorizationFilter.class::cast).findFirst().orElseThrow().getAuthorizationManager();
    }

    @Override
    public boolean supports(MethodParameter parameter, Type type,
            Class<? extends HttpMessageConverter<?>> converter) {
        return true;
    }

    @Override
    public Object afterBodyRead(Object content, HttpInputMessage message, MethodParameter parameter, Type type,
            Class<? extends HttpMessageConverter<?>> converter) {
        askAgain();
        return content;
    }

    /** Content that is missing can be held open as long as any other. */
    @Override
    public Object handleEmptyBody(Object content, HttpInputMessage message, MethodParameter parameter, Type type,
            Class<? extends HttpMessageConverter<?>> converter) {
        askAgain();
        return content;
    }

    private void askAgain() {
        // Only the sign-in lets somebody in without a secret.
        if (SecurityContextHolder.getContext().getAuthentication().getPrincipal() instanceof Asker) {
            var request = ((ServletRequestAttributes) RequestContextHolder.currentRequestAttributes()).getRequest();
            var asker = askers.authenticate(Askers.secretIn(request));
            var answer = rules.authorize(() -> asker, request);
            if (answer == null || !answer.isGranted()) {
                throw new AuthorizationDeniedException("not any more", answer);
            }
        }
    }
}
