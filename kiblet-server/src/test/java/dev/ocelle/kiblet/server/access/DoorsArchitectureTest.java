// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.access;

import static com.tngtech.archunit.core.domain.JavaCall.Predicates.target;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.assignableTo;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.belongToAnyOf;
import static com.tngtech.archunit.core.domain.properties.HasName.Predicates.name;
import static com.tngtech.archunit.core.domain.properties.HasOwner.Predicates.With.owner;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import dev.ocelle.kiblet.core.Kiblet;
import dev.ocelle.kiblet.core.access.AccessStore;
import dev.ocelle.kiblet.server.KibletServer;
import dev.ocelle.kiblet.store.sqlite.SqliteAccessStore;
import org.junit.jupiter.api.Test;

/** Nothing goes past the doors to the rules or to the secrets. */
class DoorsArchitectureTest {

    private static final String SERVER = "dev.ocelle.kiblet.server.";

    /** By location, so that every production class of the module counts. */
    private static final JavaClasses ALL = new ClassFileImporter()
            .importUrl(KibletServer.class.getProtectionDomain().getCodeSource().getLocation());

    @Test
    void anAddressGetsADeskAndNeverKiblet() {
        noClasses().that().resideOutsideOfPackage(SERVER + "access")
                .and().doNotHaveFullyQualifiedName(SERVER + "StoreConfiguration")
                .and().doNotHaveFullyQualifiedName(SERVER + "AccessConfiguration")
                .should().dependOnClassesThat(belongToAnyOf(Kiblet.class))
                .check(ALL);
    }

    /** The commands need the computer that Kiblet runs on. */
    @Test
    void onlyTheCommandsMakeTheOwner() {
        noClasses().that().doNotHaveFullyQualifiedName(SERVER + "Commands")
                .should().callMethodWhere(target(name("makeOwner")).and(target(owner(assignableTo(AccessStore.class)))))
                .check(ALL);
    }

    @Test
    void onlyTheAccessPartTheCommandsAndTheOwnersAddressesUseTheAccessStore() {
        noClasses().that().resideOutsideOfPackages(SERVER + "access", SERVER + "owner")
                .and().doNotHaveFullyQualifiedName(SERVER + "AccessConfiguration")
                .and().doNotHaveFullyQualifiedName(SERVER + "Commands")
                .should().dependOnClassesThat(belongToAnyOf(AccessStore.class, SqliteAccessStore.class))
                .check(ALL);
    }

    @Test
    void thePackagesOfTheServerDoNotUseEachOtherInACircle() {
        slices().matching(SERVER + "(*)..").should().beFreeOfCycles().check(ALL);
    }
}
