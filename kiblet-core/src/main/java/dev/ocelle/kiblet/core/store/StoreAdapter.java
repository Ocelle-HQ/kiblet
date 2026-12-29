// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.store;

import java.util.Optional;
import java.util.function.Function;

/**
 * One kind of storage. It is announced in {@code META-INF/services} and has a public constructor without
 * parameters.
 *
 * <p>The constructor and {@link #name} do nothing else: no file, no connection, no thread. Kiblet calls them for
 * every adapter it finds.
 * <p>Kiblet closes the store when it ends.
 */
public interface StoreAdapter {

    /**
     * Always the same: 1 to 63 characters, only a-z, 0-9 and hyphens, with a letter or digit first and last.
     * {@code sqlite} is taken.
     */
    String name();

    /**
     * Called once, and only for the chosen adapter. Returns a store that is ready, or throws. The message of what
     * it throws is shown to the operator, so it holds no secret.
     *
     * @param settings gives the value of any setting of the server by its full name, or nothing. An adapter uses
     *     names with a prefix of its own, for example {@code acme.url}.
     */
    Store open(Function<String, Optional<String>> settings);
}
