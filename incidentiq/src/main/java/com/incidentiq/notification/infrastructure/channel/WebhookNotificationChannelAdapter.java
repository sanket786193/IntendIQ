package com.incidentiq.notification.infrastructure.channel;

import com.incidentiq.notification.application.port.out.NotificationChannelSenderPort;
import com.incidentiq.notification.application.port.out.NotificationConfigPort;
import com.incidentiq.notification.application.port.out.SecretCipherPort;
import com.incidentiq.notification.domain.exception.NotificationDeliveryException;
import com.incidentiq.notification.domain.model.NotificationChannel;
import com.incidentiq.notification.domain.model.NotificationDelivery;
import com.incidentiq.notification.domain.model.ProjectNotificationIntegration;
import com.incidentiq.notification.domain.service.HmacSignatureSigner;
import com.incidentiq.notification.domain.service.WebhookUrlValidator;
import com.incidentiq.reliability.application.port.CircuitBreakerPort;
import com.incidentiq.reliability.domain.CircuitBreakerPolicy;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpClient.Redirect;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Component
public class WebhookNotificationChannelAdapter implements NotificationChannelSenderPort {

    private static final String BREAKER_NAME = "notification:webhook";
    private static final CircuitBreakerPolicy BREAKER_POLICY =
            new CircuitBreakerPolicy(BREAKER_NAME, 10, 5, 50.0, Duration.ofSeconds(60), 2);

    private final NotificationConfigPort config;
    private final SecretCipherPort secretCipher;
    private final HttpClient httpClient;
    private CircuitBreakerPort circuitBreakerPort;

    public WebhookNotificationChannelAdapter(NotificationConfigPort config, SecretCipherPort secretCipher) {
        this.config = config;
        this.secretCipher = secretCipher;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(config.webhookTimeout())
                .followRedirects(Redirect.NEVER)
                .build();
    }

    @Autowired(required = false)
    public void setCircuitBreakerPort(CircuitBreakerPort circuitBreakerPort) {
        this.circuitBreakerPort = circuitBreakerPort;
    }

    @Override
    public boolean supports(NotificationChannel channel) {
        return channel == NotificationChannel.WEBHOOK;
    }

    @Override
    public ChannelSendOutcome send(
            NotificationDelivery delivery,
            String decryptedWebhookUrl,
            ProjectNotificationIntegration integration
    ) {
        if (!config.isWebhookEnabled()) {
            throw new NotificationDeliveryException("WEBHOOK_DISABLED", "Webhook delivery is disabled", false);
        }
        if (circuitBreakerPort != null && !circuitBreakerPort.allowCall(BREAKER_NAME, BREAKER_POLICY)) {
            throw new NotificationDeliveryException("WEBHOOK_CIRCUIT_OPEN", "Webhook circuit breaker is OPEN", true);
        }
        URI target;
        try {
            target = WebhookUrlValidator.validateAndParse(decryptedWebhookUrl, config.isWebhookAllowPrivateTargets(), true);
        } catch (RuntimeException ex) {
            throw new NotificationDeliveryException("SSRF_BLOCKED", ex.getMessage(), false, ex);
        }
        if (integration == null || integration.getSigningSecretCipher() == null) {
            throw new NotificationDeliveryException("MISSING_SIGNING_SECRET", "Webhook signing secret missing", false);
        }
        String secret = secretCipher.decrypt(integration.getSigningSecretCipher());
        long timestamp = Instant.now().getEpochSecond();
        String signature = HmacSignatureSigner.sign(secret, timestamp, delivery.getPayloadJson());

        try {
            HttpRequest req = HttpRequest.newBuilder(target)
                    .timeout(config.webhookTimeout())
                    .header("Content-Type", "application/json")
                    .header("User-Agent", "IncidentIQ-Webhook/1.0")
                    .header("X-IncidentIQ-Delivery-Id", delivery.getId().toString())
                    .header("X-IncidentIQ-Event-Type", delivery.getEventType())
                    .header("X-IncidentIQ-Timestamp", String.valueOf(timestamp))
                    .header("X-IncidentIQ-Signature", signature)
                    .POST(HttpRequest.BodyPublishers.ofString(delivery.getPayloadJson()))
                    .build();
            HttpResponse<String> res = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() >= 200 && res.statusCode() < 300) {
                if (circuitBreakerPort != null) {
                    circuitBreakerPort.recordSuccess(BREAKER_NAME);
                }
                return new ChannelSendOutcome(true, "webhook:" + res.statusCode(), "Webhook accepted");
            }
            boolean retryable = res.statusCode() == 429 || res.statusCode() >= 500;
            NotificationDeliveryException httpEx = new NotificationDeliveryException(
                    "WEBHOOK_HTTP_" + res.statusCode(), "Webhook endpoint returned HTTP " + res.statusCode(), retryable);
            if (circuitBreakerPort != null && retryable) {
                circuitBreakerPort.recordFailure(BREAKER_NAME, httpEx);
            }
            throw httpEx;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new NotificationDeliveryException("WEBHOOK_INTERRUPTED", "Webhook send interrupted", true, ex);
        } catch (IOException ex) {
            if (circuitBreakerPort != null) {
                circuitBreakerPort.recordFailure(BREAKER_NAME, ex);
            }
            throw new NotificationDeliveryException("WEBHOOK_IO_ERROR", "Webhook HTTP request failed", true, ex);
        }
    }
}
