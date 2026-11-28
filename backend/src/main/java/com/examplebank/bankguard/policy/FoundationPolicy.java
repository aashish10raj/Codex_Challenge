package com.examplebank.bankguard.policy;

import com.examplebank.bankguard.api.Contracts.Policy;
import com.examplebank.bankguard.detection.PolicyLoader;
import com.examplebank.bankguard.detection.RuleScanner.Snapshot;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.*;
import org.springframework.stereotype.Service;

@Service
@EnableScheduling
public class FoundationPolicy {
    private final Snapshot baseline;
    private final Path external;
    private byte[] lastAccepted;
    private String lastVersion;
    private volatile Snapshot current;

    public FoundationPolicy(@Value("${bankguard.policy-file:}") String file) {
        external = file.isBlank() ? null : Path.of(file);
        try (var in = getClass().getResourceAsStream("/detection-policy.yml")) {
            baseline = PolicyLoader.parse(in.readNBytes(65537));
        } catch (Exception ignored) {
            throw new IllegalStateException("invalid-bundled-policy");
        }
        current = baseline;
        reload();
        snapshot();
    }

    @Scheduled(fixedDelayString = "${bankguard.policy-poll-ms:1000}")
    public synchronized void reload() {
        if (external == null) return;
        try (var in = Files.newInputStream(external)) {
            byte[] bytes = in.readNBytes(65537);
            if (current != null && Arrays.equals(bytes, lastAccepted)) return;
            var overlay = PolicyLoader.parse(bytes);
            if (overlay.version().equals(baseline.version()) || (overlay.version().equals(lastVersion)
                    && !Arrays.equals(bytes, lastAccepted))) throw new IllegalArgumentException();
            var rules = new ArrayList<>(baseline.rules());
            for (var rule : overlay.rules()) {
                if (rules.stream().anyMatch(r -> r.id().equals(rule.id()))) throw new IllegalArgumentException();
                rules.add(rule);
            }
            lastAccepted = bytes;
            lastVersion = overlay.version();
            current = new Snapshot(lastVersion, rules);
        } catch (Exception ignored) {
            current = null;
        }
    }

    public Snapshot snapshot() {
        Snapshot active = current;
        if (active == null) throw new IllegalStateException("screening-unavailable");
        return active;
    }

    public Policy active() {
        Snapshot policy = snapshot();
        // Nine PII detectors, secret detection and the context heuristic are always active.
        return new Policy(policy.version(), policy.rules().size() + 11);
    }
}
