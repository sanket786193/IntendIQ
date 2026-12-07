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
    static final ArchRule incidentMustUsePublicModuleBoundariesOnly =
            noClasses()
                    .that().resideInAPackage("com.incidentiq.incident..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "com.incidentiq.detection.infrastructure..",
                            "com.incidentiq.ingestion.infrastructure..",
                            "com.incidentiq.project.infrastructure..",
                            "com.incidentiq.service.infrastructure..",
                            "com.incidentiq.messaging.infrastructure..",
                            "com.incidentiq.auth..",
                            "com.incidentiq.user.infrastructure..",
                            "com.incidentiq.audit.infrastructure.."
                    );

    @ArchTest
    static final ArchRule incidentConsumersMustDelegateToApplicationNotPersistence =
            noClasses()
                    .that().resideInAPackage("com.incidentiq.incident.infrastructure.kafka.consumer..")
                    .should().dependOnClassesThat().resideInAPackage(
                            "com.incidentiq.incident.infrastructure.persistence.."
                    );

    @ArchTest
    static final ArchRule incidentDomainMustRemainFrameworkFree =
            noClasses()
                    .that().resideInAPackage("com.incidentiq.incident.domain..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "org.springframework..",
                            "jakarta.persistence..",
                            "jakarta.servlet..",
                            "tools.jackson..",
                            "com.fasterxml.jackson.."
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
    static final ArchRule analysisDomainMustRemainFrameworkFree =
            noClasses()
                    .that().resideInAPackage("com.incidentiq.analysis.domain..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "org.springframework..",
                            "jakarta.persistence..",
                            "jakarta.servlet..",
                            "org.apache.kafka..",
                            "tools.jackson..",
                            "com.fasterxml.jackson.."
                    );

    @ArchTest
    static final ArchRule analysisPortsMustNotDependOnSpringAiOrKafka =
            noClasses()
                    .that().resideInAPackage("com.incidentiq.analysis.application.port..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "org.springframework.ai..",
                            "org.apache.kafka..",
                            "org.springframework.jdbc..",
                            "jakarta.servlet.."
                    );

    @ArchTest
    static final ArchRule analysisConsumersMustDelegateToApplicationServices =
            noClasses()
                    .that().resideInAPackage("com.incidentiq.analysis.infrastructure.kafka..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "com.incidentiq.analysis.infrastructure.persistence..",
                            "com.incidentiq.analysis.infrastructure.ai.."
                    );

    @ArchTest
    static final ArchRule analysisModuleMustUsePublicModuleBoundariesOnly =
            noClasses()
                    .that().resideInAPackage("com.incidentiq.analysis..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "com.incidentiq.incident.application.usecase..",
                            "com.incidentiq.incident.infrastructure..",
                            "com.incidentiq.ingestion.application.usecase..",
                            "com.incidentiq.ingestion.infrastructure..",
                            "com.incidentiq.detection.application.usecase..",
                            "com.incidentiq.detection.infrastructure..",
                            "com.incidentiq.service.application.usecase..",
                            "com.incidentiq.service.infrastructure..",
                            "com.incidentiq.project.application.usecase..",
                            "com.incidentiq.project.infrastructure..",
                            "com.incidentiq.audit.infrastructure..",
                            "com.incidentiq.messaging.infrastructure.."
                    );

    @ArchTest
    static final ArchRule ragDomainMustRemainFrameworkFree =
            noClasses()
                    .that().resideInAPackage("com.incidentiq.rag.domain..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "org.springframework..",
                            "jakarta.persistence..",
                            "jakarta.servlet..",
                            "org.apache.kafka..",
                            "tools.jackson..",
                            "com.fasterxml.jackson.."
                    );

    @ArchTest
    static final ArchRule ragPortsMustNotDependOnSpringAiOrKafkaOrJdbc =
            noClasses()
                    .that().resideInAPackage("com.incidentiq.rag.application.port..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "org.springframework.ai..",
                            "org.apache.kafka..",
                            "org.springframework.jdbc..",
                            "jakarta.servlet.."
                    );

    @ArchTest
    static final ArchRule ragConsumersMustDelegateToApplicationServices =
            noClasses()
                    .that().resideInAPackage("com.incidentiq.rag.infrastructure.kafka..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "com.incidentiq.rag.infrastructure.persistence..",
                            "com.incidentiq.rag.infrastructure.embedding.."
                    );

    @ArchTest
    static final ArchRule ragModuleMustUsePublicModuleBoundariesOnly =
            noClasses()
                    .that().resideInAPackage("com.incidentiq.rag..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "com.incidentiq.analysis.domain..",
                            "com.incidentiq.analysis.application.usecase..",
                            "com.incidentiq.analysis.infrastructure..",
                            "com.incidentiq.incident.application.usecase..",
                            "com.incidentiq.incident.infrastructure..",
                            "com.incidentiq.ingestion.application.usecase..",
                            "com.incidentiq.ingestion.infrastructure..",
                            "com.incidentiq.detection.application.usecase..",
                            "com.incidentiq.detection.infrastructure..",
                            "com.incidentiq.service.application.usecase..",
                            "com.incidentiq.service.infrastructure..",
                            "com.incidentiq.project.application.usecase..",
                            "com.incidentiq.project.infrastructure..",
                            "com.incidentiq.audit.infrastructure..",
                            "com.incidentiq.messaging.infrastructure.."
                    );

    @ArchTest
    static final ArchRule analysisMustNotDependOnRagModule =
            noClasses()
                    .that().resideInAPackage("com.incidentiq.analysis..")
                    .should().dependOnClassesThat().resideInAPackage("com.incidentiq.rag..");

    @ArchTest
    static final ArchRule notificationDomainMustRemainFrameworkFree =
            noClasses()
                    .that().resideInAPackage("com.incidentiq.notification.domain..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "org.springframework..",
                            "jakarta.persistence..",
                            "jakarta.servlet..",
                            "org.apache.kafka..",
                            "tools.jackson..",
                            "com.fasterxml.jackson.."
                    );

    @ArchTest
    static final ArchRule notificationPortsMustNotDependOnKafkaOrServlet =
            noClasses()
                    .that().resideInAPackage("com.incidentiq.notification.application.port..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "org.springframework.kafka..",
                            "org.apache.kafka..",
                            "org.springframework.jdbc..",
                            "jakarta.servlet.."
                    );

    @ArchTest
    static final ArchRule notificationModuleMustUsePublicModuleBoundariesOnly =
            noClasses()
                    .that().resideInAPackage("com.incidentiq.notification..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "com.incidentiq.project.application.usecase..",
                            "com.incidentiq.project.infrastructure..",
                            "com.incidentiq.user.application.usecase..",
                            "com.incidentiq.user.infrastructure..",
                            "com.incidentiq.incident.application.usecase..",
                            "com.incidentiq.incident.infrastructure..",
                            "com.incidentiq.messaging.infrastructure..",
                            "com.incidentiq.audit.infrastructure.."
                    );

    @ArchTest
    static final ArchRule dashboardModuleMustUsePublicModuleBoundariesOnly =
            noClasses()
                    .that().resideInAPackage("com.incidentiq.dashboard..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "com.incidentiq.project.application.usecase..",
                            "com.incidentiq.project.infrastructure..",
                            "com.incidentiq.service.application.usecase..",
                            "com.incidentiq.service.infrastructure..",
                            "com.incidentiq.ingestion.application.usecase..",
                            "com.incidentiq.ingestion.infrastructure..",
                            "com.incidentiq.incident.application.usecase..",
                            "com.incidentiq.incident.infrastructure..",
                            "com.incidentiq.analysis.application.usecase..",
                            "com.incidentiq.analysis.infrastructure..",
                            "com.incidentiq.rag.application.usecase..",
                            "com.incidentiq.rag.infrastructure.."
                    );

    @ArchTest
    static final ArchRule reliabilityDomainMustRemainFrameworkFree =
            noClasses()
                    .that().resideInAPackage("com.incidentiq.reliability.domain..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "org.springframework..",
                            "jakarta.persistence..",
                            "jakarta.servlet..",
                            "io.lettuce..",
                            "org.springframework.data.redis.."
                    );

    @ArchTest
    static final ArchRule reliabilityPortsMustNotDependOnRedisOrServlet =
            noClasses()
                    .that().resideInAPackage("com.incidentiq.reliability.application.port..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "org.springframework.data.redis..",
                            "io.lettuce..",
                            "jakarta.servlet.."
                    );

    @ArchTest
    static final ArchRule reliabilityAndMonitoringMustNotDependOnFeatureModules =
            noClasses()
                    .that().resideInAnyPackage("com.incidentiq.reliability..", "com.incidentiq.monitoring..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "com.incidentiq.auth..",
                            "com.incidentiq.user..",
                            "com.incidentiq.project..",
                            "com.incidentiq.service..",
                            "com.incidentiq.ingestion..",
                            "com.incidentiq.messaging..",
                            "com.incidentiq.detection..",
                            "com.incidentiq.incident..",
                            "com.incidentiq.analysis..",
                            "com.incidentiq.rag..",
                            "com.incidentiq.notification..",
                            "com.incidentiq.dashboard.."
                    );

    @ArchTest
    static final ArchRule modulesMustBeFreeOfCycles =
            slices().matching("com.incidentiq.(*)..")
                    .should().beFreeOfCycles();
}
