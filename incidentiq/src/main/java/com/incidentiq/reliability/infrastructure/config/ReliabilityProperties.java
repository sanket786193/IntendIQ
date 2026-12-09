package com.incidentiq.reliability.infrastructure.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

@Component
@ConfigurationProperties(prefix = "incidentiq.reliability")
public class ReliabilityProperties {

    private boolean redisEnabled = false;
    private String instanceId = "";
    private List<String> trustedProxies = new ArrayList<>(List.of(
            "127.0.0.1", "::1", "10.0.0.0/8", "172.16.0.0/12", "192.168.0.0/16"));
    private Cache cache = new Cache();
    private RateLimit rateLimit = new RateLimit();
    private Backpressure backpressure = new Backpressure();
    private Shutdown shutdown = new Shutdown();

    public boolean isRedisEnabled() {
        return redisEnabled;
    }

    public void setRedisEnabled(boolean redisEnabled) {
        this.redisEnabled = redisEnabled;
    }

    public String getInstanceId() {
        return instanceId;
    }

    public void setInstanceId(String instanceId) {
        this.instanceId = instanceId;
    }

    public List<String> getTrustedProxies() {
        return trustedProxies;
    }

    public void setTrustedProxies(List<String> trustedProxies) {
        this.trustedProxies = trustedProxies != null ? new ArrayList<>(trustedProxies) : new ArrayList<>();
    }

    public Cache getCache() {
        return cache;
    }

    public void setCache(Cache cache) {
        this.cache = cache;
    }

    public RateLimit getRateLimit() {
        return rateLimit;
    }

    public void setRateLimit(RateLimit rateLimit) {
        this.rateLimit = rateLimit;
    }

    public Backpressure getBackpressure() {
        return backpressure;
    }

    public void setBackpressure(Backpressure backpressure) {
        this.backpressure = backpressure;
    }

    public Shutdown getShutdown() {
        return shutdown;
    }

    public void setShutdown(Shutdown shutdown) {
        this.shutdown = shutdown;
    }

    public static class Cache {
        private boolean enabled = true;
        private Duration projectMetadataTtl = Duration.ofMinutes(10);
        private Duration serviceMetadataTtl = Duration.ofMinutes(10);
        private Duration dashboardOverviewTtl = Duration.ofSeconds(45);
        private Duration incidentStatsTtl = Duration.ofSeconds(45);
        private Duration detectionRulesTtl = Duration.ofMinutes(10);
        private double jitterRatio = 0.15;
        private Duration stampedeLockTimeout = Duration.ofMillis(150);

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public Duration getProjectMetadataTtl() {
            return projectMetadataTtl;
        }

        public void setProjectMetadataTtl(Duration projectMetadataTtl) {
            this.projectMetadataTtl = projectMetadataTtl;
        }

        public Duration getServiceMetadataTtl() {
            return serviceMetadataTtl;
        }

        public void setServiceMetadataTtl(Duration serviceMetadataTtl) {
            this.serviceMetadataTtl = serviceMetadataTtl;
        }

        public Duration getDashboardOverviewTtl() {
            return dashboardOverviewTtl;
        }

        public void setDashboardOverviewTtl(Duration dashboardOverviewTtl) {
            this.dashboardOverviewTtl = dashboardOverviewTtl;
        }

        public Duration getIncidentStatsTtl() {
            return incidentStatsTtl;
        }

        public void setIncidentStatsTtl(Duration incidentStatsTtl) {
            this.incidentStatsTtl = incidentStatsTtl;
        }

        public Duration getDetectionRulesTtl() {
            return detectionRulesTtl;
        }

        public void setDetectionRulesTtl(Duration detectionRulesTtl) {
            this.detectionRulesTtl = detectionRulesTtl;
        }

        public double getJitterRatio() {
            return jitterRatio;
        }

        public void setJitterRatio(double jitterRatio) {
            this.jitterRatio = jitterRatio;
        }

        public Duration getStampedeLockTimeout() {
            return stampedeLockTimeout;
        }

        public void setStampedeLockTimeout(Duration stampedeLockTimeout) {
            this.stampedeLockTimeout = stampedeLockTimeout;
        }
    }

    public static class RateLimit {
        private int apiManagementPerMinute = 120;
        private int aiInvestigationPerHour = 10;
        private int knowledgeUploadPerHour = 20;
        private int ruleSimulationPerHour = 10;
        private int integrationTestPerHour = 5;

