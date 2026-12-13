package com.cryptostocks.stocks;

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

/**
 * Module-specific ArchUnit verification for 004 Stocks Intelligence (G1, G2, G4).
 */
class StocksArchitectureTest {

    private static JavaClasses stocksClasses;

    @BeforeAll
    static void importStocksClasses() {
        stocksClasses = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("com.cryptostocks.stocks");
    }

    @Test
    @DisplayName("stocks.domain must remain 100% pure Java (zero Spring, JPA, Jackson, HTTP, or Ta4j)")
    void domainMustRemainPureJavaWithoutTa4jOrFrameworks() {
        noClasses()
            .that().resideInAPackage("com.cryptostocks.stocks.domain..")
            .should().dependOnClassesThat().resideInAnyPackage(
                "org.springframework..",
                "jakarta.persistence..",
                "org.hibernate..",
                "tools.jackson..",
                "com.fasterxml.jackson..",
                "jakarta.servlet..",
                "java.net.http..",
                "org.ta4j..",
                "com.cryptostocks.stocks.adapter..",
                "com.cryptostocks.stocks.application.."
            )
            .check(stocksClasses);
    }

    @Test
    @DisplayName("stocks domain, api, ports, and persistence layers must never use double or float")
    void stocksFinancialLayersMustNeverUseDoubleOrFloat() {
        fields()
            .that().areDeclaredInClassesThat().resideInAnyPackage(
                "com.cryptostocks.stocks.domain..",
                "com.cryptostocks.stocks.api..",
                "com.cryptostocks.stocks.application.port..",
                "com.cryptostocks.stocks.adapter.out.persistence.."
            )
            .should().notHaveRawType(double.class)
            .andShould().notHaveRawType(Double.class)
            .andShould().notHaveRawType(float.class)
            .andShould().notHaveRawType(Float.class)
            .check(stocksClasses);

        methods()
            .that().areDeclaredInClassesThat().resideInAnyPackage(
                "com.cryptostocks.stocks.domain..",
                "com.cryptostocks.stocks.api..",
                "com.cryptostocks.stocks.application.port..",
                "com.cryptostocks.stocks.adapter.out.persistence.."
            )
            .should().notHaveRawReturnType(double.class)
            .andShould().notHaveRawReturnType(Double.class)
            .andShould().notHaveRawReturnType(float.class)
            .andShould().notHaveRawReturnType(Float.class)
            .check(stocksClasses);
    }

    @Test
    @DisplayName("stocks web controllers must never depend on JPA @Entity classes or outbound adapters")
    void webControllersMustNotDependOnPersistenceOrOutboundAdapters() {
        noClasses()
            .that().resideInAPackage("com.cryptostocks.stocks.adapter.in.web..")
            .should().dependOnClassesThat().areAnnotatedWith(Entity.class)
            .check(stocksClasses);

        noClasses()
            .that().resideInAPackage("com.cryptostocks.stocks.adapter.in.web..")
            .should().dependOnClassesThat().resideInAPackage("com.cryptostocks.stocks.adapter.out..")
            .check(stocksClasses);
    }
}
