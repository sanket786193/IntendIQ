package com.incidentiq.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

@AnalyzeClasses(packages = "com.incidentiq", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureFitnessTest {

    @ArchTest
    static final ArchRule domainMustNotDependOnInfrastructure =
            noClasses()
                    .that().resideInAPackage("..domain..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "..infrastructure..",
                            "org.springframework..",
                            "jakarta.persistence..",
                            "jakarta.servlet.."
                    );

    @ArchTest
    static final ArchRule applicationMustNotDependOnInfrastructure =
            noClasses()
                    .that().resideInAPackage("..application..")
                    .should().dependOnClassesThat().resideInAPackage("..infrastructure..");

    @ArchTest
    static final ArchRule controllersMustNotDependOnPersistence =
            noClasses()
                    .that().resideInAPackage("..infrastructure.web.controller..")
                    .should().dependOnClassesThat().resideInAPackage("..infrastructure.persistence..");

    @ArchTest
    static final ArchRule authMustNotAccessUserOrAuditPersistenceInternals =
            noClasses()
                    .that().resideInAPackage("com.incidentiq.auth..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "com.incidentiq.user.infrastructure..",
                            "com.incidentiq.audit.infrastructure.."
                    );

    @ArchTest
    static final ArchRule userMustNotDependOnAuth =
            noClasses()
                    .that().resideInAPackage("com.incidentiq.user..")
                    .should().dependOnClassesThat().resideInAPackage("com.incidentiq.auth..");

    @ArchTest
    static final ArchRule securityMustNotDependOnAuthOrUser =
            noClasses()
                    .that().resideInAPackage("com.incidentiq.security..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "com.incidentiq.auth..",
                            "com.incidentiq.user..",
                            "com.incidentiq.ingestion.."
                    );

    @ArchTest
    static final ArchRule projectMustNotDependOnServiceOrInternalRepositories =
            noClasses()
                    .that().resideInAPackage("com.incidentiq.project..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "com.incidentiq.service..",
                            "com.incidentiq.user.infrastructure..",
                            "com.incidentiq.audit.infrastructure.."
                    );

    @ArchTest
    static final ArchRule serviceMustNotDependOnProjectInfrastructureOrUserOrAuth =
            noClasses()
                    .that().resideInAPackage("com.incidentiq.service..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "com.incidentiq.project.infrastructure..",
                            "com.incidentiq.user..",
                            "com.incidentiq.auth..",
                            "com.incidentiq.audit.infrastructure..",
                            "com.incidentiq.ingestion.."
                    );

    @ArchTest
    static final ArchRule ingestionMustNotDependOnInternalInfrastructureOrAuthOrUser =
            noClasses()
                    .that().resideInAPackage("com.incidentiq.ingestion..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "com.incidentiq.service.infrastructure..",
                            "com.incidentiq.project.infrastructure..",
                            "com.incidentiq.messaging.infrastructure..",
                            "com.incidentiq.auth..",
                            "com.incidentiq.user..",
                            "com.incidentiq.audit.infrastructure.."
                    );

    @ArchTest
    static final ArchRule messagingMustNotDependOnIngestionOrInternalPersistence =
            noClasses()
                    .that().resideInAPackage("com.incidentiq.messaging..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "com.incidentiq.ingestion..",
                            "com.incidentiq.auth..",
                            "com.incidentiq.user..",
                            "com.incidentiq.project..",
                            "com.incidentiq.service..",
                            "com.incidentiq.audit.infrastructure.."
                    );

    @ArchTest
    static final ArchRule domainAndPortsMustNotDependOnKafka =
            noClasses()
                    .that().resideInAnyPackage("..domain..", "..application.port..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "org.springframework.kafka..",
                            "org.apache.kafka.."
                    );

    @ArchTest
    static final ArchRule kafkaConsumersMustDelegateToApplicationNotPersistence =
            noClasses()
                    .that().resideInAPackage("com.incidentiq.messaging.infrastructure.kafka.consumer..")
                    .should().dependOnClassesThat().resideInAPackage(
                            "com.incidentiq.messaging.infrastructure.persistence.."
                    );

    @ArchTest
    static final ArchRule detectionMustUsePublicModuleBoundariesOnly =
            noClasses()
                    .that().resideInAPackage("com.incidentiq.detection..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "com.incidentiq.ingestion.infrastructure..",
                            "com.incidentiq.project.infrastructure..",
                            "com.incidentiq.service.infrastructure..",
                            "com.incidentiq.messaging.infrastructure..",
                            "com.incidentiq.auth..",
                            "com.incidentiq.user..",
                            "com.incidentiq.audit.infrastructure.."
                    );

    @ArchTest
    static final ArchRule detectionConsumersMustDelegateToApplicationNotPersistence =
            noClasses()
                    .that().resideInAPackage("com.incidentiq.detection.infrastructure.kafka.consumer..")
                    .should().dependOnClassesThat().resideInAPackage(
                            "com.incidentiq.detection.infrastructure.persistence.."
                    );

    @ArchTest
    static final ArchRule ingestionDomainMustRemainFrameworkFree =
            noClasses()
                    .that().resideInAPackage("com.incidentiq.ingestion.domain..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "org.springframework..",
                            "jakarta.persistence..",
                            "jakarta.servlet..",
                            "tools.jackson..",
                            "com.fasterxml.jackson.."
                    );

    @ArchTest
    static final ArchRule modulesMustBeFreeOfCycles =
            slices().matching("com.incidentiq.(*)..")
                    .should().beFreeOfCycles();
}
