// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.charter;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class PackVersionTest {

    private static final long NOW = 1_767_139_200_000L;
    private static final String NINES = "9".repeat(60);
    private static final String ONE_MORE = "1" + "0".repeat(60);

    private static TreeMap<String, byte[]> files(String text) {
        var files = new TreeMap<String, byte[]>();
        files.put("b.yaml", "two".getBytes(UTF_8));
        files.put("a.yaml", text.getBytes(UTF_8));
        return files;
    }

    @Test
    void theDigestIsOverPathsAndContents() throws Exception {
        var digest = MessageDigest.getInstance("SHA-256").digest("a.yaml\0one\0b.yaml\0two\0".getBytes(UTF_8));

        assertEquals("1.5+k" + HexFormat.of().formatHex(digest).substring(0, 32), PackVersion.of("1.5", files("one")));
        assertNotEquals(PackVersion.of("1.5", files("one")), PackVersion.of("1.5", files("One")));
    }

    @Test
    void theLastByteOfALongFileCounts() {
        var many = "x".repeat(100_000);

        assertNotEquals(PackVersion.of("1.5", files(many + "1")), PackVersion.of("1.5", files(many + "2")));
    }

    @Test
    void theNumberStandsBeforeThePlus() {
        assertEquals("1.5", PackVersion.numberOf("1.5+k00"));
        assertEquals("1.5", PackVersion.numberOf("1.5+k00+k11"));
        assertEquals("v9", PackVersion.numberOf("v9"));
    }

    @Test
    void theFirstNumberIsTheTime() {
        assertEquals("1." + NOW, PackVersion.first(NOW));
    }

    @ParameterizedTest
    @CsvSource(ignoreLeadingAndTrailingWhitespace = false, value = {
            // Kiblet's own form
            "1.5+k0123,1.1767139200000",
            "1.1767139200000+k0123,1.1767139200001",
            "1.1767139200007+k0123,1.1767139200008",
            "9999!1.0,9999!1.1767139200000",
            "007.0008,7.1767139200000",
            "00!01.0001767139200007,0!1.1767139200008",
            // Anything else
            "2.5rc1.dev3,3.1767139200000",
            "5.6.7,6.1767139200000",
            "7,8.1767139200000",
            "v9,10.1767139200000",
            "V10.0-RC1,11.1767139200000",
            "v1.5,2.1767139200000",
            "v3!0041.0a1,3!42.1767139200000",
            "release-5,6.1767139200000",
            "' \t2.5\n',3.1767139200000",
            "' v2!2.5 +abc',2!3.1767139200000"})
    void theNextNumberIsHigherThanTheStoredOne(String stored, String next) {
        assertEquals(Optional.of(next), PackVersion.next(stored, NOW));
    }

    @Test
    void numbersCanBeLong() {
        assertEquals(Optional.of(NINES + "." + NOW), PackVersion.next(NINES + ".0", NOW));
        assertEquals(Optional.of("1." + ONE_MORE), PackVersion.next("1." + NINES, NOW));
        assertEquals(Optional.of(NINES + "!" + ONE_MORE + "." + NOW), PackVersion.next(NINES + "!v" + NINES, NOW));
        assertEquals(Optional.of("2." + NOW), PackVersion.next("0".repeat(999) + "1", NOW));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "v", "abc", "+5", "abc+k5", "5!", "5!abc", "v5!", "v5!abc"})
    void withoutANumberThereIsNoNext(String stored) {
        assertEquals(Optional.empty(), PackVersion.next(stored, NOW));
    }

    /** What stands after the plus counts too. */
    @Test
    void aVersionOfMoreThanAThousandCharactersHasNoNext() {
        assertEquals(Optional.of("1." + NOW), PackVersion.next("1.5+" + "k".repeat(996), NOW));
        assertEquals(Optional.empty(), PackVersion.next("1.5+" + "k".repeat(997), NOW));
    }

    @Test
    void fiveHigherOnesForANumberThatWasUsed() {
        assertEquals(List.of("3!2.10", "3!2.19", "3!2.109", "3!2.1009", "3!2.10009"), PackVersion.higher("3!2.9"));
        assertEquals("1." + ONE_MORE, PackVersion.higher("1." + NINES).getFirst());
    }
}
