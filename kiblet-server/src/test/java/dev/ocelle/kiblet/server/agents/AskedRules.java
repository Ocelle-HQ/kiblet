// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.agents;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import dev.ocelle.kiblet.core.ProjectDesk;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/** What {@code get_rules} gives, for tests that compare something else with it. */
public final class AskedRules {

    private static final Pattern HEAD = Pattern.compile("^(No|\\d+) approved rules? appl");
    /** No line of a value begins like this, because each is indented. */
    private static final Pattern BEFORE_A_RULE = Pattern.compile("\n(?=\nP\\d rule )");
    private static final Pattern END_OF_A_PART = Pattern.compile("\n\nEntries \\d+ to \\d+ of \\d+\\."
            + "(?: NOT COMPLETE: call get_rules again with the same arguments and more=\"([^\"]*)\"\\.)?$");

    private AskedRules() {}

    /**
     * All parts of the answer: each rule as it stands there, with the empty line before it and the exceptions behind
     * it.
     */
    public static List<String> of(ProjectDesk desk, Collection<String> kinds) {
        var rules = new ArrayList<String>();
        var count = "";
        for (var more = ""; more != null;) {
            var named = List.copyOf(kinds);
            var answer = RuleTools.GET_RULES.call(desk,
                    more.isEmpty() ? Map.of("kinds", named) : Map.of("kinds", named, "more", more));
            assertFalse(answer.isError(), answer::text);
            var end = END_OF_A_PART.matcher(answer.text());
            var isPart = end.find();
            more = isPart ? end.group(1) : null;
            var entries = BEFORE_A_RULE.split(isPart ? answer.text().substring(0, end.start()) : answer.text());
            rules.addAll(List.of(entries).subList(1, entries.length));
            var head = HEAD.matcher(entries[0]);
            count = head.find() ? head.group(1) : entries[0];
        }
        assertEquals(rules.isEmpty() ? "No" : String.valueOf(rules.size()), count, "the rules that were found");
        return rules;
    }
}
