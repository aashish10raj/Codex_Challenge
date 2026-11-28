package com.examplebank.bankguard;

import ch.qos.logback.classic.*;
import ch.qos.logback.classic.spi.LoggingEvent;
import com.examplebank.bankguard.config.SafeJsonLayout;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import static org.assertj.core.api.Assertions.assertThat;

class SafeJsonLayoutTest {
    @Test
    void logsOnlyApprovedMetadata() throws Exception {
        var logger = (Logger) LoggerFactory.getLogger("bankguard.request");
        String marker = "synthetic-body-marker";
        var event = new LoggingEvent(getClass().getName(), logger, Level.WARN,
                "message {}", new IllegalArgumentException(marker), new Object[]{marker});
        var id = UUID.randomUUID().toString();
        event.setMDCPropertyMap(Map.of("requestId", id, "status", "400", "unexpected", marker));
        String line = new SafeJsonLayout().doLayout(event);
        assertThat(line).doesNotContain(marker, "Exception", "message");
        var json = new ObjectMapper().readTree(line);
        assertThat(json.size()).isEqualTo(5);
        assertThat(json.path("requestId").asText()).isEqualTo(id);
        assertThat(json.path("status").asInt()).isEqualTo(400);
    }
}
