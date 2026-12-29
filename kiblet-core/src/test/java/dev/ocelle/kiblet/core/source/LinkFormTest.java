// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.source;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class LinkFormTest {

    private static final LinkForm FORM = new LinkForm("https://host.example/blob/{revision}/{file}");

    @Test
    void revisionAndFileAreFilledIn() {
        assertEquals("https://host.example/blob/abc123/docs/adr/0001-a_b.c~d.md",
                FORM.link("abc123", "docs/adr/0001-a_b.c~d.md"));
    }

    @Test
    void eachPartOfThePathIsEncodedAsUtf8() {
        assertEquals("https://host.example/blob/r/a%20b/c%23d/e%25f%3F%7B",
                FORM.link("r", "a b/c#d/e%f?{"));
        // Two, three and four bytes; the last is outside the first plane.
        assertEquals("https://host.example/blob/r/%C3%A4/%E2%82%AC/%F0%9F%98%80",
                FORM.link("r", "\u00e4/\u20ac/\ud83d\ude00"));
    }

    @Test
    void aPlaceholderInTheNameOfAFileIsNotFilled() {
        assertEquals("r/%7Brevision%7D", new LinkForm("{revision}/{file}").link("r", "{revision}"));
    }

    @Test
    void theLastOfTwoBytesAndTheFirstOfThree() {
        assertEquals("%DF%BF/%E0%A0%80", new LinkForm("{file}").link("r", "\u07ff/\u0800"));
    }
}
