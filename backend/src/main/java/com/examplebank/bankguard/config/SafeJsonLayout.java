package com.examplebank.bankguard.config;

import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.LayoutBase;
import java.time.Instant;
import java.util.UUID;

/** Only typed metadata reaches stdout, including for third-party log events. */
public class SafeJsonLayout extends LayoutBase<ILoggingEvent> {
    @Override
    public String doLayout(ILoggingEvent event) {
        String prefix = "{\"at\":\"" + Instant.ofEpochMilli(event.getTimeStamp())
                + "\",\"level\":\"" + event.getLevel() + "\"";
        if ("bankguard.request".equals(event.getLoggerName())) {
            try {
                UUID id = UUID.fromString(event.getMDCPropertyMap().get("requestId"));
                int status = Integer.parseInt(event.getMDCPropertyMap().get("status"));
                return prefix + ",\"event\":\"http_request\",\"requestId\":\"" + id
                        + "\",\"status\":" + status + "}\n";
            } catch (RuntimeException ignored) {
                // Unrecognised metadata is omitted.
            }
        }
        return prefix + ",\"event\":\"framework\"}\n";
    }
}
