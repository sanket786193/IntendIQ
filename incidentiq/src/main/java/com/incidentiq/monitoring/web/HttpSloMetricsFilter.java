package com.incidentiq.monitoring.web;

import com.incidentiq.monitoring.metrics.SloErrorBudgetMetrics;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Records HTTP availability SLI/SLO events without high-cardinality URL path tags.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 20)
public class HttpSloMetricsFilter extends OncePerRequestFilter {

    private final ObjectProvider<SloErrorBudgetMetrics> sloMetricsProvider;

    public HttpSloMetricsFilter(ObjectProvider<SloErrorBudgetMetrics> sloMetricsProvider) {
        this.sloMetricsProvider = sloMetricsProvider;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String uri = request.getRequestURI();
        return uri == null || !uri.startsWith("/api/v1/");
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        boolean unhandledException = false;
        try {
            filterChain.doFilter(request, response);
        } catch (IOException | ServletException | RuntimeException ex) {
            unhandledException = true;
            throw ex;
        } finally {
            SloErrorBudgetMetrics sloMetrics = sloMetricsProvider.getIfAvailable();
            if (sloMetrics != null) {
                boolean failed = unhandledException || response.getStatus() >= 500;
                String uri = request.getRequestURI();
                if (uri != null && uri.startsWith("/api/v1/logs/ingest")) {
                    sloMetrics.recordOutcome(SloErrorBudgetMetrics.INGESTION_AVAILABILITY_SLO, failed);
                } else {
                    sloMetrics.recordOutcome(SloErrorBudgetMetrics.API_AVAILABILITY_SLO, failed);
                }
            }
        }
    }
}
