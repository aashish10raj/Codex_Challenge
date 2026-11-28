package com.examplebank.bankguard;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.*;
import static org.assertj.core.api.Assertions.assertThat;

class FoundationTest extends PostgresIntegrationTest {
    @Autowired TestRestTemplate http;

    @Test
    void healthIncludesPostgres() {
        var result = http.getForEntity("/actuator/health", JsonNode.class);
        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(result.getBody().path("status").asText()).isEqualTo("UP");
    }

    @Test
    void serviceKeyIsConfinedToScreening() {
        var headers = new HttpHeaders();
        headers.set("X-API-Key", API_KEY);
        var message = new HttpEntity<>(Map.of("text", "Synthetic Example Bank enquiry"), headers);
        var screen = http.postForEntity("/v1/screen/input", message, JsonNode.class);
        assertThat(screen.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(screen.getBody().path("action").asText()).isEqualTo("ALLOW");
        assertThat(screen.getBody().path("requestId").asText()).isEqualTo(screen.getHeaders().getFirst("X-Request-ID"));
        assertThat(http.exchange("/v1/audit", HttpMethod.GET, new HttpEntity<>(headers), String.class)
                .getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(http.postForEntity("/v1/screen/output", Map.of("text","demo"), String.class)
                .getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void invalidAndOversizedBodiesProduceSafeErrors() {
        var headers = new HttpHeaders();
        headers.set("X-API-Key", API_KEY);
        headers.setContentType(MediaType.APPLICATION_JSON);
        var oversized = new HttpEntity<>(Map.of("text", "₹".repeat(3000)), headers);
        assertThat(http.postForEntity("/v1/screen/input", oversized, String.class)
                .getStatusCode()).isEqualTo(HttpStatus.PAYLOAD_TOO_LARGE);
        var envelope = new HttpEntity<>(Map.of("text", "a".repeat(32769)), headers);
        assertThat(http.postForEntity("/v1/screen/output", envelope, String.class)
                .getStatusCode()).isEqualTo(HttpStatus.PAYLOAD_TOO_LARGE);
        var malformed = new HttpEntity<>("{synthetic-body-marker", headers);
        var result = http.postForEntity("/v1/screen/input", malformed, JsonNode.class);
        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(result.getBody().size()).isEqualTo(2);
        assertThat(result.getBody().path("code").asText()).isEqualTo("INVALID_REQUEST");
        assertThat(result.getBody().path("requestId").asText()).isEqualTo(result.getHeaders().getFirst("X-Request-ID"));
    }

    @Test
    void humanLoginGrantsReviewerReadsButCannotScreen() {
        for (var user : Map.of("demo-admin", ADMIN_PASSWORD, "demo-analyst", ANALYST_PASSWORD).entrySet()) {
            var session = http.postForEntity("/auth/login",
                    Map.of("username", user.getKey(), "password", user.getValue()), JsonNode.class);
            assertThat(session.getStatusCode()).isEqualTo(HttpStatus.OK);
            var headers = new HttpHeaders();
            headers.setBearerAuth(session.getBody().path("accessToken").asText());
            var integrity = http.exchange("/v1/audit/verify", HttpMethod.GET,
                    new HttpEntity<>(headers), JsonNode.class);
            assertThat(integrity.getBody().path("valid").asBoolean()).isTrue();
            var message = new HttpEntity<>(Map.of("text","Synthetic enquiry"), headers);
            assertThat(http.postForEntity("/v1/chat/proxy", message, String.class)
                    .getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(http.postForEntity("/v1/screen/input", message, String.class)
                    .getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        }
    }
}
