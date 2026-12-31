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
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** One call of a random history that wants to change something. No project means that the owner is asked. */
sealed interface Step {

    /** The reply of a change that returns nothing. */
    String DONE = "done";

    /**
     * A project's proposal is made with a limit, because only that reply says whether it was stored and what may look
     * alike.
     */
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

    /** Only a project sends search words. */
    record ProposeRule(Identity by, Optional<ProjectId> asker, Content content, List<String> searchWords)
            implements Step {
        @Override
        public Object perform(Kiblet kiblet) {
            return asker.isPresent()
                    ? kiblet.forProject(asker.get(), by).proposeRule(content, searchWords, NO_LIMIT)
                    : kiblet.forOwner(by).proposeRule(content);
        }
    }

    /** As {@link ProposeRule}. */
    record ProposeVersion(Identity by, Optional<ProjectId> asker, RuleId rule, Content content,
            List<String> searchWords) implements Step {
        @Override
        public Object perform(Kiblet kiblet) {
            return asker.isPresent()
                    ? kiblet.forProject(asker.get(), by).proposeVersion(rule, content, searchWords, NO_LIMIT)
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

    /** A yes with the words about the public project, or, with false, without them. */
    record AnswerShown(Identity by, VersionId version, boolean shownPublic) implements Step {
        @Override
        public Object perform(Kiblet kiblet) {
            kiblet.forOwner(by).yes(version, shownPublic);
            return DONE;
        }
    }

    record NoToMany(Identity by, List<VersionId> versions) implements Step {
        @Override
        public Object perform(Kiblet kiblet) {
            return kiblet.forOwner(by).no(versions);
        }
    }

    record WriteAndApprove(Identity by, VersionId id, Optional<RuleId> rule, Optional<VersionId> seenInForce,
            Content content, boolean shownPublic) implements Step {
        @Override
        public Object perform(Kiblet kiblet) {
            return kiblet.forOwner(by).writeAndApprove(id, rule, seenInForce, content, shownPublic);
        }
    }
}
