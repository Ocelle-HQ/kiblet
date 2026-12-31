// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import static java.util.Objects.requireNonNull;

import dev.ocelle.kiblet.core.source.EntryId;
import dev.ocelle.kiblet.core.source.QuestionId;
import dev.ocelle.kiblet.core.source.SourceKey;
import java.util.Optional;
import java.util.Set;

/** Why something is refused, as data. No record names anything that the asker did not send or may not see. */
public sealed interface Reason {

    enum Field {
        TEXT, REASON, SOURCE, PART, PATHS, KINDS, LINKS, SEARCH_WORDS, PROJECT_NAME, IDENTITY_NAME,
        WORK, PLACE, WRONG, SIDE_EFFECTS, REFUTATION
    }

    /** The position counts code points from 1. */
    record BadCharacter(Field field, int position, int codePoint) implements Reason {
        public BadCharacter {
            requireNonNull(field);
        }
    }

    record TooLong(Field field, int limit) implements Reason {
        public TooLong {
            requireNonNull(field);
        }
    }

    record TooMany(Field field, int limit) implements Reason {
        public TooMany {
            requireNonNull(field);
        }
    }

    record Blank(Field field) implements Reason {
        public Blank {
            requireNonNull(field);
        }
    }

    record BadPath(String path) implements Reason {
        public BadPath {
            requireNonNull(path);
        }
    }

    /** All parts of a content together, in {@code char}s; {@code TooLong} is about one of them, in code points. */
    record ProposalTooLong(int limit) implements Reason {}

    /** The proposals of the project that it sees as waiting, with this one, in {@code char}s. */
    record TooMuchNotApproved(int limit) implements Reason {}

    record NotAPerson() implements Reason {}

    record UnknownProject(ProjectId project) implements Reason {
        public UnknownProject {
            requireNonNull(project);
        }
    }

    record ProjectExists(ProjectId project) implements Reason {
        public ProjectExists {
            requireNonNull(project);
        }
    }

    /** The kinds are the project's own list. */
    record UnknownKinds(Set<WorkKind> kinds) implements Reason {
        public UnknownKinds {
            kinds = Set.copyOf(kinds);
        }
    }

    record UnknownRule(RuleId rule) implements Reason {
        public UnknownRule {
            requireNonNull(rule);
        }
    }

    record UnknownVersion(VersionId version) implements Reason {
        public UnknownVersion {
            requireNonNull(version);
        }
    }

    record ReachNotAllowed() implements Reason {}

    record NewVersionsFromOwner() implements Reason {}

    /** The rule has so many versions that only the owner adds another one. */
    record TooManyVersions() implements Reason {}

    record Unchanged() implements Reason {}

    record OwnRule() implements Reason {}

    record NotInForce(VersionId version) implements Reason {
        public NotInForce {
            requireNonNull(version);
        }
    }

    record ReachNotCovered(VersionId version) implements Reason {
        public ReachNotCovered {
            requireNonNull(version);
        }
    }

    record NotTheVersionInForce(Optional<VersionId> inForce) implements Reason {
        public NotTheVersionInForce {
            requireNonNull(inForce);
        }
    }

    record AlreadyAnswered(Answer answer, Optional<VersionId> newest) implements Reason {
        public AlreadyAnswered {
            requireNonNull(answer);
            requireNonNull(newest);
        }
    }

    record NotNewest(VersionId newest) implements Reason {
        public NotNewest {
            requireNonNull(newest);
        }
    }

    record RuleWithdrawn() implements Reason {}

    record RuleReplaced() implements Reason {}

    record AlreadyAllowed() implements Reason {}

    record UnknownReport(EntryId report) implements Reason {
        public UnknownReport {
            requireNonNull(report);
        }
    }

    record UnknownSource(SourceKey source) implements Reason {
        public UnknownSource {
            requireNonNull(source);
        }
    }

    record UnknownQuestion(QuestionId question) implements Reason {
        public UnknownQuestion {
            requireNonNull(question);
        }
    }

    record RecordChanged() implements Reason {}

    record QuestionAnswered(Answer answer) implements Reason {
        public QuestionAnswered {
            requireNonNull(answer);
        }
    }

    record VersionExists(VersionId version) implements Reason {
        public VersionExists {
            requireNonNull(version);
        }
    }

    record NeedsSeparateYes() implements Reason {}

    /** There is none, or the project may not see it. */
    record UnknownExceptionRequest(ExceptionId request) implements Reason {
        public UnknownExceptionRequest {
            requireNonNull(request);
        }
    }

    /** {@code withdrawn}: the answer was a yes, and it was taken back. */
    record ExceptionAnswered(Answer answer, boolean withdrawn) implements Reason {
        public ExceptionAnswered {
            requireNonNull(answer);
        }
    }

    record ExceptionEnded(ExceptionId request) implements Reason {
        public ExceptionEnded {
            requireNonNull(request);
        }
    }

    record ExceptionNotApproved(ExceptionId request) implements Reason {
        public ExceptionNotApproved {
            requireNonNull(request);
        }
    }

    /** So many requests of the project wait that no more is stored. */
    record TooManyWaiting(int limit) implements Reason {}
}
