// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.source;

import java.util.HexFormat;
import java.util.Objects;

/** The form of a link to one file at one revision, with "{revision}" and "{file}". */
public record LinkForm(String form) {

    public LinkForm {
        Objects.requireNonNull(form, "form");
    }

    public String link(String revision, String file) {
        return form.replace("{revision}", revision).replace("{file}", encoded(file));
    }

    /**
     * Each byte of the UTF-8 form that is not a letter, digit, "-", ".", "_", "~" or "/" becomes "%XX". The
     * bytes are computed here, because the core uses no character sets.
     */
    private static String encoded(String path) {
        var out = new StringBuilder();
        path.codePoints().forEach(c -> {
            if (c < 0x80 && (Character.isLetterOrDigit(c) || "-._~/".indexOf(c) >= 0)) {
                out.append((char) c);
            } else if (c < 0x80) {
                percent(out, c);
            } else if (c < 0x800) {
                percent(out, 0xC0 | c >> 6);
                percent(out, 0x80 | c & 0x3F);
            } else if (c < 0x10000) {
                percent(out, 0xE0 | c >> 12);
                percent(out, 0x80 | c >> 6 & 0x3F);
                percent(out, 0x80 | c & 0x3F);
            } else {
                percent(out, 0xF0 | c >> 18);
                percent(out, 0x80 | c >> 12 & 0x3F);
                percent(out, 0x80 | c >> 6 & 0x3F);
                percent(out, 0x80 | c & 0x3F);
            }
        });
        return out.toString();
    }

    private static void percent(StringBuilder out, int octet) {
        out.append('%').append(HexFormat.of().withUpperCase().toHexDigits((byte) octet));
    }
}
