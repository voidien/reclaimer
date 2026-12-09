package com.voidreclaimer.client.hud;

import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.relic.RelicSignal;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;

/**
 * A Relic Scanner's mark as a bearing on the Signal Mapper (the ambience plan's relic-signal-arc): an arc on the map's rim toward the
 * wreck, in its signal kind's colour, wide when the wreck is far and narrowing as the body closes in: the map's view of the kinds of
 * signal round the body (the scanner's own marks on the screen stay as they were). The arc's width and its pixels are pure, so they are
 * unit-tested.
 */
public final class SignalArc {
    /** Half the arc's width, in degrees, for a wreck at the scanner's whole range. */
    static final double WIDEST = 40.0;
    /** Half the arc's width, in degrees, for a wreck close by: never a pin. */
    static final double NARROWEST = 3.0;

    private SignalArc() {}

    /**
     * Half the arc's width in degrees for a wreck {@code distance} blocks off, the scanner reaching {@code range}: from {@link #WIDEST} at
     * the range (or past it) straight down to {@link #NARROWEST} at the wreck itself.
     */
    public static double halfWidth(double distance, double range) {
        double share = range <= 0.0 ? 1.0 : Math.clamp(distance / range, 0.0, 1.0);
        return NARROWEST + (WIDEST - NARROWEST) * share;
    }

    /** A pixel of the arc, from the map's top left. */
    public record Pixel(int x, int y) {}

    /**
     * The arc's pixels on a map {@code size} pixels across, toward something {@code east} and {@code south} blocks off, {@code halfWidth}
     * degrees each side of its bearing, on a circle {@code rim} pixels from the map's middle: one pixel for each pixel of the circle's
     * length, none twice.
     */
    public static List<Pixel> pixels(double east, double south, double halfWidth, int size, double rim) {
        List<Pixel> out = new ArrayList<>();
        if (east == 0.0 && south == 0.0) {
            return out;
        }
        double bearing = Math.atan2(south, east);
        double half = Math.toRadians(halfWidth);
        double middle = size / 2.0;
        int steps = Math.max(1, (int) Math.ceil(2 * half * rim));
        for (int i = 0; i <= steps; i++) {
            double angle = bearing - half + 2 * half * i / steps;
            Pixel pixel = new Pixel((int) Math.floor(middle + Math.cos(angle) * rim), (int) Math.floor(middle + Math.sin(angle) * rim));
            if (out.isEmpty() || !out.get(out.size() - 1).equals(pixel) && !out.contains(pixel)) {
                out.add(pixel);
            }
        }
        return out;
    }

    /** The colour of the signal kind {@code id}, opaque: the pack's own, else a built-in one's, else the scanner's own amber. */
    public static int colour(@Nullable RegistryAccess access, ResourceLocation id) {
        if (access != null) {
            RelicSignal signal = access.registry(VoidReclaimerRegistries.RELIC_SIGNAL).map(registry -> registry.get(id)).orElse(null);
            if (signal != null) {
                return 0xFF000000 | signal.color();
            }
        }
        RelicSignal builtin = RelicSignal.BUILTIN.get(id);
        return builtin != null ? 0xFF000000 | builtin.color() : RelicScannerLayer.COLOUR;
    }
}
