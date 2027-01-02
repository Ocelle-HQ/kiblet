// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.sqlite;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.store.Store;
import dev.ocelle.kiblet.store.tests.MapContract;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.List;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SqliteMapTest extends MapContract {

    @TempDir
    Path temp;

    @Override
    protected Supplier<Store> newPlace() {
        return () -> SqliteStore.open(temp.resolve("kiblet.db"));
    }

    /** A row of a version or an entry has its texts, which can be gigabytes together. An index has none. */
    @Test
    void noAnswerReadsTheTexts() throws SQLException {
        // The rest is found for one version at a time, and only the versions of one rule are put in order.
        assertEquals(List.of("SCAN p USING INDEX proposal_by_rule", "CORRELATED SCALAR SUBQUERY 1",
                "SEARCH e USING PRIMARY KEY (version=?)", "CORRELATED SCALAR SUBQUERY 2",
                "SEARCH i USING PRIMARY KEY (version=?)", "USE TEMP B-TREE FOR LAST TERM OF ORDER BY"),
                plan(SqliteMap.VERSIONS));
        var lastEntry = plan(SqliteMap.LAST_ENTRY);
        assertTrue(lastEntry.stream().anyMatch(step -> step.contains("r USING COVERING INDEX record_entry_by_record")),
                lastEntry::toString);
    }

    /** One look by the key for each link of a current version: a pass over all versions would come for each of them. */
    @Test
    void theRuleOfWhichAPartIsReplacedIsFoundByItsVersion() throws SQLException {
        assertEquals(List.of("SEARCH l USING PRIMARY KEY (version=?)", "SEARCH p USING PRIMARY KEY (version=?)"),
                plan(SqliteMap.REPLACED_IN_PART));
    }

    /** A project can have 50,000 items, and the list needs the first of them only. */
    @Test
    void theItemsWithoutARuleAreNotPutInOrderFirst() throws SQLException {
        assertEquals(List.of(), plan(SqliteMap.ITEMS_BEFORE).stream().filter(step -> step.contains("TEMP B-TREE"))
                .toList());
    }

    private List<String> plan(String sql) throws SQLException {
        return ItemsTest.plan(temp.resolve("kiblet.db"), sql);
    }
}
