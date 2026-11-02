package com.voidreclaimer.api.relic;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Map;

/**
 * Something an artifact can have, from the datapack registry {@code void_reclaimer:artifact_trait}
 * ({@code data/<namespace>/void_reclaimer/artifact_trait/<name>.json}). Server only: an artifact carries the numbers it rolled.
 *
 * @param good    a buff, which grows with the artifact's tier; a debuff stays as it is
 * @param effects what it adds to each stat, as a share: 0.15 is 15% more
 */
public record ArtifactTrait(boolean good, Map<ArtifactStat, Float> effects) {
    public static final Codec<ArtifactTrait> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.BOOL.fieldOf("good").forGetter(ArtifactTrait::good),
            Codec.unboundedMap(ArtifactStat.CODEC, Codec.FLOAT).fieldOf("effects").forGetter(ArtifactTrait::effects)
    ).apply(instance, ArtifactTrait::new));

    public ArtifactTrait {
        effects = Map.copyOf(effects);
    }
}
