// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.store;

import dev.ocelle.kiblet.core.source.SourceKey;
import java.util.Objects;

/**
 * The last report of one record, as a project's desk may work with it. The core never passes this type on. It gives
 * no person and no other project's mark.
 *
 * <p>Shared: {@code reported} is the last entry of the record with a report, {@code newest} its last entry. Both
 * come as stored; the core holds reports back and never passes a question to a project. Of the reasons it passes on
 * only those of a decision that counts because a person said so, in {@link dev.ocelle.kiblet.core.WaitingReport}.
 * {@code dealtWith} is true if {@code reported} has a mark of this asker or of the owner.
 */
public record VisibleReport(SourceKey source, Noticed reported, Noticed newest, boolean dealtWith) {

    public VisibleReport {
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(reported, "reported");
        Objects.requireNonNull(newest, "newest");
    }
}
