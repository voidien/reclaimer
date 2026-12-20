package com.voidreclaimer.discovery.bloom;

import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.discovery.Discovery;
import com.voidreclaimer.discovery.DiscoverySchedule;
import com.voidreclaimer.discovery.DiscoverySky;
import com.voidreclaimer.registry.ModAttachments;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * The cloud blooms under way in a level, read from what its clients are told ({@link DiscoverySky}), so the client's drag and the server's
 * gathering agree. A bloom thickens a cloud only where there is one: a point outside every cloud stays at 0.
 */
public final class CloudBlooms {
    private CloudBlooms() {}

    /** {@code density}, a cloud's at {@code point} in {@code level} (0 to 1), as the blooms under way there make it. */
    public static double boost(Level level, Vec3 point, double density) {
        if (density <= 0.0) {
            return density;
        }
        DiscoverySky sky = level.getData(ModAttachments.DISCOVERY_SKY);
        if (sky.under().isEmpty()) {
            return density;
        }
        var registry = level.registryAccess().registryOrThrow(VoidReclaimerRegistries.DISCOVERY);
        return boost(sky.under(), registry::getOptional, level.getGameTime(), point, density);
    }

    /** {@code density} at {@code point}, at game time {@code now}, with the strongest of the blooms among {@code under}. Pure, for the test. */
    static double boost(List<DiscoverySky.Under> under, Function<ResourceLocation, Optional<Discovery>> entries, long now, Vec3 point, double density) {
        if (density <= 0.0) {
            return density;
        }
        double factor = 1.0;
        for (DiscoverySky.Under run : under) {
            Optional<CloudBloomDiscovery> bloom = entries.apply(run.entry()).flatMap(CloudBlooms::bloomOf);
            if (bloom.isPresent()) {
                factor = Math.max(factor, factor(bloom.get(), run, now, point));
            }
        }
        return Math.min(1.0, density * factor);
    }

    /** How many times denser {@code bloom}'s run makes a cloud at {@code point} at {@code now}: 1 outside its reach or its time. */
    static double factor(CloudBloomDiscovery bloom, DiscoverySky.Under run, long now, Vec3 point) {
        double reach = bloom.radius() * bloom.radius();
        double distance = run.where().distanceToSqr(point);
        if (distance >= reach) {
            return 1.0;
        }
        return 1.0 + bloom.strength() * height(bloom.rampSeconds(), run.startTick(), run.endTick(), now) * (1.0 - distance / reach);
    }

    /** How far the bloom has thickened at {@code now}, 0 to 1: up over its ramp from the start, down over its ramp to the end, 0 outside. */
    static double height(int rampSeconds, long startTick, long endTick, long now) {
        if (now < startTick || now >= endTick) {
            return 0.0;
        }
        long ramp = (long) rampSeconds * DiscoverySchedule.TICKS_A_SECOND;
        if (ramp <= 0) {
            return 1.0;
        }
        return Math.min(1.0, Math.min(now - startTick, endTick - now) / (double) ramp);
    }

    static Optional<CloudBloomDiscovery> bloomOf(Discovery entry) {
        return entry.settings() instanceof CloudBloomDiscovery bloom ? Optional.of(bloom) : Optional.empty();
    }
}
