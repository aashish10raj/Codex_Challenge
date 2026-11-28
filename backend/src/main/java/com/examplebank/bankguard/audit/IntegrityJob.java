package com.examplebank.bankguard.audit;

import com.examplebank.bankguard.api.Contracts.Integrity;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class IntegrityJob {
    private final FoundationAudit audit;

    public IntegrityJob(FoundationAudit audit) { this.audit = audit; }

    @Scheduled(initialDelayString = "${bankguard.integrity-interval-ms:60000}",
            fixedDelayString = "${bankguard.integrity-interval-ms:60000}")
    public void run() {
        Integrity result;
        try {
            result = audit.verify();
        } catch (RuntimeException failure) {
            audit.recordIntegrity("ERROR", null);
            return;
        }
        audit.recordIntegrity(result.valid() ? "VALID" : "TAMPERED", result);
    }
}
