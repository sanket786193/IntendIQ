package com.incidentiq.notification.infrastructure.sse;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

@Component
@Validated
@ConfigurationProperties(prefix = "incidentiq.sse")
public class SseProperties {

    private boolean enabled = true;
    @NotNull
    private Duration emitterTimeout = Duration.ofMinutes(15);
    @NotNull
    private Duration heartbeatInterval = Duration.ofSeconds(20);
    @Min(1)
    private int maxConnectionsPerUser = 5;
    @Min(1)
    private int maxConnectionsPerProject = 100;
    @NotNull
    private Duration membershipCheckInterval = Duration.ofSeconds(60);

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public Duration getEmitterTimeout() { return emitterTimeout; }
    public void setEmitterTimeout(Duration emitterTimeout) { this.emitterTimeout = emitterTimeout; }
    public Duration getHeartbeatInterval() { return heartbeatInterval; }
    public void setHeartbeatInterval(Duration heartbeatInterval) { this.heartbeatInterval = heartbeatInterval; }
    public int getMaxConnectionsPerUser() { return maxConnectionsPerUser; }
    public void setMaxConnectionsPerUser(int maxConnectionsPerUser) { this.maxConnectionsPerUser = maxConnectionsPerUser; }
    public int getMaxConnectionsPerProject() { return maxConnectionsPerProject; }
    public void setMaxConnectionsPerProject(int maxConnectionsPerProject) { this.maxConnectionsPerProject = maxConnectionsPerProject; }
    public Duration getMembershipCheckInterval() { return membershipCheckInterval; }
    public void setMembershipCheckInterval(Duration membershipCheckInterval) { this.membershipCheckInterval = membershipCheckInterval; }
}
