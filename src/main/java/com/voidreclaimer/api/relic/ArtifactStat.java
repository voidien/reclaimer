package com.voidreclaimer.api.relic;

import com.mojang.serialization.Codec;
import java.util.Locale;
import net.minecraft.util.StringRepresentable;

/** What an artifact's traits can change. Each needs its own rule where the game reads it, so the set is fixed; traits are data. */
public enum ArtifactStat implements StringRepresentable {
    MASS, THRUST, TOP_SPEED, ENERGY_CAPACITY, SOLAR, STORAGE, MAX_HEALTH, REACH, WORK_SPEED, USE_ENERGY, WEAR, DRAIN, MISFIRE;

    public static final Codec<ArtifactStat> CODEC = StringRepresentable.fromEnum(ArtifactStat::values);

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
