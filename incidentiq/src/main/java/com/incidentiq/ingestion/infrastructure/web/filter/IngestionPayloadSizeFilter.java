package com.incidentiq.ingestion.infrastructure.web.filter;

import com.incidentiq.common.response.ProblemDetailFactory;
import com.incidentiq.ingestion.infrastructure.config.IngestionProperties;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.ObjectMapper;

/**
 * Enforces configured maximum HTTP payload bytes ({@code 2 MiB} default) on ingestion routes
 * before Jackson deserialization to protect against oversized payload memory spikes.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 20)
public class IngestionPayloadSizeFilter extends OncePerRequestFilter {

    private final IngestionProperties properties;
    private final ObjectMapper objectMapper;

    public IngestionPayloadSizeFilter(
            ObjectProvider<IngestionProperties> propertiesProvider,
            ObjectMapper objectMapper
    ) {
        this.properties = propertiesProvider.getIfAvailable(IngestionProperties::new);
        this.objectMapper = objectMapper;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String uri = request.getRequestURI();
        return uri == null || !uri.startsWith("/api/v1/logs/ingest");
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        int maxBytes = properties.getMaxPayloadBytes();
        long contentLength = request.getContentLengthLong();
        if (contentLength > maxBytes) {
            writePayloadTooLarge(request, response, maxBytes);
            return;
        }

        BoundedRequestWrapper boundedRequest = new BoundedRequestWrapper(request, maxBytes);
        try {
            filterChain.doFilter(boundedRequest, response);
        } catch (PayloadLimitExceededException ex) {
            if (!response.isCommitted()) {
                writePayloadTooLarge(request, response, maxBytes);
            }
        }
    }

    private void writePayloadTooLarge(HttpServletRequest request, HttpServletResponse response, int maxBytes)
            throws IOException {
        ProblemDetail problem = ProblemDetailFactory.create(
                HttpStatus.valueOf(413),
                "Ingestion request payload exceeds maximum allowed size of " + maxBytes + " bytes",
                request.getRequestURI()
        );
        response.setStatus(413);
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        objectMapper.writeValue(response.getOutputStream(), problem);
    }

    private static final class BoundedRequestWrapper extends HttpServletRequestWrapper {
        private final int maxBytes;

        private BoundedRequestWrapper(HttpServletRequest request, int maxBytes) {
            super(request);
            this.maxBytes = maxBytes;
        }

        @Override
        public ServletInputStream getInputStream() throws IOException {
            ServletInputStream delegate = super.getInputStream();
            return new ServletInputStream() {
                private long readBytes = 0;

                @Override
                public int read() throws IOException {
                    int b = delegate.read();
                    if (b != -1 && ++readBytes > maxBytes) {
                        throw new PayloadLimitExceededException();
                    }
                    return b;
                }

                @Override
                public int read(byte[] b, int off, int len) throws IOException {
                    int n = delegate.read(b, off, len);
                    if (n > 0) {
                        readBytes += n;
                        if (readBytes > maxBytes) {
                            throw new PayloadLimitExceededException();
                        }
                    }
                    return n;
                }

                @Override
                public boolean isFinished() {
                    return delegate.isFinished();
                }

                @Override
                public boolean isReady() {
                    return delegate.isReady();
                }

                @Override
                public void setReadListener(ReadListener readListener) {
                    delegate.setReadListener(readListener);
                }
            };
        }

        @Override
        public BufferedReader getReader() throws IOException {
            return new BufferedReader(new InputStreamReader(getInputStream(), StandardCharsets.UTF_8));
        }
    }

    private static final class PayloadLimitExceededException extends RuntimeException {
    }
}
