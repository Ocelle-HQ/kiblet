// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.access;

import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.access.AgentKey;
import dev.ocelle.kiblet.core.access.SignIn;

/** Who sent a request that got in: the owner or one key, never both. */
public sealed interface Asker {

    /** As it stands in the history of the rules. */
    Identity identity();

    record Owner(String name, SignIn signIn) implements Asker {
        @Override
        public Identity identity() {
            return new Identity(name, Identity.Kind.PERSON);
        }
    }

    record Agent(AgentKey key) implements Asker {
        @Override
        public Identity identity() {
            return new Identity(nameInHistory(key), Identity.Kind.AGENT);
        }
    }

    /** The identifier tells keys with the same name apart, also after the access file is lost. */
    static String nameInHistory(AgentKey key) {
        return key.name() + " (" + key.id() + ")";
    }
}
