package com.examplebank.bankguard.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.*;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import static org.assertj.core.api.Assertions.assertThat;

class RequestLimitsTest {
    @Test
    void SEC_01_limitsLoginIndependentlyOfForwardedHeadersAndOtherRoutes() throws Exception {
        var limit = new RequestLimits(new ObjectMapper(), Clock.fixed(Instant.EPOCH, ZoneOffset.UTC));
        for (int i = 0; i <= 30; i++) {
            var login = new MockHttpServletRequest("POST", "/auth/login");
            login.setServletPath("/auth/login");
            login.addHeader("X-Forwarded-For", "192.0.2." + (i + 1));
            var reply = new MockHttpServletResponse();
            limit.doFilter(login, reply, (req, res) -> {});
            assertThat(reply.getStatus()).isEqualTo(i == 30 ? 429 : 200);
            if (i == 30) assertThat(reply.getHeader("Retry-After")).isEqualTo("60");
        }
        var health = new MockHttpServletRequest("GET", "/actuator/health");
        health.setServletPath("/actuator/health");
        var reply = new MockHttpServletResponse();
        limit.doFilter(health, reply, (req, res) -> {});
        assertThat(reply.getStatus()).isEqualTo(200);
    }
}
