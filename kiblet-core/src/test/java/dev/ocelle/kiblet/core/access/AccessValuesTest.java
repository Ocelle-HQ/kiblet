// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.access;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import dev.ocelle.kiblet.core.ProjectId;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class AccessValuesTest {

    private static final String DIGITS = "0123456789abcdef".repeat(4);
    private static final Fingerprint FINGERPRINT = new Fingerprint(DIGITS);
    private static final Instant AT = Instant.parse("2026-01-02T03:04:05.123Z");
    private static final UUID ID = new UUID(0, 1);
    private static final ProjectId APPLE = new ProjectId("apple");

    @Test
    void aFingerprintHas64LowerCaseHexadecimalDigits() {
        assertEquals(DIGITS, new Fingerprint(DIGITS).value());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {
            "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcde",
            "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef0",
            "0123456789ABCDEF0123456789abcdef0123456789abcdef0123456789abcdef",
            "g123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef",
            " 123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"})
    void anythingElseIsNoFingerprint(String value) {
        var refused = assertThrows(RuntimeException.class, () -> new Fingerprint(value));

        if (value != null && !value.isEmpty()) {
            assertFalse(refused.getMessage().contains(value), "the message must not show the value");
        }
    }

    @Test
    void theTextOfAFingerprintDoesNotShowItsValue() {
        assertFalse(FINGERPRINT.toString().contains(DIGITS.substring(0, 8)));
    }

    @Test
    void theTextOfAnAccountDoesNotShowTheHash() {
        var account = new OwnerAccount("Alice", "not-a-real-hash", AT);

        assertEquals("OwnerAccount[name=Alice, passwordSetAt=2026-01-02T03:04:05.123Z]", account.toString());
    }

    @Test
    void theTextOfASignInAndAKeyDoesNotShowTheFingerprint() {
        var signIn = new SignIn(ID, FINGERPRINT, "app", AT, AT, Optional.empty());
        var key = new AgentKey(ID, FINGERPRINT, APPLE, "key", AT, AT, Optional.empty());

        assertFalse(signIn.toString().contains(DIGITS.substring(0, 8)));
        assertFalse(key.toString().contains(DIGITS.substring(0, 8)));
    }

    static Stream<Executable> oneMissing() {
        return Stream.of(
                () -> new OwnerAccount(null, "hash", AT),
                () -> new OwnerAccount("Alice", null, AT),
                () -> new OwnerAccount("Alice", "hash", null),
                () -> new SignIn(null, FINGERPRINT, "app", AT, AT, Optional.empty()),
                () -> new SignIn(ID, null, "app", AT, AT, Optional.empty()),
                () -> new SignIn(ID, FINGERPRINT, null, AT, AT, Optional.empty()),
                () -> new SignIn(ID, FINGERPRINT, "app", null, AT, Optional.empty()),
                () -> new SignIn(ID, FINGERPRINT, "app", AT, null, Optional.empty()),
                () -> new SignIn(ID, FINGERPRINT, "app", AT, AT, null),
                () -> new AgentKey(null, FINGERPRINT, APPLE, "key", AT, AT, Optional.empty()),
                () -> new AgentKey(ID, null, APPLE, "key", AT, AT, Optional.empty()),
                () -> new AgentKey(ID, FINGERPRINT, null, "key", AT, AT, Optional.empty()),
                () -> new AgentKey(ID, FINGERPRINT, APPLE, null, AT, AT, Optional.empty()),
                () -> new AgentKey(ID, FINGERPRINT, APPLE, "key", null, AT, Optional.empty()),
                () -> new AgentKey(ID, FINGERPRINT, APPLE, "key", AT, null, Optional.empty()),
                () -> new AgentKey(ID, FINGERPRINT, APPLE, "key", AT, AT, null));
    }

    @ParameterizedTest
    @MethodSource("oneMissing")
    void noValueMayBeMissing(Executable call) {
        assertThrows(NullPointerException.class, call);
    }
}
