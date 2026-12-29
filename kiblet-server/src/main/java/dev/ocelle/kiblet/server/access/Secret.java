// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.access;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import java.util.Objects;

/** A password, a sign-in or a key as a person or an app gives it. In JSON it is a text. Its text form shows nothing. */
public record Secret(@JsonValue String text) {

    @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
    public Secret {
        Objects.requireNonNull(text, "text");
    }

    @Override
    public String toString() {
        return "Secret[]";
    }
}
