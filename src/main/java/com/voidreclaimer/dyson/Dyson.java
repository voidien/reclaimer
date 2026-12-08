package com.voidreclaimer.dyson;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.replicator.Replicator;
import com.voidreclaimer.space.ModDimensions;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;

/**
 * Changes Dyson Sphere progress. Launchers (the Kinetic Mass Driver, later) call {@link #launchSatellites} and
 * {@link #launchTrusses}; a tier change re-checks milestones for everyone so the AI log entries appear. A launch keeps the tier reached
 * and raises it with the counts ({@link #set}), so the 51st satellite brings the trusses launched before it into count.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class Dyson {
    private Dyson() {}

    /** Adds launched Dyson Swarm Satellite Payloads. Returns the new data, or the current data in a world without deep space. */
    public static DysonSphereData launchSatellites(MinecraftServer server, long count) {
        DysonSphereData data = DysonSphereData.of(server);
        return set(server, data.withSatellites(data.satellites() + count));
    }

    /** Adds launched Dyson Shell Truss Modules. */
    public static DysonSphereData launchTrusses(MinecraftServer server, long count) {
        DysonSphereData data = DysonSphereData.of(server);
        return set(server, data.withTrusses(data.trusses() + count));
    }

    /**
     * Replaces the sphere's data as given (commands, tests): both counters and the tier reached, refreshes the thresholds from the config
     * and then raises the tier reached to what the counts give with them, so a lower tier reached is kept only with counts as low.
     */
    public static DysonSphereData set(MinecraftServer server, DysonSphereData data) {
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        DysonSphereData before = DysonSphereData.of(server);
        DysonSphereData updated = data.withThresholds(Config.DYSON_LATTICE_START.get(), Config.DYSON_SHELL_TOTAL.get()).withTierRaised();
        if (space == null) {
            return updated;
        }
        space.setData(ModAttachments.DYSON_SPHERE, updated);
        if (updated.tier() != before.tier() || crossesTrussCount(server, before.trusses(), updated.trusses())) {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                Replicator.checkMilestones(player);
            }
        }
        return updated;
    }

    /**
     * Whether going from {@code before} to {@code after} trusses launched passes a count some milestone asks for
     * ({@link com.voidreclaimer.replicator.MilestoneCriteria.DysonTrusses}), either way: only then are milestones checked again, not on
     * every launch.
     */
    static boolean crossesTrussCount(MinecraftServer server, long before, long after) {
        if (before == after) {
            return false;
        }
        return server.registryAccess().registryOrThrow(com.voidreclaimer.api.VoidReclaimerRegistries.MILESTONE).stream()
                .flatMap(milestone -> com.voidreclaimer.replicator.MilestoneCriteria.parts(milestone.criterion()).stream())
                .anyMatch(part -> part instanceof com.voidreclaimer.replicator.MilestoneCriteria.DysonTrusses trusses
                        && (before >= trusses.count()) != (after >= trusses.count()));
    }

    /** The saved thresholds can be stale after a config edit; bring them up to date whenever the level loads. */
    @SubscribeEvent
    static void onLevelLoad(LevelEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level && ModDimensions.isDeepSpace(level)) {
            DysonSphereData data = level.getData(ModAttachments.DYSON_SPHERE);
            level.setData(ModAttachments.DYSON_SPHERE,
                    data.withThresholds(Config.DYSON_LATTICE_START.get(), Config.DYSON_SHELL_TOTAL.get()).withTierRaised());
        }
    }
}
