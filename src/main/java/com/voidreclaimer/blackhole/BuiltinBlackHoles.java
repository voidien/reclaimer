package com.voidreclaimer.blackhole;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.blackhole.BlackHoleKind;
import com.voidreclaimer.api.blackhole.ExtractorYield;
import com.voidreclaimer.dust.DustKinds;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.resources.ResourceKey;

/**
 * The black hole kinds the mod ships, from the owner's starting numbers of 2026-11-08 (`docs/design/plans.md`): most are small, some
 * medium, a few large. Their bands and pull are the usual ones; a datapack file of the same name changes them.
 */
public final class BuiltinBlackHoles {
    public static final ResourceKey<BlackHoleKind> SMALL = key("small");
    public static final ResourceKey<BlackHoleKind> MEDIUM = key("medium");
    public static final ResourceKey<BlackHoleKind> LARGE = key("large");

    public static final Map<ResourceKey<BlackHoleKind>, BlackHoleKind> ALL = build();

    private BuiltinBlackHoles() {}

    private static Map<ResourceKey<BlackHoleKind>, BlackHoleKind> build() {
        Map<ResourceKey<BlackHoleKind>, BlackHoleKind> kinds = new LinkedHashMap<>();
        // Disk to about 50 blocks, pull felt to about 160.
        // Weights 55 / 35 / 10: the owner's answer of 2026-11-13, more medium ones (was 70 / 25 / 5).
        // Seen from 4,000 / 8,000 / 16,000 blocks: the owner's answer of 2026-11-14.
        // A Matter Extractor's yield at full output, bigger kinds more (black holes Phase 6, the recommended numbers of row
        // n1130a-bh6-rates): its table rolled 4 / 8 / 16 times a minute, and 60 / 120 / 240 of each of the four dusts a minute.
        kinds.put(SMALL, BlackHoleKind.of(8.0, 55, 4_000.0).withExtractor(extractorYield(4.0, 60f)));
        // Disk to about 155, pull to about 480: safe orbits 72 to 240 blocks out.
        kinds.put(MEDIUM, BlackHoleKind.of(24.0, 35, 8_000.0).withExtractor(extractorYield(8.0, 120f)));
        // Disk to about 415, pull to about 1,300: very rare.
        kinds.put(LARGE, BlackHoleKind.of(64.0, 10, 16_000.0).withExtractor(extractorYield(16.0, 240f)));
        return java.util.Collections.unmodifiableMap(kinds);
    }

    /**
     * The kind's own table rolled {@code rolls} times a minute, and {@code dust} of each built-in dust kind found in clouds a minute (not
     * Comet Dust, which only a comet's tail carries).
     */
    private static ExtractorYield extractorYield(double rolls, float dust) {
        Map<net.minecraft.resources.ResourceLocation, Float> each = new LinkedHashMap<>();
        DustKinds.BUILTIN.forEach((kind, value) -> {
            if (value.cloudWeight() > 0) {
                each.put(kind, dust);
            }
        });
        return ExtractorYield.of(rolls, each);
    }

    private static ResourceKey<BlackHoleKind> key(String name) {
        return ResourceKey.create(VoidReclaimerRegistries.BLACK_HOLE_KIND, VoidReclaimer.id(name));
    }
}
