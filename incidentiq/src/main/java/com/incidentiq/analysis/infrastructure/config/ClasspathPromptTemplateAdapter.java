package com.incidentiq.analysis.infrastructure.config;

import com.incidentiq.analysis.application.port.out.PromptTemplatePort;
import com.incidentiq.analysis.domain.exception.InvalidAnalysisInputException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

@Component
public class ClasspathPromptTemplateAdapter implements PromptTemplatePort {

    private final Map<String, String> cache = new ConcurrentHashMap<>();

    @Override
    public String loadTemplate(String templateName) {
        return cache.computeIfAbsent(templateName, path -> {
            ClassPathResource resource = new ClassPathResource(path);
            try (var in = resource.getInputStream()) {
                return new String(in.readAllBytes(), StandardCharsets.UTF_8);
            } catch (IOException ex) {
                throw new InvalidAnalysisInputException("Prompt template not found: " + path);
            }
        });
    }
}
