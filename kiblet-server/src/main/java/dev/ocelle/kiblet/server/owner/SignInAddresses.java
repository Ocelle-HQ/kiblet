// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.owner;

import dev.ocelle.kiblet.core.Refused;
import dev.ocelle.kiblet.core.access.AccessStore;
import dev.ocelle.kiblet.core.access.OwnerAccount;
import dev.ocelle.kiblet.core.access.SignIn;
import dev.ocelle.kiblet.server.access.Asker;
import dev.ocelle.kiblet.server.access.Doors;
import dev.ocelle.kiblet.server.access.Names;
import dev.ocelle.kiblet.server.access.Passwords;
import dev.ocelle.kiblet.server.access.Secret;
import dev.ocelle.kiblet.server.access.Secrets;
import dev.ocelle.kiblet.server.access.Visitors.Visitor;
import dev.ocelle.kiblet.server.access.Waits;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Where an app signs in, sees and ends sign-ins, and gives a fresh proof. */
@RestController
class SignInAddresses {

    private static final Logger LOG = LoggerFactory.getLogger(SignInAddresses.class);
    private static final Duration SIGN_IN_WORKS = Duration.ofHours(12);
    private static final Duration BETWEEN_WARNINGS = Duration.ofMinutes(10);

    /** @param earlier null, or the last sign-in of this app */
    record NewSignIn(Secret password, String app, Secret earlier) {}

    record SignedIn(UUID id, Secret signIn, Instant end, Instant passwordSetAt) {}

    record Entry(UUID id, String app, Instant begin, Instant end, boolean current) {}

    record Entries(List<Entry> items) {}

    record NewProof(Secret password) {}

    record Proof(Instant end) {}

    private final AccessStore access;
    private final Passwords passwords;
    private final Waits waits;
    private final InstantSource clock;
    private Instant warnedAt;

    SignInAddresses(AccessStore access, Passwords passwords, Waits waits, InstantSource clock) {
        this.access = access;
        this.passwords = passwords;
        this.waits = waits;
        this.clock = clock;
    }

    // With produces, an Accept that does not fit is refused before the password is checked.
    @PostMapping(path = "/owner/sign-ins", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    SignedIn signIn(Visitor visitor, @RequestBody NewSignIn sent) {
        if (sent.password() == null || sent.app() == null) {
            throw Problem.badRequest();
        }
        checkApp(sent.app());
        var begin = now();
        var secret = Secrets.newSignIn();
        var signIn = new SignIn(UUID.randomUUID(), Secrets.fingerprint(secret), sent.app(), begin,
                begin.plus(SIGN_IN_WORKS), Optional.empty());
        var account = account();
        var earlier = Optional.ofNullable(sent.earlier()).map(Secrets::fingerprint).flatMap(access::earlierSignIn);
        var answer = waits.attempt(earlier.<Waits.Place>map(Waits.Place.SignIn::new).orElse(visitor.place()),
                () -> passwords.matches(sent.password(), account.passwordHash())
                        && access.addSignIn(signIn, account.passwordHash()));
        if (earlier.isEmpty() && visitor.isMaybeAProxy() && answer instanceof Waits.Answer.Wrong(var waitBegan)
                && waitBegan && isTimeToWarn()) {
            LOG.warn("After wrong passwords, every visitor from the address of this computer or of a named proxy has "
                    + "to wait. If visitors come through a proxy, the setting kiblet.proxies must name it, and it must "
                    + "send X-Forwarded-For.");
        }
        checkRight(answer);
        return new SignedIn(signIn.id(), secret, signIn.end(), account.passwordSetAt());
    }

    @GetMapping(path = "/owner/sign-ins", produces = MediaType.APPLICATION_JSON_VALUE)
    Entries signIns(Asker.Owner asker) {
        var now = now();
        return new Entries(access.signIns().stream().filter(signIn -> signIn.end().isAfter(now))
                .sorted(Comparator.comparing(SignIn::begin).reversed()
                        .thenComparing(signIn -> signIn.id().toString()))
                .map(signIn -> new Entry(signIn.id(), signIn.app(), signIn.begin(), signIn.end(),
                        signIn.id().equals(asker.signIn().id())))
                .toList());
    }

    /** An identifier of a wrong form is one that does not exist. */
    @DeleteMapping("/owner/sign-ins/{signIn}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void end(@PathVariable String signIn) {
        access.signIns().stream().map(SignIn::id).filter(id -> id.toString().equals(signIn))
                .forEach(access::endSignIn);
    }

    @PostMapping(path = "/owner/proof", produces = MediaType.APPLICATION_JSON_VALUE)
    Proof prove(Asker.Owner asker, @RequestBody NewProof sent) {
        // Before the check: the owner was there when the password was entered.
        var at = now();
        if (sent.password() == null) {
            throw Problem.badRequest();
        }
        var hash = account().passwordHash();
        var id = asker.signIn().id();
        checkRight(waits.attempt(new Waits.Place.SignIn(id), () -> {
            if (!passwords.matches(sent.password(), hash)) {
                return false;
            }
            if (!access.prove(id, at, hash)) {
                throw new AccessDeniedException("the sign-in ended while the password was checked");
            }
            return true;
        }));
        return new Proof(at.plus(Doors.PROOF_COUNTS));
    }

    /** Whoever guesses would fill the log otherwise. */
    private synchronized boolean isTimeToWarn() {
        var now = now();
        // Before the last one only when the clock was set back.
        if (warnedAt != null && !now.isBefore(warnedAt) && now.isBefore(warnedAt.plus(BETWEEN_WARNINGS))) {
            return false;
        }
        warnedAt = now;
        return true;
    }

    private static void checkApp(String name) {
        try {
            Names.check(name);
        } catch (Refused refused) {
            throw Problem.of(refused.reason()).inField("app");
        }
    }

    private static void checkRight(Waits.Answer answer) {
        switch (answer) {
            case Waits.Answer.Right _ -> { }
            case Waits.Answer.Wrong _ -> throw Problem.wrongPassword();
            case Waits.Answer.Wait(var seconds) -> throw Problem.waiting(seconds);
        }
    }

    private OwnerAccount account() {
        return access.owner().orElseThrow(() -> new AccessDeniedException("there is no owner"));
    }

    /** As exact as the store keeps it. */
    private Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.MILLIS);
    }
}
