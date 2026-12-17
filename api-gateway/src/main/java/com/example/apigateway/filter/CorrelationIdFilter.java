package com.example.apigateway.filter;

import com.example.apigateway.client.LogClient;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;


@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CorrelationIdFilter extends OncePerRequestFilter {

    public static final String HEADER = "X-Correlation-Id";
    public static final String MDC_KEY = "correlationId";

    private static final Pattern VALID_ID = Pattern.compile("[A-Za-z0-9._-]{1,64}");

    private static final Logger log = LoggerFactory.getLogger(CorrelationIdFilter.class);

    private final LogClient logClient;

    public CorrelationIdFilter(LogClient logClient) {
        this.logClient = logClient;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String correlationId = resolveCorrelationId(request.getHeader(HEADER));
        long start = System.nanoTime();

        response.setHeader(HEADER, correlationId);
        MDC.put(MDC_KEY, correlationId);
        try {
            chain.doFilter(new CorrelationIdRequest(request, correlationId), response);
        } finally {
            long elapsedMs = (System.nanoTime() - start) / 1_000_000;
            log.info("[{}] {} {} -> {} ({} ms)", correlationId, request.getMethod(),
                    request.getRequestURI(), response.getStatus(), elapsedMs);
            if (!request.getRequestURI().startsWith("/actuator")) {
                // La gateway no valida el JWT, así que no sabe quién es el usuario: eso lo registran los servicios.
                logClient.registrar(correlationId, request.getMethod(), request.getRequestURI(),
                        response.getStatus(), elapsedMs, null, null);
            }
            MDC.remove(MDC_KEY);
        }
    }

    static String resolveCorrelationId(String incoming) {
        if (incoming != null && VALID_ID.matcher(incoming).matches()) {
            return incoming;
        }
        return UUID.randomUUID().toString();
    }

    /** Peticion envuelta que fija {@code X-Correlation-Id} para que la gateway lo reenvie. */
    private static final class CorrelationIdRequest extends HttpServletRequestWrapper {

        private final String correlationId;

        CorrelationIdRequest(HttpServletRequest request, String correlationId) {
            super(request);
            this.correlationId = correlationId;
        }

        @Override
        public String getHeader(String name) {
            return HEADER.equalsIgnoreCase(name) ? correlationId : super.getHeader(name);
        }

        @Override
        public Enumeration<String> getHeaders(String name) {
            return HEADER.equalsIgnoreCase(name)
                    ? Collections.enumeration(List.of(correlationId))
                    : super.getHeaders(name);
        }

        @Override
        public Enumeration<String> getHeaderNames() {
            List<String> names = Collections.list(super.getHeaderNames());
            names.removeIf(HEADER::equalsIgnoreCase);
            names.add(HEADER);
            return Collections.enumeration(names);
        }
    }
}
