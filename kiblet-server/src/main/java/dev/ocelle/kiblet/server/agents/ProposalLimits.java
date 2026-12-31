// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.agents;

import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.Limit;
import dev.ocelle.kiblet.core.RuleId;
import java.time.Instant;
import java.time.InstantSource;
import java.util.Optional;

/** How many proposals one key can store in 24 hours, and how many of them for one rule. */
final class ProposalLimits implements Limit {

    private static final int MOST = 200;
    private static final int MOST_VERSIONS = 5;

    private final Window<Identity> proposals;
    private final Window<OfRule> versions;

    private record OfRule(Identity by, RuleId rule) {}

    ProposalLimits(InstantSource clock) {
        proposals = new Window<>(clock, MOST);
        versions = new Window<>(clock, MOST_VERSIONS);
    }

    @Override
    public synchronized void count(Identity by, Optional<RuleId> newVersionOf) {
        var ofRule = newVersionOf.map(rule -> new OfRule(by, rule));
        var full = proposals.fullUntil(by);
        // Of both limits, the one that lasts longer is told.
        ofRule.flatMap(versions::fullUntil).filter(next -> full.isEmpty() || next.isAfter(full.get()))
                .ifPresent(next -> {
                    throw reached(MOST_VERSIONS + " new versions of one rule", next);
                });
        full.ifPresent(next -> {
            throw reached(MOST + " proposals", next);
        });
        proposals.take(by);
        ofRule.ifPresent(versions::take);
    }

    /** How much is held. */
    int size() {
        return proposals.size();
    }

    private static Tools.NotDone reached(String limit, Instant next) {
        return new Tools.NotDone("The limit is reached: one key can store " + limit + " in 24 hours. The next is "
                + "possible at " + next + " (UTC). Nothing was stored. If a report is not finished, do not mark it as "
                + "done.");
    }
}
