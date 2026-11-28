package com.examplebank.bankguard.policy;

import com.examplebank.bankguard.api.Contracts.Policy;
import org.springframework.stereotype.Service;

@Service
public class FoundationPolicy {
    public Policy active() {
        return new Policy("0.1.0", 0);
    }
}
