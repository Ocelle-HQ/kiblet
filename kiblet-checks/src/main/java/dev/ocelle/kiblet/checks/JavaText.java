// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.checks;

/** Turns the text of a Java file into what the compiler reads, so that no other spelling hides a word. */
final class JavaText {

    private JavaText() {
    }

    static String asCompiled(String text) {
        return withoutIgnoredCharacters(withoutEscapes(text));
    }

    /** A second backslash starts no unicode escape, unless the first one was an escape itself. That is how javac does it. */
    private static String withoutEscapes(String text) {
        var code = new StringBuilder();
        var afterBackslash = false;
        var afterEscape = false;
        var i = 0;
        while (i < text.length()) {
            var c = text.charAt(i++);
            var isEscape = c == '\\' && (!afterBackslash || afterEscape) && text.startsWith("u", i);
            if (isEscape) {
                while (text.startsWith("u", i)) {
                    i++;
                }
                var end = Math.min(i + 4, text.length());
                c = (char) Integer.parseInt(text.substring(i, end), 16);
                i = end;
            }
            code.append(c);
            afterBackslash = c == '\\' && !afterBackslash;
            afterEscape = isEscape;
        }
        if (code.codePoints().anyMatch(c -> Character.getType(c) == Character.SURROGATE)) {
            throw new IllegalArgumentException("half of a surrogate pair");
        }
        return code.toString();
    }

    /** Java ignores some characters, but only in names. Elsewhere they separate, for example a star and a slash. */
    private static String withoutIgnoredCharacters(String text) {
        var code = new StringBuilder();
        text.codePoints().forEach(c -> {
            var inName = !code.isEmpty() && Character.isJavaIdentifierPart(code.codePointBefore(code.length()));
            if (!inName || !Character.isIdentifierIgnorable(c)) {
                code.appendCodePoint(c);
            }
        });
        return code.toString();
    }
}
