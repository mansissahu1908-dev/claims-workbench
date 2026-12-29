package com.protectyou.claims.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import jakarta.persistence.Entity;

/** Keeps the package-by-feature layering from eroding. */
@AnalyzeClasses(packages = "com.protectyou.claims", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    @ArchTest
    static final ArchRule controllersUseServicesNotRepositories = noClasses()
            .that().resideInAPackage("..controller..")
            .should().dependOnClassesThat().resideInAPackage("..repository..");

    @ArchTest
    static final ArchRule entitiesStayOutOfTheWebLayer = noClasses()
            .that().resideInAnyPackage("..controller..", "..dto..")
            .should().dependOnClassesThat().areAnnotatedWith(Entity.class);

    @ArchTest
    static final ArchRule servicesDoNotKnowControllers = noClasses()
            .that().resideInAPackage("..service..")
            .should().dependOnClassesThat().resideInAPackage("..controller..");

    @ArchTest
    static final ArchRule claimRepositoriesArePrivateToClaim = repositoriesArePrivateTo("claim");

    @ArchTest
    static final ArchRule adjusterRepositoryIsPrivateToAdjuster = repositoriesArePrivateTo("adjuster");

    @ArchTest
    static final ArchRule documentRepositoryIsPrivateToDocument = repositoriesArePrivateTo("document");

    @ArchTest
    static final ArchRule messagingRepositoriesArePrivateToMessaging = repositoriesArePrivateTo("messaging");

    @ArchTest
    static final ArchRule onlyInterfacesOfServicesAreUsed = noClasses()
            .that().haveNameNotMatching(".*ServiceImpl(\\$.*)?")   // an Impl and its nested classes
            .should().dependOnClassesThat().haveSimpleNameEndingWith("ServiceImpl");

    private static ArchRule repositoriesArePrivateTo(String feature) {
        return noClasses()
                .that().resideOutsideOfPackage("com.protectyou.claims." + feature + "..")
                .should().dependOnClassesThat()
                .resideInAPackage("com.protectyou.claims." + feature + ".repository..");
    }
}
