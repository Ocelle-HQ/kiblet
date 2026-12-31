// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.charter;

import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.SortedMap;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * The version of a pack, {@code <number>+k<digest>}. It is made only from the clock, the stored version and the
 * content, so it tells nothing about a rule that is left out.
 */
final class PackVersion {

    private static final int MOST_CHARACTERS = 1_000;
    private static final int BYTES_OF_DIGEST = 16;
    private static final Pattern OWN = Pattern.compile("(?:(\\d+)!)?(\\d+)\\.(\\d+)");
    private static final Pattern OTHER = Pattern.compile("[vV]?+(?:(\\d+)!)?+\\D*(\\d+).*", Pattern.DOTALL);

    private PackVersion() {}

    /** @param files with the number alone as the version in {@code pack.yaml} */
    static String of(String number, SortedMap<String, byte[]> files) {
        var digest = sha256();
        files.forEach((path, content) -> {
            digest.update(path.getBytes(StandardCharsets.US_ASCII));
            digest.update((byte) 0);
            digest.update(content);
            digest.update((byte) 0);
        });
        return number + "+k" + HexFormat.of().formatHex(digest.digest(), 0, BYTES_OF_DIGEST);
    }

    /** A stored pack is right if the content that is made with this number has exactly the stored version. */
    static String numberOf(String stored) {
        return stored.split("\\+", 2)[0];
    }

    static String first(long now) {
        return "1." + now;
    }

    /** A number that is higher than this version, also if the clock went back. Empty if there is none. */
    static Optional<String> next(String stored, long now) {
        if (stored.length() > MOST_CHARACTERS) {
            return Optional.empty();
        }
        var number = numberOf(stored);
        var own = OWN.matcher(number);
        if (own.matches()) {
            var after = new BigInteger(own.group(3)).add(BigInteger.ONE).max(BigInteger.valueOf(now));
            return Optional.of(epoch(own.group(1)) + new BigInteger(own.group(2)) + "." + after);
        }
        var other = OTHER.matcher(number.strip());
        return other.matches()
                ? Optional.of(epoch(other.group(1)) + new BigInteger(other.group(2)).add(BigInteger.ONE) + "." + now)
                : Optional.empty();
    }

    private static String epoch(String digits) {
        return digits == null ? "" : new BigInteger(digits) + "!";
    }

    /** What is tried, one after the other, if the service says that a number of {@link #next} was used before. */
    static List<String> higher(String number) {
        var dot = number.indexOf('.') + 1;
        var after = new BigInteger(number.substring(dot));
        return Stream.of(1, 10, 100, 1_000, 10_000)
                .map(more -> number.substring(0, dot) + after.add(BigInteger.valueOf(more))).toList();
    }

    static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
