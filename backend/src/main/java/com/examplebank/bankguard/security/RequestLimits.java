package com.examplebank.bankguard.security;

import com.examplebank.bankguard.api.Errors;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Clock;
import java.util.EnumMap;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 1)
public class RequestLimits extends OncePerRequestFilter {
    public static final int MAX_BODY_BYTES = 32 * 1024;
    private static final long WINDOW_SECONDS = 60;

    private enum Group {
        LOGIN(30), VERIFY(12), OVERRIDE(60), API(1200);
        final int capacity;
        Group(int capacity) { this.capacity = capacity; }
    }

    private record Window(long end, int count) {}
    private final EnumMap<Group, Window> windows = new EnumMap<>(Group.class);
    private final ObjectMapper json;
    private final Clock clock;

    @Autowired
    public RequestLimits(ObjectMapper json) { this(json, Clock.systemUTC()); }

    RequestLimits(ObjectMapper json, Clock clock) {
        this.json = json;
        this.clock = clock;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (request.getContentLengthLong() > MAX_BODY_BYTES) {
            reject(request, response, 413, "MESSAGE_TOO_LARGE");
            return;
        }
        String path = request.getServletPath();
        if (!"/actuator/health".equals(path) && !"/health".equals(path)) {
            long retryAfter = retryAfter(group(path));
            if (retryAfter > 0) {
                response.setHeader("Retry-After", Long.toString(retryAfter));
                reject(request, response, 429, "RATE_LIMITED");
                return;
            }
        }
        chain.doFilter(request, response);
    }

    private void reject(HttpServletRequest request, HttpServletResponse response, int status, String code)
            throws IOException {
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("Content-Security-Policy", "default-src 'none'; frame-ancestors 'none'");
        response.setHeader("Referrer-Policy", "no-referrer");
        Errors.write(json, request, response, status, code);
    }

    private static Group group(String path) {
        if ("/auth/login".equals(path)) return Group.LOGIN;
        if ("/v1/audit/verify".equals(path)) return Group.VERIFY;
        if (path.startsWith("/v1/audit/") && path.endsWith("/override")) return Group.OVERRIDE;
        return Group.API;
    }

    // SEC-01. Fixed buckets keep limiter state bounded and independent of forwarded headers.
    private synchronized long retryAfter(Group group) {
        long now = clock.instant().getEpochSecond();
        var window = windows.get(group);
        if (window == null || now >= window.end()) window = new Window(now + WINDOW_SECONDS, 0);
        if (window.count() >= group.capacity) return Math.min(WINDOW_SECONDS, window.end() - now);
        windows.put(group, new Window(window.end(), window.count() + 1));
        return 0;
    }
}
