// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import java.util.Objects;

/**
 * One piece of work at one place, both as the agent wrote them. White space is what Unicode calls a space, and the
 * tab.
 */
public record Case(String work, String place) {

    public Case {
        Objects.requireNonNull(work, "work");
        Objects.requireNonNull(place, "place");
    }

    /** Whether an exception for one is an exception for the other. In doubt it is not. */
    public boolean isSame(Case other) {
        return comparedWork().equals(other.comparedWork()) && isSamePlace(other);
    }

    public boolean isSamePlace(Case other) {
        return comparedPlace().equals(other.comparedPlace());
    }

    /** The work in the form in which it is compared: a row of white space inside it is one space. */
    String comparedWork() {
        return withoutOuterSpace(work).replaceAll("[\\p{Z}\\t]+", " ");
    }

    String comparedPlace() {
        return withoutOuterSpace(place);
    }

    private static String withoutOuterSpace(String text) {
        var start = 0;
        var end = text.length();
        while (start < end && isWhiteSpace(text.charAt(start))) {
            start++;
        }
        while (start < end && isWhiteSpace(text.charAt(end - 1))) {
            end--;
        }
        return text.substring(start, end);
    }

    /** The same characters as in the pattern above. */
    private static boolean isWhiteSpace(char character) {
        return Character.isSpaceChar(character) || character == '\t';
    }
}
