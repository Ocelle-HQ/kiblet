// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.access;

import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.Optional;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

/** The rule for the owner's password, and its slow, salted hash. */
public final class Passwords {

    /** The cost of a hash outside of tests: about 0.3 seconds. */
    public static final int STRENGTH = 12;
    public static final int MIN_CHARACTERS = 15;
    /** BCrypt compares no further. */
    public static final int MAX_BYTES = 72;

    /**
     * In {@code char}. Bringing a long text into one form can take many seconds. No text that fits into 72 bytes
     * afterwards is nearly as long as this.
     */
    private static final int MAX_GIVEN = 1_000;

    private final BCryptPasswordEncoder encoder;

    public Passwords(int strength) {
        encoder = new BCryptPasswordEncoder(strength);
    }

    public boolean isAllowed(Secret password) {
        return allowed(password).isPresent();
    }

    /** Only for a password that is allowed. */
    public String hash(Secret password) {
        return allowed(password).map(encoder::encode)
                .orElseThrow(() -> new IllegalArgumentException("this password is not allowed"));
    }

    /** Never true for a password that is not allowed, and then no hash is computed. */
    public boolean matches(Secret password, String hash) {
        return allowed(password).filter(text -> encoder.matches(text, hash)).isPresent();
    }

    /** The password in one form, because keyboards differ in how they write a letter with an accent. */
    private static Optional<String> allowed(Secret password) {
        if (password.text().length() > MAX_GIVEN) {
            return Optional.empty();
        }
        return Optional.of(Normalizer.normalize(password.text(), Normalizer.Form.NFC))
                .filter(text -> text.codePointCount(0, text.length()) >= MIN_CHARACTERS
                        && text.getBytes(StandardCharsets.UTF_8).length <= MAX_BYTES);
    }
}
