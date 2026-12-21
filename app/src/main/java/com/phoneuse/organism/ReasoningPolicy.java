package com.phoneuse.organism;
import java.util.*;

/** Planning policy only: never invokes a tool or repeats an external side effect. */
public final class ReasoningPolicy {
    private ReasoningPolicy() {}
    public enum Kind { CHAT, VERIFIABLE_REASONING, DEVICE_ACTION, INDEPENDENT_RESEARCH }
    public static int candidates(Kind kind, Homeostasis.Mode mode, int remainingBudget) {
        if (kind != Kind.VERIFIABLE_REASONING || mode != Homeostasis.Mode.NORMAL) return 1;
        return remainingBudget >= 5 ? 5 : remainingBudget >= 3 ? 3 : 1;
    }
    /** Inputs must be canonical answers verified by the caller when a verifier is available. */
    public static Optional<String> strictMajority(List<String> answers) {
        if (answers.isEmpty()) return Optional.empty();
        Map<String,Integer> counts = new HashMap<>();
        for (String answer: answers) {
            if (answer != null && !answer.trim().isEmpty()) counts.merge(answer, 1, Integer::sum);
        }
        return counts.entrySet().stream().filter(e -> e.getValue() > answers.size()/2)
            .map(Map.Entry::getKey).findFirst();
    }
}
