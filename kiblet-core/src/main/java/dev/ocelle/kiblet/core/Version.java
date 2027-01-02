// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import dev.ocelle.kiblet.core.map.Item;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * {@code proposedFor} is empty when the owner proposed. {@code searchWords} were sent beside the content, so that the
 * rule is found by them. They are no part of the rule. Nor is {@code madeFrom}: what it was proposed from, each once.
 * The items are only for the owner.
 */
public record Version(VersionId id, int number, Content content, Identity proposer, Instant at,
        Optional<ProjectId> proposedFor, State state,
        Optional<Answer> answer, Optional<PublicPermission> publicPermission,
        List<String> searchWords, List<Item> madeFrom) {

    public Version {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(content, "content");
        Objects.requireNonNull(proposer, "proposer");
        Objects.requireNonNull(at, "at");
        Objects.requireNonNull(proposedFor, "proposedFor");
        Objects.requireNonNull(state, "state");
        Objects.requireNonNull(answer, "answer");
        Objects.requireNonNull(publicPermission, "publicPermission");
        searchWords = List.copyOf(searchWords);
        madeFrom = List.copyOf(new LinkedHashSet<>(madeFrom));
    }

    /** Made from no item. */
    public Version(VersionId id, int number, Content content, Identity proposer, Instant at,
            Optional<ProjectId> proposedFor, State state,
            Optional<Answer> answer, Optional<PublicPermission> publicPermission, List<String> searchWords) {
        this(id, number, content, proposer, at, proposedFor, state, answer, publicPermission, searchWords, List.of());
    }

    /** Without search words, and made from no item. */
    public Version(VersionId id, int number, Content content, Identity proposer, Instant at,
            Optional<ProjectId> proposedFor, State state,
            Optional<Answer> answer, Optional<PublicPermission> publicPermission) {
        this(id, number, content, proposer, at, proposedFor, state, answer, publicPermission, List.of());
    }
}
