// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.access;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Base64;
import java.util.HashSet;
import org.junit.jupiter.api.Test;

class SecretsTest {

    @Test
    void aKeyAndASignInHaveTheirBeginningAnd32RandomBytes() {
        var key = Secrets.newKey().text();
        var signIn = Secrets.newSignIn().text();

        assertTrue(key.matches("kiblet_key_[A-Za-z0-9_-]{43}"));
        assertTrue(signIn.matches("kiblet_signin_[A-Za-z0-9_-]{43}"));
        assertEquals(32, Base64.getUrlDecoder().decode(key.substring("kiblet_key_".length())).length);
    }

    /** Each of the 32 bytes changes, so none of them is fixed. */
    @Test
    void everyByteIsRandom() {
        for (var position = 0; position < 32; position++) {
            var seen = new HashSet<Byte>();
            for (var round = 0; round < 50; round++) {
                var random = Secrets.newKey().text().substring("kiblet_key_".length());
                seen.add(Base64.getUrlDecoder().decode(random)[position]);
            }
            assertTrue(seen.size() > 10, "byte " + position);
        }
    }

    /** The expected one was made with sha256sum. */
    @Test
    void theFingerprintIsSha256OfTheWholeText() {
        assertEquals("659c968675b8a869feb249b8641e90e792cd6e369bf90db71c1868ddc09dbcac",
                Secrets.fingerprint(new Secret("kiblet_key_made-up")).value());
        assertNotEquals(Secrets.fingerprint(new Secret("kiblet_key_made-up")),
                Secrets.fingerprint(new Secret("kiblet_signin_made-up")));
    }
}
