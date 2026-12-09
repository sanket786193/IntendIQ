package com.incidentiq.notification.infrastructure.channel;

import com.incidentiq.notification.application.port.out.NotificationChannelSenderPort;
import com.incidentiq.notification.domain.exception.NotificationDeliveryException;
import com.incidentiq.notification.domain.model.NotificationChannel;
import com.incidentiq.notification.domain.model.NotificationDelivery;
import com.incidentiq.notification.domain.model.ProjectNotificationIntegration;
import com.incidentiq.notification.domain.service.NotificationContentSanitizer;
import com.incidentiq.notification.infrastructure.config.NotificationProperties;
import com.incidentiq.notification.infrastructure.config.NotificationProperties.Email;
import com.incidentiq.reliability.application.port.CircuitBreakerPort;
import com.incidentiq.reliability.domain.CircuitBreakerPolicy;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.UUID;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Standards-compliant RFC 5321/5322 multipart/alternative (plain text + HTML) SMTP delivery adapter
 * with STARTTLS, implicit TLS (port 465), AUTH PLAIN support, and strict CRLF header-injection hardening.
 */
@Component
public class EmailNotificationChannelAdapter implements NotificationChannelSenderPort {

    private static final String BREAKER_NAME = "notification:smtp";
    private static final CircuitBreakerPolicy BREAKER_POLICY =
            new CircuitBreakerPolicy(BREAKER_NAME, 10, 5, 50.0, Duration.ofSeconds(60), 2);

    private final NotificationProperties properties;
    private CircuitBreakerPort circuitBreakerPort;

    public EmailNotificationChannelAdapter(NotificationProperties properties) {
        this.properties = properties;
    }

    @Autowired(required = false)
    public void setCircuitBreakerPort(CircuitBreakerPort circuitBreakerPort) {
        this.circuitBreakerPort = circuitBreakerPort;
    }

    @Override
    public boolean supports(NotificationChannel channel) {
        return channel == NotificationChannel.EMAIL;
    }

