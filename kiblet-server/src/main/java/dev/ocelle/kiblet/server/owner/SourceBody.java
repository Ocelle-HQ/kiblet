// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.owner;

import dev.ocelle.kiblet.core.SourceView;
import java.time.Instant;
import java.util.List;
import java.util.Locale;

/** A source as the file calls it: what was read last and what is wrong. */
record SourceBody(String name, String revision, Instant readSince, String failure, Instant failingSince,
        List<Message> messages) {

    /** A file that gives no record. */
    record Message(String file, String reason) {}

    static SourceBody of(SourceView source) {
        return new SourceBody(source.name(), source.revision().orElse(null), source.readSince().orElse(null),
                source.failure().map(SourceBody::code).orElse(null), source.failingSince().orElse(null),
                source.messages().stream()
                        .map(message -> new Message(message.file(), code(message.fault()))).toList());
    }

    /** A value of the core as the file writes it, such as {@code no-branch}. */
    static String code(Enum<?> value) {
        return value.name().toLowerCase(Locale.ROOT).replace('_', '-');
    }
}
