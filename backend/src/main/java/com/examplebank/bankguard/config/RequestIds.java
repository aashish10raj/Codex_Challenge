package com.examplebank.bankguard.config;

import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.util.UUID;
import org.slf4j.*;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestIds extends OncePerRequestFilter {
    private static final Logger EVENTS = LoggerFactory.getLogger("bankguard.request");
    private static final String ATTRIBUTE = RequestIds.class.getName();

    public static UUID get(HttpServletRequest request) {
        return (UUID) request.getAttribute(ATTRIBUTE);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        UUID id = UUID.randomUUID();
        req.setAttribute(ATTRIBUTE, id);
        res.setHeader("X-Request-ID", id.toString());
        try (var context = MDC.putCloseable("requestId", id.toString())) {
            try {
                chain.doFilter(req, res);
            } finally {
                try (var status = MDC.putCloseable("status", Integer.toString(res.getStatus()))) {
                    EVENTS.info("http_request");
                }
            }
        }
    }
}
