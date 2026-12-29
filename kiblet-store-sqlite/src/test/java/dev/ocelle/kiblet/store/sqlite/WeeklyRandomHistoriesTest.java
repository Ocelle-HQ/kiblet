// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.sqlite;

import org.junit.jupiter.api.Tag;

@Tag("weekly")
class WeeklyRandomHistoriesTest extends SqliteRandomHistoriesTest {

    @Override
    protected int histories() {
        return 20_000;
    }
}
