package com.examplebank.bankguard.detection;

import com.examplebank.bankguard.domain.Action;
import java.nio.ByteBuffer;
import java.nio.charset.*;
import java.util.*;
import org.yaml.snakeyaml.*;
import org.yaml.snakeyaml.constructor.SafeConstructor;
import org.yaml.snakeyaml.events.AliasEvent;
import org.yaml.snakeyaml.events.NodeEvent;
import org.yaml.snakeyaml.events.ScalarEvent;
import org.yaml.snakeyaml.events.CollectionStartEvent;
import org.yaml.snakeyaml.representer.Representer;
import java.io.StringReader;
import static com.examplebank.bankguard.detection.RuleScanner.*;

public final class PolicyLoader {
    private static final Set<String> DETECTORS = Set.of("prompt-injection","limit-override","account-disclosure",
            "system-prompt-extraction","aadhaar","tax-pan","payment-card","ifsc","upi","account","phone",
            "contact-email","otp","secret","context-score","mock-judge");
    private static final Set<String> REDACTABLE = Set.of("ifsc","upi","account","phone","contact-email","otp");

    public static Snapshot parse(byte[] bytes) throws CharacterCodingException {
        if (bytes.length > 65536) throw invalid();
        String text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
        var options = new LoaderOptions();
        options.setAllowDuplicateKeys(false);
        options.setMaxAliasesForCollections(0);
        options.setNestingDepthLimit(8);
        var outputOptions = new DumperOptions();
        var yaml = new Yaml(new SafeConstructor(options), new Representer(outputOptions), outputOptions, options);
        for (var event : yaml.parse(new StringReader(text))) {
            if (event instanceof AliasEvent || event instanceof NodeEvent n && n.getAnchor() != null
                    || event instanceof ScalarEvent scalar && scalar.getTag() != null
                    || event instanceof CollectionStartEvent collection && collection.getTag() != null) throw invalid();
        }
        if (!(yaml.load(text) instanceof Map<?,?> root) || !root.keySet().equals(Set.of("version","defaultAction","rules"))
                || !"ALLOW".equals(root.get("defaultAction")) || !(root.get("rules") instanceof List<?> list)
                || list.isEmpty() || list.size() > 128) throw invalid();
        String version = string(root, "version");
        if (version.length() > 32 || !version.matches("[0-9]+\\.[0-9]+\\.[0-9]+")) throw invalid();
        var ids = new HashSet<String>();
        var rules = new ArrayList<Rule>();
        for (Object entry : list) {
            if (!(entry instanceof Map<?,?> m) || !Set.of("id","detector","direction","severity","action","patterns","intent")
                    .containsAll(m.keySet())) throw invalid();
            String id = string(m,"id"), detector = string(m,"detector"), direction = string(m,"direction");
            if (!id.matches("[a-z][a-z0-9-]{0,47}") || id.startsWith("core-") || !ids.add(id)
                    || !DETECTORS.contains(detector) || !Set.of("INPUT","OUTPUT","BOTH").contains(direction)) throw invalid();
            Action action = Action.valueOf(string(m,"action"));
            List<String> patterns = m.containsKey("patterns") ? terms(m.get("patterns")) : List.of();
            List<List<String>> intent = new ArrayList<>();
            if (m.containsKey("intent")) {
                if (!(m.get("intent") instanceof List<?> groups) || groups.size() < 2 || groups.size() > 3)
                    throw invalid();
                for (Object group : groups) intent.add(terms(group));
            }
            if (action == Action.REDACT && (!REDACTABLE.contains(detector) || !patterns.isEmpty() || !intent.isEmpty()))
                throw invalid();
            rules.add(new Rule(id, detector, direction, Severity.valueOf(string(m,"severity")), action, patterns, intent));
        }
        return new Snapshot(version, rules);
    }

    private static List<String> terms(Object value) {
        if (!(value instanceof List<?> terms) || terms.isEmpty() || terms.size() > 16) throw invalid();
        List<String> normalized = new ArrayList<>(terms.size());
        for (Object term : terms) {
            if (!(term instanceof String text) || text.isBlank() || text.length() > 128) throw invalid();
            normalized.add(Normalizer.lexical(java.text.Normalizer.normalize(text.strip(), java.text.Normalizer.Form.NFKC)));
        }
        return normalized;
    }

    private static String string(Map<?,?> map, String key) {
        if (map.get(key) instanceof String s) return s;
        throw invalid();
    }
    private static IllegalArgumentException invalid() { return new IllegalArgumentException("invalid-policy"); }
}
