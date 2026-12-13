package com.cryptostocks.radar;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.fields;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import jakarta.persistence.Entity;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Module-specific ArchUnit verification for 002-radar-cripto:
 * - Hexagonal purity of radar.domain (zero Spring, JPA, Jackson, Ta4j, HTTP, or adapter dependencies)
 * - Zero binary floating-point (double/float) in domain, api, application, persistence, and indicator adapter
 * - Zero DoubleNum usage anywhere in radar
 * - Zero JPA @Entity exposure in web or api packages
 * - Zero @Autowired field injection.
 */
class RadarArchitectureTest {

    private static JavaClasses radarClasses;

    @BeforeAll
    static void importRadarClasses() {
        radarClasses = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("com.cryptostocks.radar");
    }

    @Test
    @DisplayName("radar.domain must be pure Java with zero Spring, JPA, Jackson, Ta4j, HTTP, or adapter dependencies")
    void domainMustBePureJava() {
        noClasses()
            .that().resideInAPackage("com.cryptostocks.radar.domain..")
            .should().dependOnClassesThat().resideInAnyPackage(
                "org.springframework..",
                "jakarta.persistence..",
                "org.hibernate..",
                "tools.jackson..",
                "com.fasterxml.jackson..",
                "org.ta4j..",
                "java.net.http..",
                "com.cryptostocks.radar.adapter.."
            )
            .check(radarClasses);
    }

    @Test
    @DisplayName("radar layers must never use double/float or Ta4j DoubleNum")
    void radarMustNeverUseDoubleFloatOrDoubleNum() {
        fields()
            .that().areDeclaredInClassesThat().resideInAnyPackage(
                "com.cryptostocks.radar.domain..",
                "com.cryptostocks.radar.api..",
                "com.cryptostocks.radar.application..",
                "com.cryptostocks.radar.adapter.out.persistence..",
                "com.cryptostocks.radar.adapter.out.indicator.."
            )
            .should().notHaveRawType(double.class)
            .andShould().notHaveRawType(Double.class)
            .andShould().notHaveRawType(float.class)
            .andShould().notHaveRawType(Float.class)
            .check(radarClasses);

        methods()
            .that().areDeclaredInClassesThat().resideInAnyPackage(
                "com.cryptostocks.radar.domain..",
                "com.cryptostocks.radar.api..",
                "com.cryptostocks.radar.application..",
                "com.cryptostocks.radar.adapter.out.persistence..",
                "com.cryptostocks.radar.adapter.out.indicator.."
            )
            .should().notHaveRawReturnType(double.class)
            .andShould().notHaveRawReturnType(Double.class)
            .andShould().notHaveRawReturnType(float.class)
            .andShould().notHaveRawReturnType(Float.class)
            .check(radarClasses);

        noClasses()
            .that().resideInAPackage("com.cryptostocks.radar..")
            .should().dependOnClassesThat().haveSimpleNameContaining("DoubleNum")
            .check(radarClasses);
    }

    @Test
    @DisplayName("radar.api and radar.adapter.in.web must never reference JPA @Entity classes")
    void apiAndWebMustNotReferenceEntities() {
        noClasses()
            .that().resideInAnyPackage(
                "com.cryptostocks.radar.api..",
                "com.cryptostocks.radar.adapter.in.web.."
            )
            .should().dependOnClassesThat().areAnnotatedWith(Entity.class)
            .check(radarClasses);
    }

    @Test
    @DisplayName("Field injection via @Autowired is prohibited across radar")
    void noAutowiredFieldInjectionInRadar() {
        fields()
            .should().notBeAnnotatedWith(Autowired.class)
            .check(radarClasses);
    }
}
