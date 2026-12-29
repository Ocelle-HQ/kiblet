// SPDX-License-Identifier: EUPL-1.2
package com.example.memorystore;

import dev.ocelle.kiblet.core.Answer;
import dev.ocelle.kiblet.core.PublicPermission;
import dev.ocelle.kiblet.core.Rule;
import dev.ocelle.kiblet.core.RuleId;
import dev.ocelle.kiblet.core.State;
import dev.ocelle.kiblet.core.Version;
import dev.ocelle.kiblet.core.VersionId;
import dev.ocelle.kiblet.core.store.Act;
import dev.ocelle.kiblet.core.store.Effect;
import dev.ocelle.kiblet.core.store.Entry;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** The rules that the history gives. It reads the entries once, when it is made. */
final class RuleBook {

    private final Map<VersionId, State> states = new HashMap<>();
    private final Set<VersionId> inForceOnce = new HashSet<>();
    private final Map<VersionId, Answer> answers = new HashMap<>();
    private final Map<VersionId, PublicPermission> permissions = new HashMap<>();
    private final List<Rule> rules;

    RuleBook(List<Entry> entries) {
        for (var entry : entries) {
            entry.act().effects().forEach(this::note);
            noteAnswerOrPermission(entry);
        }
        // A later entry can change a version, so the versions are built after all entries are read.
        rules = rulesOf(entries);
    }

    List<Rule> rules() {
        return rules;
    }

    boolean wasEverInForce(Rule rule) {
        return rule.versions().stream().anyMatch(version -> inForceOnce.contains(version.id()));
    }

    /** The newest effect on a version is its state. */
    private void note(Effect effect) {
        states.put(effect.version(), effect.state());
        if (effect.state() == State.IN_FORCE) {
            inForceOnce.add(effect.version());
        }
    }

    private void noteAnswerOrPermission(Entry entry) {
        switch (entry.act()) {
            case Act.Approved yes -> answers.put(yes.version(), new Answer(true, entry.by(), entry.at()));
            case Act.Rejected no -> answers.put(no.version(), new Answer(false, entry.by(), entry.at()));
            case Act.AllowedInPublic allowed ->
                    permissions.put(allowed.version(), new PublicPermission(entry.by(), entry.at()));
            default -> {
                // Other acts give no answer and no permission.
            }
        }
    }

    private List<Rule> rulesOf(List<Entry> entries) {
        var versions = new LinkedHashMap<RuleId, List<Version>>();
        for (var entry : entries) {
            if (entry.act() instanceof Act.Proposed proposed) {
                versions.computeIfAbsent(proposed.rule(), id -> new ArrayList<>()).add(version(entry, proposed));
            }
        }
        return versions.entrySet().stream().map(rule -> new Rule(rule.getKey(), rule.getValue())).toList();
    }

    /** Who proposed it, when and for which project stand in the entry that proposed it. */
    private Version version(Entry entry, Act.Proposed proposed) {
        var id = proposed.version();
        return new Version(id, proposed.number(), proposed.content(), entry.by(), entry.at(), entry.project(),
                states.get(id), Optional.ofNullable(answers.get(id)), Optional.ofNullable(permissions.get(id)));
    }
}
