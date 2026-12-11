package com.sonnesen.coretrade.orders;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.Architectures.layeredArchitecture;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/**
 * Regras de arquitetura do serviço, verificadas a cada build.
 *
 * <p>Camadas: controller → service → repository, sem acesso no sentido inverso nem pulando o
 * service. O client HTTP do customer-service (Feign) também só é usado pelo service. O domínio (entidades) não depende de camadas de cima, de DTOs nem de Spring
 * Web/servlet.
 */
@AnalyzeClasses(packages = ArchitectureTest.BASE, importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    static final String BASE = "com.sonnesen.coretrade.orders";

    @ArchTest
    static final ArchRule CAMADAS = layeredArchitecture()
            .consideringOnlyDependenciesInLayers()
            .layer("Controller")
            .definedBy(BASE + ".controller..")
            .layer("Service")
            .definedBy(BASE + ".service..")
            .layer("Repository")
            .definedBy(BASE + ".repository..")
            .layer("Client")
            .definedBy(BASE + ".client..")
            .whereLayer("Controller")
            .mayNotBeAccessedByAnyLayer()
            .whereLayer("Service")
            .mayOnlyBeAccessedByLayers("Controller")
            .whereLayer("Repository")
            .mayOnlyBeAccessedByLayers("Service")
            .whereLayer("Client")
            .mayOnlyBeAccessedByLayers("Service");

    @ArchTest
    static final ArchRule DOMINIO_ISOLADO = noClasses()
            .that()
            .resideInAPackage(BASE + ".domain..")
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage(
                    BASE + ".controller..",
                    BASE + ".service..",
                    BASE + ".repository..",
                    BASE + ".dto..",
                    "org.springframework.web..",
                    "jakarta.servlet..");
}
