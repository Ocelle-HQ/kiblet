// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/**
 * A request for an exception, without its long texts.
 *
 * @param wrong the one break that it asks for, as written; a yes covers only that
 * @param digest finds the same request again; it decides nothing else
 * @param fromBefore whether it was stored before its project last became public
 */
public record ExceptionRequest(ExceptionId id, ProjectId project, VersionId version, Case about, String wrong,
        Identity by, Instant at, String digest, Optional<Answer> answer, Optional<Signed> withdrawn,
        boolean fromBefore) {

    public ExceptionRequest {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(project, "project");
        Objects.requireNonNull(version, "version");
        Objects.requireNonNull(about, "about");
        Objects.requireNonNull(wrong, "wrong");
        Objects.requireNonNull(by, "by");
        Objects.requireNonNull(at, "at");
        Objects.requireNonNull(digest, "digest");
        Objects.requireNonNull(answer, "answer");
        Objects.requireNonNull(withdrawn, "withdrawn");
    }
}
