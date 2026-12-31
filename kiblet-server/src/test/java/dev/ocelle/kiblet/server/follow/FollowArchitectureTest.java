// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.follow;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;

import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;

/** So that anything else can follow changes too. */
@Execution(ExecutionMode.CONCURRENT)
class FollowArchitectureTest {

    /** Nothing of charters, HTTP or a framework. */
    @Test
    void theFollowerKnowsOnlyTheCoreAndJava() {
        classes().that().resideInAPackage("dev.ocelle.kiblet.server.follow")
                .should().onlyDependOnClassesThat().resideInAnyPackage("dev.ocelle.kiblet.server.follow",
                        "dev.ocelle.kiblet.core..", "java.lang..", "java.time..", "java.util..")
                .check(new ClassFileImporter().withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                        .importPackages("dev.ocelle.kiblet.server.follow"));
    }
}
