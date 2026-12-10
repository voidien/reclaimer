package com.voidreclaimer.client.render;

import com.voidreclaimer.dyson.DysonTiers;
import com.voidreclaimer.earth.SectorMap;
import com.voidreclaimer.earth.Sectors;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

/**
 * Ruined Earth's night, pure (the owner's answers n1206g-swarm-earth-night and n1206g-swarm-earth-days): the swarm's band of
 * reflected light across the night sky, and restored sectors kept lit after sunset by the swarm's mirrors. Look only: the server's
 * light, and so mob spawning and crops, is untouched. Ruined Earth's dimension type has a fixed time (4000, morning), so none of
 * this shows unless a datapack gives the planet a day cycle.
 */
public final class EarthNightMath {
    /** How dark the sky of a restored sector, fully lit by the mirrors, may get: vanilla's sky darkness at dusk (1 is day). */
    public static final float LIT_SKY_DARKEN = 0.8f;
    /** How much of the night dome's darkening a fully lit sector keeps away. */
    public static final float LIT_DOME_SHARE = 0.75f;
    /** The band's alpha at full night, a full swarm and clear air. */
    public static final float BAND_ALPHA = 0.35f;
    /** The night dome's colours. */
    public static final int NIGHT_ZENITH = 0x070A14;
    public static final int NIGHT_HORIZON = 0x141824;
    /** Samples across a sector line, and their spacing in blocks: the light eases over 32 blocks rather than jumping. */
    private static final int SAMPLES = 5;
    private static final int SPACING = 8;

    private EarthNightMath() {}

    /**
     * 0 by day, 1 in full night, from vanilla's time of day (0 noon, 0.25 sunset, 0.5 midnight): rising as the sun goes from a
     * little above the horizon to some way below it, so dusk and dawn fade.
     */
    public static float night(float timeOfDay) {
        float sunHeight = Mth.cos(timeOfDay * Mth.TWO_PI);
        float t = Mth.clamp((0.1f - sunHeight) / 0.4f, 0f, 1f);
        return t * t * (3f - 2f * t);
    }

    /** The swarm's share of a full one, 0 to 1, by its live satellites: how bright its band is. */
    public static float swarmShare(long liveSatellites) {
        return Mth.clamp(liveSatellites / (float) DysonTiers.SWARM_FULL, 0f, 1f);
    }

    /** The band's alpha: night, swarm and air (the sky's {@code spaceAlpha}) together. */
    public static float bandAlpha(float timeOfDay, long liveSatellites, float air) {
        return BAND_ALPHA * night(timeOfDay) * swarmShare(liveSatellites) * Mth.clamp(air, 0f, 1f);
    }

    /**
     * How bright the band is along its circle, 0 to 1: {@code fromSun} is the angle from the sun round the sun's own path, so the
     * band is brightest opposite the sun (overhead at midnight), where the mirrors face the planet, and faint beside the sun.
     */
    public static float bandAlong(float fromSun) {
        float opposite = (1f - Mth.cos(fromSun)) / 2f;
        return 0.3f + 0.7f * opposite * opposite;
    }

    /**
     * How restored the ground round (x, z) is, 0 to 1: the share of 25 points within 16 blocks that stand in a restored sector, so
     * the light eases in over a sector line.
     */
    public static float restoredNear(SectorMap map, double x, double z) {
        int restored = 0;
        int half = SAMPLES / 2;
        for (int i = -half; i <= half; i++) {
            for (int j = -half; j <= half; j++) {
                if (map.isRestored(Sectors.at(Mth.floor(x) + i * SPACING, Mth.floor(z) + j * SPACING))) {
                    restored++;
                }
            }
        }
        return restored / (float) (SAMPLES * SAMPLES);
    }

    /** How lit the place is at night, 0 to 1: restored ground under the light satellites' mirrors, a full swarm of them lighting it fully. */
    public static float lit(float restoredNear, long lightSatellites) {
        return Mth.clamp(restoredNear, 0f, 1f) * swarmShare(lightSatellites);
    }

    /** The sky darkness the lightmap is drawn with: vanilla's, raised toward {@link #LIT_SKY_DARKEN} by {@code lit}, never lowered. */
    public static float litSkyDarken(float skyDarken, float lit) {
        return Math.max(skyDarken, Mth.lerp(Mth.clamp(lit, 0f, 1f), skyDarken, LIT_SKY_DARKEN));
    }

    /**
     * Adds to a lightmap pixel the sky light the darker sky took away, as vanilla's {@code LightTexture} would have drawn it with
     * {@code toDarken} in place of {@code skyDarken}: its sky colour {@code (d, d, 1)} lerped 35% to white, times the sky light
     * {@code skyLight} (vanilla's brightness for the pixel's sky level times {@code d * 0.95 + 0.05}), then 96% of it (vanilla
     * lerps the sum 4% toward grey). Clamped to 1 a channel.
     */
    public static void lift(Vector3f colors, float skyDarken, float toDarken, float skyLight) {
        if (toDarken <= skyDarken) {
            return;
        }
        float base = skyLight / (skyDarken * 0.95f + 0.05f);
        float litLight = base * (toDarken * 0.95f + 0.05f);
        float addRG = 0.96f * (skyTint(toDarken) * litLight - skyTint(skyDarken) * skyLight);
        float addB = 0.96f * (litLight - skyLight);
        colors.set(Math.min(1f, colors.x + addRG), Math.min(1f, colors.y + addRG), Math.min(1f, colors.z + addB));
    }

    private static float skyTint(float darken) {
        return Mth.lerp(0.35f, darken, 1f);
    }

    /** How far the dome goes toward its night colours: night, less what the mirrors keep lit. */
    public static float domeNight(float timeOfDay, float lit) {
        return night(timeOfDay) * (1f - LIT_DOME_SHARE * Mth.clamp(lit, 0f, 1f));
    }
}
