package dev.orderflow.architecture;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;

class ArchitectureTest {

    private static final String ROOT = "dev.orderflow";
    private static final JavaClasses PRODUCTION = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages(ROOT);
    private static final JavaClasses BAD_EXAMPLES = new ClassFileImporter().importPackages("archfixture");

    @Test
    void domainIsPureJava() {
        ArchitectureRules.domainIsPureJava(ROOT).check(PRODUCTION);
    }

    @Test
    void applicationKnowsOnlyTheDomain() {
        ArchitectureRules.applicationKnowsOnlyTheDomain(ROOT).check(PRODUCTION);
    }

    @Test
    void drivingAdaptersGoThroughUseCases() {
        ArchitectureRules.drivingAdaptersGoThroughUseCases(ROOT).check(PRODUCTION);
    }

    @Test
    void drivenAdaptersOnlyImplementPorts() {
        ArchitectureRules.drivenAdaptersOnlyImplementPorts(ROOT).check(PRODUCTION);
    }

    @Test
    void sqlStaysInPersistence() {
        ArchitectureRules.sqlStaysInPersistence(ROOT).check(PRODUCTION);
    }

    @Test
    void noPackageCycles() {
        ArchitectureRules.noPackageCycles(ROOT).check(PRODUCTION);
    }

    /** A rule that never fails proves nothing: these classes break each boundary on purpose. */
    @Test
    void theRulesCatchViolations() {
        assertThatThrownBy(() -> ArchitectureRules.domainIsPureJava("archfixture").check(BAD_EXAMPLES))
                .isInstanceOf(AssertionError.class).hasMessageContaining("DomainUsingSpring");
        assertThatThrownBy(() -> ArchitectureRules.applicationKnowsOnlyTheDomain("archfixture").check(BAD_EXAMPLES))
                .isInstanceOf(AssertionError.class).hasMessageContaining("UseCaseUsingAnAdapter");
        assertThatThrownBy(() -> ArchitectureRules.drivingAdaptersGoThroughUseCases("archfixture").check(BAD_EXAMPLES))
                .isInstanceOf(AssertionError.class).hasMessageContaining("ControllerUsingPersistence");
    }
}
