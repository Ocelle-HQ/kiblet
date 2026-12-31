// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.charter;

import static com.tngtech.archunit.base.DescribedPredicate.not;
import static com.tngtech.archunit.core.domain.JavaAccess.Predicates.target;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.assignableTo;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.belongToAnyOf;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage;
import static com.tngtech.archunit.core.domain.properties.HasName.Predicates.name;
import static com.tngtech.archunit.core.domain.properties.HasOwner.Predicates.With.owner;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import dev.ocelle.kiblet.core.Kiblet;
import dev.ocelle.kiblet.core.OwnerDesk;
import dev.ocelle.kiblet.core.ProjectDesk;
import dev.ocelle.kiblet.core.store.StoreFailed;
import dev.ocelle.kiblet.server.KibletServer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;

/** What goes into a charter comes only from the answer that {@code get_rules} gives, too. */
@Execution(ExecutionMode.CONCURRENT)
class CharterArchitectureTest {

    private static final String CHARTER = "dev.ocelle.kiblet.server.charter..";

    /** By location, so that every production class of the module counts. */
    private static final JavaClasses ALL = new ClassFileImporter()
            .importUrl(KibletServer.class.getProtectionDomain().getCodeSource().getLocation());

    @Test
    void theCharterNeverSeesKibletOrTheDeskOfTheOwner() {
        noClasses().that().resideInAPackage(CHARTER)
                .should().dependOnClassesThat(belongToAnyOf(Kiblet.class, OwnerDesk.class))
                .check(ALL);
    }

    @Test
    void theCharterKnowsOfTheStoreOnlyThatItFailed() {
        noClasses().that().resideInAPackage(CHARTER)
                .should().dependOnClassesThat(resideInAPackage("dev.ocelle.kiblet.core.store..")
                        .and(not(belongToAnyOf(StoreFailed.class))))
                .check(ALL);
    }

    @Test
    void theCharterAsksAProjectOnlyForItsRules() {
        noClasses().that().resideInAPackage(CHARTER)
                .should().accessTargetWhere(target(owner(assignableTo(ProjectDesk.class)))
                        .and(target(not(name("rulesFor")))))
                .check(ALL);
    }
}
