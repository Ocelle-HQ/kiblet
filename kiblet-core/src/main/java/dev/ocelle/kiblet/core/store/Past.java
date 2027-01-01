// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.store;

import dev.ocelle.kiblet.core.source.SourceKey;
import java.util.Optional;

/**
 * One entry about a record, as {@link SourceChanges#past} gives it.
 *
 * @param source the source that the entry is about
 * @param entry  as it was added
 * @param answer yes or no if {@link OwnerChanges#answer} added the entry, else empty
 */
public record Past(SourceKey source, Noticed entry, Optional<Boolean> answer) {}