    @Override
    public ChannelSendOutcome send(
            NotificationDelivery delivery,
            String recipientEmail,
            ProjectNotificationIntegration integration
    ) {
        Email cfg = properties.getEmail();
        if (!cfg.isEnabled()) {
            throw new NotificationDeliveryException("EMAIL_DISABLED", "Email delivery is disabled", false);
        }
        if (circuitBreakerPort != null && !circuitBreakerPort.allowCall(BREAKER_NAME, BREAKER_POLICY)) {
            throw new NotificationDeliveryException("SMTP_CIRCUIT_OPEN", "SMTP circuit breaker is OPEN", true);
        }
        String toAddr = sanitizeHeaderAddress(recipientEmail);
        String fromAddr = sanitizeHeaderAddress(cfg.getFromAddress());
        String fromName = NotificationContentSanitizer.singleLine(cfg.getFromName(), 100)
                .replace("\"", "");
        String safeSubject = NotificationContentSanitizer.singleLine(delivery.getSubject(), 240);

        int timeoutMs = (int) Math.max(1000L, cfg.getTimeout().toMillis());
        try {
            Socket socket = createSocket(cfg, timeoutMs);
            try {
                BufferedReader reader = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
                BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8));
                ChannelSendOutcome outcome = deliverOverStreams(reader, writer, socket, cfg, timeoutMs, fromName, fromAddr, toAddr, safeSubject, delivery);
                if (circuitBreakerPort != null) {
                    circuitBreakerPort.recordSuccess(BREAKER_NAME);
                }
                return outcome;
            } finally {
                try {
                    socket.close();
                } catch (IOException ignored) {
                }
            }
        } catch (NotificationDeliveryException ex) {
            if (circuitBreakerPort != null && ex.isRetryable()) {
                circuitBreakerPort.recordFailure(BREAKER_NAME, ex);
            }
            throw ex;
        } catch (IOException ex) {
            if (circuitBreakerPort != null) {
                circuitBreakerPort.recordFailure(BREAKER_NAME, ex);
            }
            throw new NotificationDeliveryException("SMTP_IO_ERROR", "SMTP delivery failed: " + ex.getMessage(), true, ex);
        }
    }

    public ChannelSendOutcome deliverOverStreams(
            BufferedReader initialReader,
            BufferedWriter initialWriter,
            Socket rawSocket,
            Email cfg,
            int timeoutMs,
            String fromName,
            String fromAddr,
            String toAddr,
            String safeSubject,
            NotificationDelivery delivery
    ) throws IOException {
        BufferedReader reader = initialReader;
        BufferedWriter writer = initialWriter;

        expectReply(reader, 220);
        sendCommand(writer, "EHLO incidentiq.local");
        String ehlo = expectReply(reader, 250);

        if (cfg.isStarttls() && !cfg.isSsl() && rawSocket != null) {
            if (!ehlo.contains("STARTTLS")) {
                throw new NotificationDeliveryException("SMTP_TLS_UNSUPPORTED", "SMTP server does not advertise STARTTLS", false);
            }
            sendCommand(writer, "STARTTLS");
            expectReply(reader, 220);
            SSLSocket tlsSocket = (SSLSocket) ((SSLSocketFactory) SSLSocketFactory.getDefault())
                    .createSocket(rawSocket, cfg.getSmtpHost(), cfg.getSmtpPort(), true);
            tlsSocket.setSoTimeout(timeoutMs);
            tlsSocket.startHandshake();
            reader = new BufferedReader(new InputStreamReader(tlsSocket.getInputStream(), StandardCharsets.UTF_8));
            writer = new BufferedWriter(new OutputStreamWriter(tlsSocket.getOutputStream(), StandardCharsets.UTF_8));
            sendCommand(writer, "EHLO incidentiq.local");
            expectReply(reader, 250);
        }

        if (cfg.getSmtpUsername() != null && !cfg.getSmtpUsername().isBlank()) {
            String authToken = "\0" + cfg.getSmtpUsername() + "\0"
                    + (cfg.getSmtpPassword() != null ? cfg.getSmtpPassword() : "");
            String b64 = Base64.getEncoder().encodeToString(authToken.getBytes(StandardCharsets.UTF_8));
            sendCommand(writer, "AUTH PLAIN " + b64);
            expectReply(reader, 235);
        }

        sendCommand(writer, "MAIL FROM:<" + fromAddr + ">");
        expectReply(reader, 250);
        sendCommand(writer, "RCPT TO:<" + toAddr + ">");
        expectReply(reader, 250);
        sendCommand(writer, "DATA");
        expectReply(reader, 354);

        String mimeMessage = buildMimePayload(
                fromName, fromAddr, toAddr, safeSubject, delivery.getBodyText(), delivery.getBodyHtml()
        );
        writer.write(mimeMessage);
        writer.write("\r\n.\r\n");
        writer.flush();
        expectReply(reader, 250);

        sendCommand(writer, "QUIT");
        return new ChannelSendOutcome(true, "smtp://" + cfg.getSmtpHost(), "Accepted by SMTP relay");
    }

    private Socket createSocket(Email cfg, int timeoutMs) throws IOException {
        if (cfg.isSsl()) {
            SSLSocketFactory factory = (SSLSocketFactory) SSLSocketFactory.getDefault();
            Socket s = factory.createSocket();
            s.connect(new InetSocketAddress(cfg.getSmtpHost(), cfg.getSmtpPort()), timeoutMs);
            s.setSoTimeout(timeoutMs);
            return s;
        }
        Socket s = new Socket();
        s.connect(new InetSocketAddress(cfg.getSmtpHost(), cfg.getSmtpPort()), timeoutMs);
        s.setSoTimeout(timeoutMs);
        return s;
    }

    private void sendCommand(BufferedWriter writer, String cmd) throws IOException {
        writer.write(cmd);
        writer.write("\r\n");
        writer.flush();
    }

    private String expectReply(BufferedReader reader, int expectedCode) throws IOException {
        StringBuilder full = new StringBuilder();
        String line;
        while ((line = reader.readLine()) != null) {
            full.append(line).append('\n');
            if (line.length() < 4 || line.charAt(3) == ' ') {
                break;
            }
        }
        if (full.length() < 3) {
            throw new NotificationDeliveryException("SMTP_EOF", "Unexpected EOF from SMTP server", true);
        }
        int code;
        try {
            code = Integer.parseInt(full.substring(0, 3));
        } catch (NumberFormatException ex) {
            throw new NotificationDeliveryException("SMTP_BAD_RESPONSE", "Invalid SMTP reply", true);
        }
        if (code != expectedCode) {
            boolean retryable = code >= 400 && code < 500;
            throw new NotificationDeliveryException("SMTP_" + code, "SMTP server rejected command with " + code, retryable);
        }
        return full.toString();
    }

    private String sanitizeHeaderAddress(String addr) {
        if (addr == null || addr.isBlank() || addr.contains("\r") || addr.contains("\n") || !addr.contains("@")) {
            throw new NotificationDeliveryException("INVALID_EMAIL_ADDRESS", "Invalid email address", false);
        }
        return addr.trim();
    }

    private String buildMimePayload(
            String fromName,
            String fromAddr,
            String toAddr,
            String subject,
            String plainText,
            String htmlBody
    ) {
        String boundary = "iiq-" + UUID.randomUUID().toString().replace("-", "");
        String encodedSubject = "=?UTF-8?B?" + Base64.getEncoder().encodeToString(subject.getBytes(StandardCharsets.UTF_8)) + "?=";
        StringBuilder sb = new StringBuilder();
        sb.append("From: \"").append(fromName).append("\" <").append(fromAddr).append(">\r\n");
        sb.append("To: <").append(toAddr).append(">\r\n");
        sb.append("Subject: ").append(encodedSubject).append("\r\n");
        sb.append("MIME-Version: 1.0\r\n");
        sb.append("Content-Type: multipart/alternative; boundary=\"").append(boundary).append("\"\r\n\r\n");

        sb.append("--").append(boundary).append("\r\n");
        sb.append("Content-Type: text/plain; charset=UTF-8\r\n");
        sb.append("Content-Transfer-Encoding: base64\r\n\r\n");
        sb.append(Base64.getMimeEncoder(76, new byte[]{'\r', '\n'})
                .encodeToString((plainText != null ? plainText : "").getBytes(StandardCharsets.UTF_8)));
        sb.append("\r\n\r\n");

        if (htmlBody != null && !htmlBody.isBlank()) {
            sb.append("--").append(boundary).append("\r\n");
            sb.append("Content-Type: text/html; charset=UTF-8\r\n");
            sb.append("Content-Transfer-Encoding: base64\r\n\r\n");
            sb.append(Base64.getMimeEncoder(76, new byte[]{'\r', '\n'})
                    .encodeToString(htmlBody.getBytes(StandardCharsets.UTF_8)));
            sb.append("\r\n\r\n");
        }
        sb.append("--").append(boundary).append("--\r\n");
        return sb.toString();
    }
}
