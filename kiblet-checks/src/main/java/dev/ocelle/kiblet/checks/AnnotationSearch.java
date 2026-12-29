// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.checks;

import java.util.BitSet;

/**
 * Finds a word in the names of annotations. Java allows white space and comments between the parts of a name.
 * Both loops read the text once, from its end, so the time grows only with the length of the text.
 */
final class AnnotationSearch {

    private AnnotationSearch() {
    }

    /** Whether the last part of the name of an annotation contains the word. */
    static boolean finds(String word, String code) {
        var next = skipGaps(code);
        var namesWithWord = new BitSet();
        var partEnd = code.length();
        var partHasWord = false;
        for (var i = code.length() - 1; i >= 0; i--) {
            if (isNamePart(code.charAt(i))) {
                partHasWord |= code.startsWith(word, i);
                var afterPart = next[partEnd];
                namesWithWord.set(i, code.startsWith(".", afterPart)
                        ? namesWithWord.get(next[afterPart + 1])
                        : partHasWord);
            } else if (code.charAt(i) == '@' && namesWithWord.get(next[i + 1])) {
                return true;
            } else {
                partEnd = i;
                partHasWord = false;
            }
        }
        return false;
    }

    /** For each position, the first one from there that is not in white space or a comment. */
    private static int[] skipGaps(String code) {
        var next = new int[code.length() + 1];
        next[code.length()] = code.length();
        var lineEnd = code.length();
        var commentEnd = code.length();
        for (var i = code.length() - 1; i >= 0; i--) {
            var c = code.charAt(i);
            if (c == '\n' || c == '\r') {
                lineEnd = i;
            }
            if (Character.isWhitespace(c)) {
                next[i] = next[i + 1];
            } else if (code.startsWith("//", i)) {
                next[i] = next[lineEnd];
            } else if (code.startsWith("/*", i)) {
                next[i] = next[commentEnd];
            } else {
                next[i] = i;
            }
            // Set for the next round, because the star of "/*" cannot also end the comment.
            if (code.startsWith("*/", i + 1)) {
                commentEnd = i + 3;
            }
        }
        return next;
    }

    private static boolean isNamePart(char c) {
        return Character.isJavaIdentifierPart(c) || Character.isSurrogate(c);
    }
}
