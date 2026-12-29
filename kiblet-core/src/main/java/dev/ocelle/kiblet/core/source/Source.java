// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.source;

import java.util.Objects;
import java.util.Optional;

/**
 * A source as the operator has set it now. Only its key is ever stored.
 *
 * @param publicProjects whether public projects get its reports, also the older ones
 */
public record Source(SourceKey key, boolean publicProjects, Optional<LinkForm> links) {

    public Source {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(links, "links");
    }

    /** A link to exactly this text. Without a form it is the address, the revision and the file. */
    public String link(String revision, String file) {
        return links.map(form -> form.link(revision, file))
                .orElseGet(() -> key.address() + " " + revision + " " + file);
    }
}
