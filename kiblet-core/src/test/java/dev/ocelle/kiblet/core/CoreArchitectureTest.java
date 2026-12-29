// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import static com.tngtech.archunit.base.DescribedPredicate.not;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.belongToAnyOf;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAnyPackage;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.lang.ArchRule;
import dev.ocelle.kiblet.core.example.bad.ReadsConsole;
import dev.ocelle.kiblet.core.example.bad.ReadsFile;
import dev.ocelle.kiblet.core.example.bad.SpringBean;
import org.junit.jupiter.api.Test;

class CoreArchitectureTest {

    /** The core uses only itself and Java packages that do no I/O. */
    private static final ArchRule ONLY_PURE_JAVA = classes().should().onlyDependOnClassesThat(
            resideInAnyPackage(
                    "dev.ocelle.kiblet.core..",
                    "java.lang",
                    "java.lang.annotation",
                    "java.lang.invoke",
                    "java.lang.runtime",
                    "java.util",
                    "java.util.concurrent..",
                    "java.util.function",
                    "java.util.regex",
                    "java.util.stream",
                    "java.time..",
                    "java.math")
                    // These are in allowed packages but reach files, processes, the console or a log.
                    .and(not(belongToAnyOf(
                            ProcessBuilder.class, Process.class, ProcessHandle.class, Runtime.class,
                            IO.class, System.Logger.class,
                            java.util.Formatter.class, java.util.Scanner.class,
                            java.util.ResourceBundle.class, java.util.ServiceLoader.class))));

    @Test
    void theCoreFollowsTheRule() {
        // By location, so that every production class of the module counts, whatever its package.
        ONLY_PURE_JAVA.check(new ClassFileImporter()
                .importUrl(ProjectId.class.getProtectionDomain().getCodeSource().getLocation()));
    }

    @Test
    void springIsRefused() {
        assertRefused(SpringBean.class, "org.springframework.stereotype.Component");
    }

    @Test
    void readingAFileIsRefused() {
        assertRefused(ReadsFile.class, "java.nio.file.Files");
    }

    @Test
    void readingTheConsoleIsRefused() {
        assertRefused(ReadsConsole.class, "java.util.Scanner");
    }

    @Test
    void aPlainClassPasses() {
        ONLY_PURE_JAVA.check(new ClassFileImporter().importPackages("dev.ocelle.kiblet.core.example.good"));
    }

    private static void assertRefused(Class<?> example, String forbidden) {
        var classes = new ClassFileImporter().importClasses(example);

        var message = assertThrows(AssertionError.class, () -> ONLY_PURE_JAVA.check(classes)).getMessage();

        assertTrue(message.contains(example.getName()), message);
        assertTrue(message.contains(forbidden), message);
    }
}
