package com.examplebank.bankguard.security;

import com.examplebank.bankguard.api.Errors;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.context.annotation.Profile;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
@Profile("prod")
@Order(Ordered.HIGHEST_PRECEDENCE + 2)
class ProductionHttps extends OncePerRequestFilter {
    private final ObjectMapper json;

    ProductionHttps(ObjectMapper json) { this.json = json; }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        boolean probe = "GET".equals(request.getMethod()) && "/health".equals(request.getServletPath());
        if (!request.isSecure() && !probe) {
            Errors.write(json, request, response, 403, "HTTPS_REQUIRED");
            return;
        }
        if (request.isSecure()) response.setHeader("Strict-Transport-Security", "max-age=31536000");
        chain.doFilter(request, response);
    }
}
