package tech.syren_dev.mod.vwam.village.reputation;

import java.util.Map;

public record ReputationTriggerRule(
        String id,
        String hook,
        float reputationChange,
        float multiplier,
        String multiplierContext,
        boolean enabled
) {
    public float resolveChange(Map<String, Double> context) {
        double contextMultiplier = 1.0;
        if (multiplierContext != null && !multiplierContext.isBlank()) {
            contextMultiplier = context.getOrDefault(multiplierContext, 1.0);
        }
        return (float) (reputationChange * multiplier * contextMultiplier);
    }
}
