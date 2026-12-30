// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.tests;

import dev.ocelle.kiblet.core.Content;
import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.Kiblet;
import dev.ocelle.kiblet.core.Limit;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.RuleId;
import dev.ocelle.kiblet.core.VersionId;
import dev.ocelle.kiblet.core.WorkKind;
import java.util.Optional;
import java.util.Set;

/** One call of a random history that wants to change something. No project means that the owner is asked. */
sealed interface Step {

    /** The reply of a change that returns nothing. */
    String DONE = "done";

    /** A project's proposal is made with a limit, because only that reply says whether it was stored. */
    Limit NO_LIMIT = (_, _) -> { };

    /** Makes the call. A refusal is thrown. */
    Object perform(Kiblet kiblet);

    record MakeProject(Identity by, ProjectId id, String name, Set<WorkKind> kinds) implements Step {
        @Override
        public Object perform(Kiblet kiblet) {
            kiblet.forOwner(by).makeProject(id, name, kinds);
            return DONE;
        }
    }

    record ChangeProject(Identity by, ProjectId id, String name, Set<WorkKind> kinds) implements Step {
        @Override
        public Object perform(Kiblet kiblet) {
            kiblet.forOwner(by).changeProject(id, name, kinds);
            return DONE;
        }
    }

    record SetPublic(Identity by, ProjectId id, boolean isPublic) implements Step {
        @Override
        public Object perform(Kiblet kiblet) {
            kiblet.forOwner(by).setPublic(id, isPublic);
            return DONE;
        }
    }

    record ProposeRule(Identity by, Optional<ProjectId> asker, Content content) implements Step {
        @Override
        public Object perform(Kiblet kiblet) {
            return asker.isPresent()
                    ? kiblet.forProject(asker.get(), by).proposeRule(content, NO_LIMIT)
                    : kiblet.forOwner(by).proposeRule(content);
        }
    }

    record ProposeVersion(Identity by, Optional<ProjectId> asker, RuleId rule, Content content) implements Step {
        @Override
        public Object perform(Kiblet kiblet) {
            return asker.isPresent()
                    ? kiblet.forProject(asker.get(), by).proposeVersion(rule, content, NO_LIMIT)
                    : kiblet.forOwner(by).proposeVersion(rule, content);
        }
    }

    record AnswerVersion(Identity by, VersionId version, boolean yes) implements Step {
        @Override
        public Object perform(Kiblet kiblet) {
            var desk = kiblet.forOwner(by);
            if (yes) {
                desk.yes(version);
            } else {
                desk.no(version);
            }
            return DONE;
        }
    }

    record Withdraw(Identity by, VersionId version) implements Step {
        @Override
        public Object perform(Kiblet kiblet) {
            kiblet.forOwner(by).withdraw(version);
            return DONE;
        }
    }

    record AllowInPublic(Identity by, VersionId version) implements Step {
        @Override
        public Object perform(Kiblet kiblet) {
            kiblet.forOwner(by).allowInPublic(version);
            return DONE;
        }
    }
}
