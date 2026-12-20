package com.voidreclaimer.discovery;

import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.discovery.Discovery;
import com.voidreclaimer.registry.ModAttachments;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * The wreck surfacings under way in a level, read from what its clients are told ({@link DiscoverySky}), so the client's drag and the
 * server's gathering agree: round each one's spot the cloud thins, deepest at the spot, as the wreck in it comes to light.
 */
public final class WreckSurfacings {
    private WreckSurfacings() {}

    /** {@code density}, a cloud's at {@code point} in {@code level} (0 to 1), as the surfacings under way there make it. */
    public static double thin(Level level, Vec3 point, double density) {
        if (density <= 0.0) {
            return density;
        }
        DiscoverySky sky = level.getData(ModAttachments.DISCOVERY_SKY);
        if (sky.under().isEmpty()) {
            return density;
        }
        var registry = level.registryAccess().registryOrThrow(VoidReclaimerRegistries.DISCOVERY);
        return thin(sky.under(), registry::getOptional, level.getGameTime(), point, density);
    }

    /** {@code density} at {@code point}, at game time {@code now}, with the deepest of the surfacings among {@code under}. Pure, for the test. */
    static double thin(List<DiscoverySky.Under> under, Function<ResourceLocation, Optional<Discovery>> entries, long now, Vec3 point, double density) {
        if (density <= 0.0) {
            return density;
        }
        double factor = 1.0;
        for (DiscoverySky.Under run : under) {
            Optional<WreckSurfacingDiscovery> surfacing = entries.apply(run.entry())
                    .flatMap(entry -> entry.settings() instanceof WreckSurfacingDiscovery s ? Optional.of(s) : Optional.empty());
            if (surfacing.isPresent()) {
                factor = Math.min(factor, factor(surfacing.get(), run, now, point));
            }
        }
        return density * factor;
    }

    /** What {@code surfacing}'s run multiplies a cloud's density by at {@code point} at {@code now}: 1 outside its reach or its time. */
    static double factor(WreckSurfacingDiscovery surfacing, DiscoverySky.Under run, long now, Vec3 point) {
        double reach = surfacing.radius() * surfacing.radius();
        double distance = run.where().distanceToSqr(point);
        if (distance >= reach) {
            return 1.0;
        }
        return 1.0 - (1.0 - surfacing.thinTo()) * depth(surfacing.rampSeconds(), run.startTick(), run.endTick(), now) * (1.0 - distance / reach);
    }

    /** How far the thinning has gone at {@code now}, 0 to 1: up over its ramp from the start, down over its ramp to the end, 0 outside. */
    static double depth(int rampSeconds, long startTick, long endTick, long now) {
        if (now < startTick || now >= endTick) {
            return 0.0;
        }
        long ramp = (long) rampSeconds * DiscoverySchedule.TICKS_A_SECOND;
        if (ramp <= 0) {
            return 1.0;
        }
        return Math.min(1.0, Math.min(now - startTick, endTick - now) / (double) ramp);
    }
}
