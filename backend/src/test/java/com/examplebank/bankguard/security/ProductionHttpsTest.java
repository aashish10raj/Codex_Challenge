package com.examplebank.bankguard.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;

class ProductionHttpsTest {
    private final ProductionHttps filter = new ProductionHttps(new ObjectMapper());

    @Test
    void rejectsPlainApplicationTrafficEvenWithAnUntrustedForwardedHeader() throws Exception {
        var request = new MockHttpServletRequest("POST", "/auth/login");
        request.setServletPath("/auth/login");
        request.addHeader("X-Forwarded-Proto", "https");
        var response = new MockHttpServletResponse();
        filter.doFilter(request, response, (req, res) -> { throw new AssertionError("Request accepted"); });
        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(response.getContentAsString()).contains("HTTPS_REQUIRED");
    }

    @Test
    void allowsInternalReadinessAndSetsHstsForSecureRequests() throws Exception {
        var probe = new MockHttpServletRequest("GET", "/health");
        probe.setServletPath("/health");
        var response = new MockHttpServletResponse();
        filter.doFilter(probe, response, (req, res) -> {});
        assertThat(response.getStatus()).isEqualTo(200);

        var secure = new MockHttpServletRequest("GET", "/v1/audit");
        secure.setSecure(true);
        var secureResponse = new MockHttpServletResponse();
        filter.doFilter(secure, secureResponse, (req, res) -> {});
        assertThat(secureResponse.getHeader("Strict-Transport-Security")).isEqualTo("max-age=31536000");
    }
}
