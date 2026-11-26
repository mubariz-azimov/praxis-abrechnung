package de.praxis.claim.architecture;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

/** Enforces the rules from docs/architecture-constraints.md, section 2. */
@AnalyzeClasses(packages = "de.praxis.claim", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    @ArchTest
    static final ArchRule domainDependsOnNothing = classes()
            .that().resideInAPackage("..claim.domain..")
            .should().onlyDependOnClassesThat().resideInAnyPackage("java..", "..claim.domain..")
            .as("domain depends only on the JDK");

    @ArchTest
    static final ArchRule applicationUsesOnlyDomainAndTransactions = classes()
            .that().resideInAPackage("..claim.application..")
            .should().onlyDependOnClassesThat().resideInAnyPackage(
                    "java..",
                    "..claim.domain..",
                    "..claim.application..",
                    "org.springframework.stereotype..",
                    "org.springframework.transaction.annotation..")
            .as("application depends only on domain, the JDK and Spring stereotypes/transactions");

    @ArchTest
    static final ArchRule adaptersDoNotDependOnEachOther = slices()
            .matching("de.praxis.claim.adapter.(*).(*)..")
            .should().notDependOnEachOther();

    @ArchTest
    static final ArchRule adaptersUsePortsNotServices = noClasses()
            .that().resideInAPackage("..claim.adapter..")
            .should().dependOnClassesThat().resideInAPackage("..claim.application.service..")
            .as("adapters talk to the application only through ports");

    @ArchTest
    static final ArchRule noPackageCycles = slices()
            .matching("de.praxis.claim.(**)")
            .should().beFreeOfCycles();
}
