package com.incidentiq.common.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.utils.SpringDocUtils;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * OpenAPI 3 specification metadata and security schemes for IncidentIQ REST APIs.
 * Interactive Swagger UI and /v3/api-docs are enabled in dev and explicitly disabled in prod.
 */
@Configuration
public class OpenApiConfig {

    static {
        SpringDocUtils.getConfig()
                .addRequestWrapperToIgnore(Jwt.class)
                .addAnnotationsToIgnore(AuthenticationPrincipal.class);
    }

    @Bean
    public OpenAPI incidentIqOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("IncidentIQ API")
                        .version("v1")
                        .description("AI-Powered Production Incident Management Platform — "
                                + "Log ingestion, deterministic detection, incident lifecycle, "
                                + "evidence-grounded AI RCA, hybrid pgvector RAG, notifications, and SRE telemetry.")
                        .contact(new Contact().name("IncidentIQ Engineering"))
                        .license(new License().name("MIT")))
                .components(new Components()
                        .addSecuritySchemes("bearerAuth", new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("RS256 JWT Access Token obtained via /api/v1/auth/login"))
                        .addSecuritySchemes("serviceApiKey", new SecurityScheme()
                                .type(SecurityScheme.Type.APIKEY)
                                .in(SecurityScheme.In.HEADER)
                                .name("X-IncidentIQ-API-Key")
                                .description("Service ingestion key (iiq_<env>_<keyId>.<secret>) for /api/v1/logs/ingest/**")))
                .addSecurityItem(new SecurityRequirement().addList("bearerAuth"));
    }
}
