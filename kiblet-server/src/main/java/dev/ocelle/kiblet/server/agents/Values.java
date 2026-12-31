// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.agents;

import java.util.regex.Pattern;

/** A value of a rule as an agent gets it, so that no line of it can be taken for a rule or for words of Kiblet. */
final class Values {

    /** CRLF as one, LF, CR, VT, FF, NEL, U+2028 and U+2029. */
    private static final Pattern LINE_END = Pattern.compile("\\R");

    private Values() {}

    /** Every further line begins with two spaces; all characters of the value stay. */
    static String indented(String value) {
        return LINE_END.matcher(value).replaceAll("$0  ");
    }
}
