// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.access;

import dev.ocelle.kiblet.core.access.AccessStore;
import jakarta.servlet.http.HttpServletRequest;
import java.time.InstantSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.security.authorization.AuthorizationDeniedException;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Looks the secret of the running request up again and asks the same rule again. A request can wait after it was let
 * in, for its content or for the store, and the secret or the proof can end meanwhile.
 */
@Component
@ConditionalOnWebApplication
final class DoorAgain {

    private final Askers askers;
    private final AuthorizationManager<HttpServletRequest> rules;

    DoorAgain(AccessStore access, InstantSource clock, @Qualifier("ownerAndAgents") SecurityFilterChain door) {
        askers = new Askers(access, clock);
        rules = door.getFilters().stream().filter(AuthorizationFilter.class::isInstance)
                .map(AuthorizationFilter.class::cast).findFirst().orElseThrow().getAuthorizationManager();
    }

    /** Throws what becomes the refusal of the door. */
    void ask() {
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
