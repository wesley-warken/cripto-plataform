package com.cryptostocks;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.fields;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import jakarta.persistence.Entity;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.modulith.core.ApplicationModules;
import org.springframework.web.bind.annotation.RestController;

/**
 * Constitutional Gate G1, G2, G4, G6, G7 architectural verification:
 * - Spring Modulith ApplicationModules.verify() (module boundaries & acyclic graph)
 * - Hexagonal purity of domain packages (zero Spring/JPA/Jackson/HTTP imports)
 * - Absolute ban on binary floating-point (double/float) in domain, ports, events, API, and persistence
 * - Zero @Entity exposure in web controllers
 * - Zero @Autowired field injection
 */
class ArchitectureModularityTest {

    private static JavaClasses importedClasses;

    @BeforeAll
    static void importProductionClasses() {
        importedClasses = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("com.cryptostocks");
    }

    @Test
    @DisplayName("Spring Modulith verifies modular boundaries and acyclic module graph")
    void shouldVerifySpringModulithStructure() {
        ApplicationModules modules = ApplicationModules.of(CryptoStocksApplication.class);
        modules.verify();
    }

    @Test
    @DisplayName("Domain packages must remain pure Java without Spring, JPA, Jackson, or Servlet dependencies")
    void domainPackagesMustNotDependOnFrameworks() {
        noClasses()
            .that().resideInAPackage("..domain..")
            .should().dependOnClassesThat().resideInAnyPackage(
                "org.springframework..",
                "jakarta.persistence..",
                "org.hibernate..",
                "tools.jackson..",
                "com.fasterxml.jackson..",
                "jakarta.servlet..",
                "java.net.http.."
            )
            .allowEmptyShould(true)
            .check(importedClasses);
    }

    @Test
    @DisplayName("Financial, domain, port, API, event, and persistence layers must never use double/float")
    void financialAndDomainLayersMustNotUseDoubleOrFloat() {
        fields()
            .that().areDeclaredInClassesThat().resideInAnyPackage(
                "..domain..",
                "..port..",
                "..api..",
                "..event..",
                "..persistence.."
            )
            .should().notHaveRawType(double.class)
            .andShould().notHaveRawType(Double.class)
            .andShould().notHaveRawType(float.class)
            .andShould().notHaveRawType(Float.class)
            .allowEmptyShould(true)
            .check(importedClasses);

        methods()
            .that().areDeclaredInClassesThat().resideInAnyPackage(
                "..domain..",
                "..port..",
                "..api..",
                "..event..",
                "..persistence.."
            )
            .should().notHaveRawReturnType(double.class)
            .andShould().notHaveRawReturnType(Double.class)
            .andShould().notHaveRawReturnType(float.class)
            .andShould().notHaveRawReturnType(Float.class)
            .allowEmptyShould(true)
            .check(importedClasses);
    }

    @Test
    @DisplayName("Web controllers must never depend on or expose JPA @Entity classes")
    void webControllersMustNotDependOnJpaEntities() {
        noClasses()
            .that().areAnnotatedWith(RestController.class)
            .or().resideInAPackage("..adapter.in.web..")
            .should().dependOnClassesThat().areAnnotatedWith(Entity.class)
            .allowEmptyShould(true)
            .check(importedClasses);
    }

    @Test
    @DisplayName("Field injection via @Autowired is strictly prohibited (constructor injection only)")
    void noAutowiredFieldInjection() {
        fields()
            .should().notBeAnnotatedWith(Autowired.class)
            .allowEmptyShould(true)
            .check(importedClasses);
    }

    @Test
    @DisplayName("Top-level modules must be free of cyclic dependencies")
    void topLevelModulesMustBeAcyclic() {
        slices()
            .matching("com.cryptostocks.(*)..")
            .should().beFreeOfCycles()
            .check(importedClasses);
    }

    @Test
    @DisplayName("JPA entities must reside strictly in persistence adapter packages")
    void jpaEntitiesMustResideInPersistencePackages() {
        classes()
            .that().areAnnotatedWith(Entity.class)
            .should().resideInAPackage("..persistence..")
            .allowEmptyShould(true)
            .check(importedClasses);
    }
}
