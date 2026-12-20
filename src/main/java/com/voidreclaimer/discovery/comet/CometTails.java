package com.voidreclaimer.discovery.comet;

import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.discovery.Discovery;
import com.voidreclaimer.discovery.DiscoverySky;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.space.DeepSpaceSun;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * The tails of the comets passing in a level, read from what the level's clients are told ({@link DiscoverySky}): each comet run under way
 * has its tail behind where its head is now. Both sides read the same synced data, so the client's drag and the server's gathering agree
 * (the head's place is sent once a second; the tail keeps to it between).
 */
public final class CometTails {
    private static final Vec3 TO_SUN = DeepSpaceSun.direction();

    private CometTails() {}

    /** The densest comet tail at {@code point} in {@code level}, 0 to 1; 0 with no comet passing. */
    public static double density(Level level, Vec3 point) {
        DiscoverySky sky = level.getData(ModAttachments.DISCOVERY_SKY);
        if (sky.under().isEmpty()) {
            return 0.0;
        }
        var registry = level.registryAccess().registryOrThrow(VoidReclaimerRegistries.DISCOVERY);
        return density(sky.under(), registry::getOptional, TO_SUN, point);
    }

    /** The densest tail at {@code point} among the comet runs of {@code under}, for the sun the way {@code toSun}. Pure, for the test. */
    static double density(List<DiscoverySky.Under> under, Function<ResourceLocation, Optional<Discovery>> entries, Vec3 toSun, Vec3 point) {
        double densest = 0.0;
        for (DiscoverySky.Under run : under) {
            Optional<CometTail> tail = entries.apply(run.entry()).flatMap(CometTails::tailOf);
            if (tail.isPresent() && run.where().distanceToSqr(point) <= tail.get().reach() * tail.get().reach()) {
                densest = Math.max(densest, tail.get().density(run.where(), toSun, point));
            }
        }
        return densest;
    }

    /** The tail of {@code entry}, if it is a comet's. */
    static Optional<CometTail> tailOf(Discovery entry) {
        return entry.settings() instanceof CometDiscovery comet ? Optional.of(comet.tail()) : Optional.empty();
    }
}
