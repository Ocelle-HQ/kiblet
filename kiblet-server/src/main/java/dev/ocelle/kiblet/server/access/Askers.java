// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.access;

import dev.ocelle.kiblet.core.access.AccessStore;
import dev.ocelle.kiblet.core.access.AgentKey;
import dev.ocelle.kiblet.core.access.Fingerprint;
import dev.ocelle.kiblet.core.access.SignIn;
import dev.ocelle.kiblet.core.store.StoreFailed;
import jakarta.servlet.http.HttpServletRequest;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.FactorGrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.web.authentication.preauth.PreAuthenticatedAuthenticationToken;

/** Finds out who asks, by the fingerprint of the secret in the request. */
final class Askers implements AuthenticationManager {

    static final String OWNER = "OWNER";

    private static final String BEARER = "Bearer ";

    private final AccessStore access;
    private final InstantSource clock;

    Askers(AccessStore access, InstantSource clock) {
        this.access = access;
        this.clock = clock;
    }

    /** Null, as if there were no secret, unless there is exactly one Authorization header with the right scheme. */
    static Authentication secretIn(HttpServletRequest request) {
        var headers = Collections.list(request.getHeaders("Authorization"));
        if (headers.size() != 1 || !headers.getFirst().regionMatches(true, 0, BEARER, 0, BEARER.length())) {
            return null;
        }
        return new PreAuthenticatedAuthenticationToken("",
                new Secret(headers.getFirst().substring(BEARER.length())));
    }

    @Override
    public Authentication authenticate(Authentication given) {
        var secret = (Secret) given.getCredentials();
        return fromStore(() -> find(secret)).orElseThrow(() -> new BadCredentialsException("refused"));
    }

    boolean isThereAnOwner() {
        return fromStore(access::owner).isPresent();
    }

    private Optional<Authentication> find(Secret secret) {
        if (secret.text().startsWith(Secrets.KEY)) {
            return agent(Secrets.fingerprint(secret));
        }
        if (secret.text().startsWith(Secrets.SIGN_IN)) {
            return owner(Secrets.fingerprint(secret));
        }
        return Optional.empty();
    }

    private Optional<Authentication> agent(Fingerprint fingerprint) {
        return access.key(fingerprint).filter(this::isValid)
                .map(key -> new PreAuthenticatedAuthenticationToken(new Asker.Agent(key), null, List.of()));
    }

    private boolean isValid(AgentKey key) {
        return key.withdrawnAt().isEmpty() && clock.instant().isBefore(key.end());
    }

    private Optional<Authentication> owner(Fingerprint fingerprint) {
        // The account first: a sign-in that ends while it is read must not get in, so that and the time come last.
        var owner = access.owner();
        return access.signIn(fingerprint).filter(signIn -> clock.instant().isBefore(signIn.end()))
                .flatMap(signIn -> owner.map(account -> new PreAuthenticatedAuthenticationToken(
                        new Asker.Owner(account.name(), signIn), null, authorities(signIn))));
    }

    private List<GrantedAuthority> authorities(SignIn signIn) {
        var all = new ArrayList<GrantedAuthority>(List.of(new SimpleGrantedAuthority("ROLE_" + OWNER)));
        // Spring Security would accept a proof from the future: the clock was set back.
        signIn.provenAt().filter(at -> !at.isAfter(clock.instant())).ifPresent(at -> all.add(FactorGrantedAuthority
                .withAuthority(FactorGrantedAuthority.PASSWORD_AUTHORITY).issuedAt(at).build()));
        return all;
    }

    /** A store that fails before the door is open gives the exception that {@link Refusal} answers with 503. */
    static <T> T fromStore(Supplier<T> question) {
        try {
            return question.get();
        } catch (StoreFailed e) {
            LoggerFactory.getLogger(Askers.class).error("The storage failed, so nobody can be let in", e);
            throw new AuthenticationServiceException("the storage failed", e);
        }
    }
}
