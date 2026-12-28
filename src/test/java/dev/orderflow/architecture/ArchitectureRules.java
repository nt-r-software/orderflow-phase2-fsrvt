package dev.orderflow.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.lang.ArchRule;

/** The dependency rule, as executable checks. Parameterised so it can be run against bad examples too. */
final class ArchitectureRules {

    static ArchRule domainIsPureJava(String root) {
        return classes().that().resideInAPackage(root + ".domain..")
                .should().onlyDependOnClassesThat().resideInAnyPackage(root + ".domain..", "java..");
    }

    static ArchRule applicationKnowsOnlyTheDomain(String root) {
        return classes().that().resideInAPackage(root + ".application..")
                .should().onlyDependOnClassesThat()
                .resideInAnyPackage(root + ".application..", root + ".domain..", "java..");
    }

    static ArchRule drivingAdaptersGoThroughUseCases(String root) {
        return noClasses().that().resideInAPackage(root + ".adapter.in..")
                .should().dependOnClassesThat()
                .resideInAnyPackage(root + ".adapter.out..", root + ".application.port..", root + ".config..");
    }

    static ArchRule drivenAdaptersOnlyImplementPorts(String root) {
        return noClasses().that().resideInAPackage(root + ".adapter.out..")
                .should().dependOnClassesThat()
                .resideInAnyPackage(root + ".adapter.in..", root + ".config..");
    }

    static ArchRule sqlStaysInPersistence(String root) {
        return noClasses().that().resideOutsideOfPackage(root + ".adapter.out.persistence..")
                .should().dependOnClassesThat().resideInAnyPackage("java.sql..", "org.springframework.jdbc..");
    }

    static ArchRule noPackageCycles(String root) {
        return slices().matching(root + ".(**)").should().beFreeOfCycles();
    }

    private ArchitectureRules() {
    }
}
