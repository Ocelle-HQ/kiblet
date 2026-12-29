// SPDX-License-Identifier: EUPL-1.2
package com.example.memorystore;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.platform.engine.discovery.DiscoverySelectors.selectClass;

import dev.ocelle.kiblet.core.store.Store;
import dev.ocelle.kiblet.store.tests.StoreContract;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.platform.engine.TestExecutionResult;
import org.junit.platform.testkit.engine.EngineTestKit;
import org.junit.platform.testkit.engine.Event;

/** Shows that the shared tests find a mistake: a store that loses its history when it is opened again. */
class WrongStoreTest {

    @Test
    void theSharedTestsFailForAStoreThatForgets() {
        var failures = EngineTestKit.engine("junit-jupiter")
                .selectors(selectClass(Forgetful.class))
                .execute()
                .testEvents()
                .failed()
                .stream()
                .collect(Collectors.toMap(event -> event.getTestDescriptor().getDisplayName(), this::message));

        var message = failures.get("everyKindOfActComesBackWithEveryFieldAfterOpeningAgain()");

        assertNotNull(message, "failed: " + failures.keySet());
        assertTrue(message.contains("history() has the wrong number"), message);
    }

    private String message(Event failure) {
        return failure.getRequiredPayload(TestExecutionResult.class).getThrowable().orElseThrow().getMessage();
    }

    /** The mistake: every opening starts with an empty history. The tag keeps it out of the normal run. */
    @Tag("wrong")
    static class Forgetful extends StoreContract {

        @Override
        protected Supplier<Store> newPlace() {
            return () -> new ExampleStore(new History());
        }
    }
}