        public int getApiManagementPerMinute() {
            return apiManagementPerMinute;
        }

        public void setApiManagementPerMinute(int apiManagementPerMinute) {
            this.apiManagementPerMinute = apiManagementPerMinute;
        }

        public int getAiInvestigationPerHour() {
            return aiInvestigationPerHour;
        }

        public void setAiInvestigationPerHour(int aiInvestigationPerHour) {
            this.aiInvestigationPerHour = aiInvestigationPerHour;
        }

        public int getKnowledgeUploadPerHour() {
            return knowledgeUploadPerHour;
        }

        public void setKnowledgeUploadPerHour(int knowledgeUploadPerHour) {
            this.knowledgeUploadPerHour = knowledgeUploadPerHour;
        }

        public int getRuleSimulationPerHour() {
            return ruleSimulationPerHour;
        }

        public void setRuleSimulationPerHour(int ruleSimulationPerHour) {
            this.ruleSimulationPerHour = ruleSimulationPerHour;
        }

        public int getIntegrationTestPerHour() {
            return integrationTestPerHour;
        }

        public void setIntegrationTestPerHour(int integrationTestPerHour) {
            this.integrationTestPerHour = integrationTestPerHour;
        }
    }

    public static class Backpressure {
        private boolean enabled = true;
        private double elevatedDbPoolUtilization = 0.75;
        private double criticalDbPoolUtilization = 0.90;
        private long elevatedOutboxBacklog = 5000L;
        private long criticalOutboxBacklog = 15000L;
        private double elevatedHeapUtilization = 0.80;
        private double criticalHeapUtilization = 0.92;
        private double recoveryHysteresisFactor = 0.80;
        private int retryAfterElevatedSeconds = 5;
        private int retryAfterCriticalSeconds = 15;

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public double getElevatedDbPoolUtilization() {
            return elevatedDbPoolUtilization;
        }

        public void setElevatedDbPoolUtilization(double elevatedDbPoolUtilization) {
            this.elevatedDbPoolUtilization = elevatedDbPoolUtilization;
        }

        public double getCriticalDbPoolUtilization() {
            return criticalDbPoolUtilization;
        }

        public void setCriticalDbPoolUtilization(double criticalDbPoolUtilization) {
            this.criticalDbPoolUtilization = criticalDbPoolUtilization;
        }

        public long getElevatedOutboxBacklog() {
            return elevatedOutboxBacklog;
        }

        public void setElevatedOutboxBacklog(long elevatedOutboxBacklog) {
            this.elevatedOutboxBacklog = elevatedOutboxBacklog;
        }

        public long getCriticalOutboxBacklog() {
            return criticalOutboxBacklog;
        }

        public void setCriticalOutboxBacklog(long criticalOutboxBacklog) {
            this.criticalOutboxBacklog = criticalOutboxBacklog;
        }

        public double getElevatedHeapUtilization() {
            return elevatedHeapUtilization;
        }

        public void setElevatedHeapUtilization(double elevatedHeapUtilization) {
            this.elevatedHeapUtilization = elevatedHeapUtilization;
        }

        public double getCriticalHeapUtilization() {
            return criticalHeapUtilization;
        }

        public void setCriticalHeapUtilization(double criticalHeapUtilization) {
            this.criticalHeapUtilization = criticalHeapUtilization;
        }

        public double getRecoveryHysteresisFactor() {
            return recoveryHysteresisFactor;
        }

        public void setRecoveryHysteresisFactor(double recoveryHysteresisFactor) {
            this.recoveryHysteresisFactor = recoveryHysteresisFactor;
        }

        public int getRetryAfterElevatedSeconds() {
            return retryAfterElevatedSeconds;
        }

        public void setRetryAfterElevatedSeconds(int retryAfterElevatedSeconds) {
            this.retryAfterElevatedSeconds = retryAfterElevatedSeconds;
        }

        public int getRetryAfterCriticalSeconds() {
            return retryAfterCriticalSeconds;
        }

        public void setRetryAfterCriticalSeconds(int retryAfterCriticalSeconds) {
            this.retryAfterCriticalSeconds = retryAfterCriticalSeconds;
        }
    }

    public static class Shutdown {
        private Duration drainTimeout = Duration.ofSeconds(20);

        public Duration getDrainTimeout() {
            return drainTimeout;
        }

        public void setDrainTimeout(Duration drainTimeout) {
            this.drainTimeout = drainTimeout;
        }
    }
}
