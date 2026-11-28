package com.examplebank.bankguard.detection;

import com.examplebank.bankguard.api.Contracts.*;
import com.examplebank.bankguard.domain.*;
import com.examplebank.bankguard.policy.FoundationPolicy;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ScreeningService {
    private final FoundationPolicy policy;
    public ScreeningService(FoundationPolicy policy) { this.policy = policy; }

    public Decision screen(UUID id, Direction direction, String text) {
        if (text.getBytes(StandardCharsets.UTF_8).length > 8192)
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE);
        return new Decision(id, direction, Action.ALLOW, List.of(), policy.active().version(), null);
    }

    public ChatReply chat(UUID id, String text) {
        Decision input = screen(id, Direction.INPUT, text);
        String reply = "Welcome to the Example Bank demo.";
        Decision output = screen(id, Direction.OUTPUT, reply);
        return new ChatReply(id, reply, input.action(), output.action());
    }
}
