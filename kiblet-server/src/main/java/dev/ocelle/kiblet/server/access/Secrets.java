// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.access;

import dev.ocelle.kiblet.core.access.Fingerprint;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

/** Makes keys and sign-ins. Each begins with a fixed text, so that a leaked one can be recognised. */
public final class Secrets {

    static final String KEY = "kiblet_key_";
    static final String SIGN_IN = "kiblet_signin_";

    private static final int RANDOM_BYTES = 32;
    private static final SecureRandom RANDOM = new SecureRandom();

    private Secrets() {}

    public static Secret newKey() {
        return make(KEY);
    }

    public static Secret newSignIn() {
        return make(SIGN_IN);
    }

    /** SHA-256 of the whole text. A fast one is enough, because nobody can guess 256 random bits. */
    public static Fingerprint fingerprint(Secret secret) {
        try {
            return new Fingerprint(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(secret.text().getBytes(StandardCharsets.UTF_8))));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Secret make(String prefix) {
        var random = new byte[RANDOM_BYTES];
        RANDOM.nextBytes(random);
        return new Secret(prefix + Base64.getUrlEncoder().withoutPadding().encodeToString(random));
    }
}
