package com.examplebank.bankguard.detection;

import com.examplebank.bankguard.api.Contracts.*;
import com.examplebank.bankguard.domain.*;
import com.examplebank.bankguard.policy.FoundationPolicy;
import jakarta.annotation.PreDestroy;
import java.util.UUID;
import java.util.concurrent.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ScreeningService {
    private final FoundationPolicy policy;
    private final DetectionPipeline pipeline;
    private final long timeoutMs;
    private final ThreadPoolExecutor workers = new ThreadPoolExecutor(8, 8, 0, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(16), Thread.ofPlatform().daemon().name("screen-", 0).factory());

    @org.springframework.beans.factory.annotation.Autowired
    public ScreeningService(FoundationPolicy policy, @Value("${bankguard.mock-judge:false}") boolean judge,
                            @Value("${bankguard.scan-timeout-ms:500}") long timeoutMs) {
        this(policy, new DetectionPipeline(judge ? new LlmJudge.Mock() : null), timeoutMs);
    }

    ScreeningService(FoundationPolicy policy, DetectionPipeline pipeline, long timeoutMs) {
        this.policy = policy;
        this.pipeline = pipeline;
        if (timeoutMs < 1 || timeoutMs > 5000) throw new IllegalArgumentException("invalid-scan-timeout");
        this.timeoutMs = timeoutMs;
    }

    @PreDestroy
    public void close() { workers.shutdownNow(); }

    public Decision screen(UUID id, Direction direction, String text) {
        return screen(id, direction, text, policy.snapshot());
    }

    Decision screen(UUID id, Direction direction, String text, RuleScanner.Snapshot snapshot) {
        if (Normalizer.bytes(text) > 8192) throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE);
        Future<DetectionPipeline.Result> task = workers.submit(() -> pipeline.scan(text, direction, snapshot));
        try {
            var result = task.get(timeoutMs, TimeUnit.MILLISECONDS);
            var explanations = result.assessment().explanations();
            return new Decision(id, direction, result.assessment().action(),
                    explanations.stream().map(RiskAggregator.Explanation::ruleId).toList(),
                    snapshot.version(), result.safeText(), explanations);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw unavailable();
        } catch (TimeoutException | ExecutionException e) {
            throw unavailable();
        } finally {
            if (!task.isDone()) task.cancel(true);
        }
    }

    private static ResponseStatusException unavailable() {
        return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE);
    }

}
