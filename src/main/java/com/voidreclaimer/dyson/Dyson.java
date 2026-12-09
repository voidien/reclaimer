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
import com.voidreclaimer.api.event.SatellitesWornEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * Changes Dyson Sphere progress. Launchers (the Kinetic Mass Driver, later) call {@link #launchSatellites} and
 * {@link #launchTrusses}; a tier change re-checks milestones for everyone so the AI log entries appear. A launch keeps the tier reached
 * and raises it with the counts ({@link #set}), so the 51st satellite brings the trusses launched before it into count.
 *
 * <p>Satellites wear out (the owner, 2026-12-06): each launch is dated with the deep space level's game time, and once a minute the
 * launches older than {@code dyson.satelliteLifeTicks} are dropped ({@link #wearOut}), each told to addons by a
 * {@link SatellitesWornEvent}. The live count falls; the tier reached, and so the tier and every unlock it gave, stays.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class Dyson {
    private Dyson() {}

    /** Sets the swarm's mapping share, 0 to 1 (a Swarm Dish's computer, commands); returns the sphere as written. */
    public static DysonSphereData setMappingShare(MinecraftServer server, double share) {
        return set(server, DysonSphereData.of(server).withMappingShare(share));
    }

    /** Adds launched Dyson Swarm Satellite Payloads. Returns the new data, or the current data in a world without deep space. */
    public static DysonSphereData launchSatellites(MinecraftServer server, long count) {
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        DysonSphereData data = DysonSphereData.of(server);
        return set(server, space == null ? data.withSatellites(data.satellites() + count) : data.withLaunch(count, space.getGameTime()));
    }

    /** How often worn satellites are dropped: once a minute of the level's game time. */
    public static final long WEAR_CHECK_TICKS = 1_200;

    /**
     * Drops the satellites worn out at the game time {@code now} ({@code dyson.satelliteLifeTicks}; 0 wears none) and tells addons of each
     * launch that wore, oldest first, after the sphere has changed. Returns the sphere as it is after.
     */
    public static DysonSphereData wearOut(MinecraftServer server, long now) {
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        DysonSphereData data = DysonSphereData.of(server);
        long life = Config.DYSON_SATELLITE_LIFE_TICKS.get();
        java.util.List<DysonSphereData.Launch> worn = data.wornAt(now, life);
        if (space == null || worn.isEmpty()) {
            return data;
        }
        DysonSphereData after = set(server, data.withoutWorn(now, life));
        for (DysonSphereData.Launch launch : worn) {
            NeoForge.EVENT_BUS.post(new SatellitesWornEvent(space, launch.tick(), launch.count(), after.satellites()));
        }
        return after;
    }

    @SubscribeEvent
    static void onLevelTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level && ModDimensions.isDeepSpace(level) && level.getGameTime() % WEAR_CHECK_TICKS == 0) {
            wearOut(level.getServer(), level.getGameTime());
        }
    }

    /** Adds launched Dyson Shell Truss Modules. */
    public static DysonSphereData launchTrusses(MinecraftServer server, long count) {
        DysonSphereData data = DysonSphereData.of(server);
        return set(server, data.withTrusses(data.trusses() + count));
    }

    /**
     * Replaces the sphere's data as given (commands, tests): both counters and the tier reached, refreshes the thresholds from the config
     * and then raises the tier reached to what the counts give with them, so a lower tier reached is kept only with counts as low.
     * Satellites not yet dated are dated with the deep space level's game time ({@link DysonSphereData#dated}).
     */
    public static DysonSphereData set(MinecraftServer server, DysonSphereData data) {
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        DysonSphereData before = DysonSphereData.of(server);
        DysonSphereData updated = data.withThresholds(Config.DYSON_LATTICE_START.get(), Config.DYSON_SHELL_TOTAL.get()).withTierRaised();
        if (space == null) {
            return updated;
        }
        updated = updated.dated(space.getGameTime());
        space.setData(ModAttachments.DYSON_SPHERE, updated);
        if (updated.tier() != before.tier() || crossesTrussCount(server, before.trusses(), updated.trusses())
                || crossesLaunchedCount(server, before.launched(), updated.launched())) {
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

    /**
     * Whether going from {@code before} to {@code after} satellites launched ever passes a count some milestone asks for
     * ({@link com.voidreclaimer.replicator.MilestoneCriteria.DysonLaunched}: the swarm's logs), either way.
     */
    static boolean crossesLaunchedCount(MinecraftServer server, long before, long after) {
        if (before == after) {
            return false;
        }
        return server.registryAccess().registryOrThrow(com.voidreclaimer.api.VoidReclaimerRegistries.MILESTONE).stream()
                .flatMap(milestone -> com.voidreclaimer.replicator.MilestoneCriteria.parts(milestone.criterion()).stream())
                .anyMatch(part -> part instanceof com.voidreclaimer.replicator.MilestoneCriteria.DysonLaunched launched
                        && (before >= launched.count()) != (after >= launched.count()));
    }

    /**
     * The saved thresholds can be stale after a config edit; bring them up to date whenever the level loads. Satellites with no date (a
     * save written before wear) are dated now, so they live as if launched as the world loaded and none wears at once.
     */
    @SubscribeEvent
    static void onLevelLoad(LevelEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level && ModDimensions.isDeepSpace(level)) {
            DysonSphereData data = level.getData(ModAttachments.DYSON_SPHERE);
            level.setData(ModAttachments.DYSON_SPHERE,
                    data.withThresholds(Config.DYSON_LATTICE_START.get(), Config.DYSON_SHELL_TOTAL.get()).withTierRaised().dated(level.getGameTime()));
        }
    }
}
