package com.voidreclaimer.relic;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.relic.ArtifactStat;
import com.voidreclaimer.api.relic.ArtifactTrait;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.resources.ResourceKey;

/** The traits the mod ships. A pack adds more with a data file. */
public final class BuiltinTraits {
    public static final Map<ResourceKey<ArtifactTrait>, ArtifactTrait> ALL = build();

    private BuiltinTraits() {}

    private static Map<ResourceKey<ArtifactTrait>, ArtifactTrait> build() {
        Map<ResourceKey<ArtifactTrait>, ArtifactTrait> traits = new LinkedHashMap<>();
        buff(traits, "faster", Map.of(ArtifactStat.WORK_SPEED, 0.15f));
        buff(traits, "thrifty", Map.of(ArtifactStat.USE_ENERGY, -0.15f));
        buff(traits, "enduring", Map.of(ArtifactStat.WEAR, -0.2f));
        buff(traits, "reaching", Map.of(ArtifactStat.REACH, 0.15f));
        buff(traits, "light", Map.of(ArtifactStat.MASS, -0.15f));
        buff(traits, "mighty", Map.of(ArtifactStat.THRUST, 0.12f));
        buff(traits, "swift", Map.of(ArtifactStat.TOP_SPEED, 0.1f));
        buff(traits, "capacious", Map.of(ArtifactStat.ENERGY_CAPACITY, 0.2f, ArtifactStat.STORAGE, 0.2f));
        buff(traits, "sturdy", Map.of(ArtifactStat.MAX_HEALTH, 0.2f));
        buff(traits, "sunlit", Map.of(ArtifactStat.SOLAR, 0.25f));
        debuff(traits, "hungry", Map.of(ArtifactStat.USE_ENERGY, 0.3f));
        debuff(traits, "brittle", Map.of(ArtifactStat.WEAR, 0.5f));
        debuff(traits, "heavy", Map.of(ArtifactStat.MASS, 0.3f));
        debuff(traits, "slow", Map.of(ArtifactStat.WORK_SPEED, -0.2f));
        debuff(traits, "unstable", Map.of(ArtifactStat.MISFIRE, 0.05f));
        debuff(traits, "leaky", Map.of(ArtifactStat.DRAIN, 0.2f));
        debuff(traits, "sluggish", Map.of(ArtifactStat.TOP_SPEED, -0.15f));
        debuff(traits, "cramped", Map.of(ArtifactStat.ENERGY_CAPACITY, -0.2f, ArtifactStat.STORAGE, -0.2f));
        debuff(traits, "frail", Map.of(ArtifactStat.MAX_HEALTH, -0.25f));
        debuff(traits, "shaded", Map.of(ArtifactStat.SOLAR, -0.3f));
        return traits;
    }

    private static void buff(Map<ResourceKey<ArtifactTrait>, ArtifactTrait> traits, String name, Map<ArtifactStat, Float> effects) {
        traits.put(ResourceKey.create(VoidReclaimerRegistries.ARTIFACT_TRAIT, VoidReclaimer.id(name)), new ArtifactTrait(true, effects));
    }

    private static void debuff(Map<ResourceKey<ArtifactTrait>, ArtifactTrait> traits, String name, Map<ArtifactStat, Float> effects) {
        traits.put(ResourceKey.create(VoidReclaimerRegistries.ARTIFACT_TRAIT, VoidReclaimer.id(name)), new ArtifactTrait(false, effects));
    }
}
