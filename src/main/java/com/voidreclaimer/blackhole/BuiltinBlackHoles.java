package com.voidreclaimer.blackhole;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.blackhole.BlackHoleKind;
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
        kinds.put(SMALL, BlackHoleKind.of(8.0, 55, 4_000.0));
        // Disk to about 155, pull to about 480: safe orbits 72 to 240 blocks out.
        kinds.put(MEDIUM, BlackHoleKind.of(24.0, 35, 8_000.0));
        // Disk to about 415, pull to about 1,300: very rare.
        kinds.put(LARGE, BlackHoleKind.of(64.0, 10, 16_000.0));
        return java.util.Collections.unmodifiableMap(kinds);
    }

    private static ResourceKey<BlackHoleKind> key(String name) {
        return ResourceKey.create(VoidReclaimerRegistries.BLACK_HOLE_KIND, VoidReclaimer.id(name));
    }
}
