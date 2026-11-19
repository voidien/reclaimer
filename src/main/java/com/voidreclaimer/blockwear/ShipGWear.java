package com.voidreclaimer.blockwear;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.blockwear.BlockWearStage;
import com.voidreclaimer.api.ship.ShipSample;
import com.voidreclaimer.ship.motion.ShipG;
import com.voidreclaimer.ship.motion.ShipHistory;
import com.voidreclaimer.station.StationAssembly;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * G-force wear (block wear PR 9b): a vessel whose load ({@link ShipG}, the most any of its blocks is pulled, built up as a body's load
 * is) is over {@code blockWear.gLimit} wears its blocks that wear, the furthest from its centre of mass first, as cause {@link
 * BlockWearStage#G_FORCE} (so an addon can stop it through {@code BlockWearEvent}). It wears {@code blockWear.gWearsPerSecond} blocks a
 * second at twice the limit, in step with how far over it is, at most 20; a block it wore waits a second before it wears again, so the
 * furthest few take a stage each before any of them breaks. Four times a second at the end of the server's tick, outside the physics
 * step, as the black hole's tides break blocks. The limit is set above what normal flight, docking and the autopilot pull (measured by
 * PR 9a's readings, {@code docs/progress/wear-g.md}), so only a violent move wears a vessel.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class ShipGWear {
    /** How often it looks, in ticks. */
    static final int EVERY = 5;
    /** How long a block worn by G-force waits before it wears again, in ticks. */
    static final int REST_TICKS = 20;
    /** The most blocks it wears a second, whatever the config says. */
    static final double MOST_PER_SECOND = 20.0;

    /** What each vessel over its limit still owes, under one wear, from the last look. */
    private static final Map<UUID, Double> OWED = new HashMap<>();
    /** The blocks each vessel's G-force wore lately, in its plot, and the game tick each may wear again. */
    private static final Map<UUID, Map<BlockPos, Long>> RESTING = new HashMap<>();

    private ShipGWear() {}

    /**
     * How many blocks a second a vessel at {@code load} wears, with the limit {@code limit} and {@code atTwice} a second at twice it: in
     * step with how far over the limit the load is, none at or under it, at most {@link #MOST_PER_SECOND}. Pure, for the unit test.
     */
    public static double wearsPerSecond(double load, double limit, double atTwice) {
        if (!(limit > 0.0) || !(atTwice > 0.0) || !(load > limit)) {
            return 0.0;
        }
        return Math.min(MOST_PER_SECOND, atTwice * (load / limit - 1.0));
    }

    /**
     * Of {@code blocks} (places in a vessel's plot), the {@code count} furthest from {@code centre} (in the same plot's coordinates) that
     * are not {@code resting}, furthest first. Pure, for the unit test.
     */
    public static List<BlockPos> furthest(Collection<BlockPos> blocks, Vec3 centre, java.util.Set<BlockPos> resting, int count) {
        if (count <= 0) {
            return List.of();
        }
        List<BlockPos> open = new ArrayList<>();
        for (BlockPos pos : blocks) {
            if (!resting.contains(pos)) {
                open.add(pos);
            }
        }
        open.sort(Comparator.comparingDouble((BlockPos pos) -> -Vec3.atCenterOf(pos).distanceToSqr(centre)));
        return open.size() <= count ? open : List.copyOf(open.subList(0, count));
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % EVERY != 0) {
            return;
        }
        double limit = Config.BLOCK_WEAR_G_LIMIT.get();
        double atTwice = Config.BLOCK_WEAR_G_WEARS.get();
        Map<UUID, Double> owed = new HashMap<>();
        if (Config.BLOCK_WEAR_ENABLED.get() && limit > 0.0 && atTwice > 0.0) {
            for (ServerLevel level : event.getServer().getAllLevels()) {
                Map<UUID, ShipG.Reading> read = ShipG.all(level);
                SubLevelContainer container = read.isEmpty() ? null : SubLevelContainer.getContainer(level);
                if (container == null) {
                    continue;
                }
                for (Map.Entry<UUID, ShipG.Reading> entry : read.entrySet()) {
                    double perSecond = wearsPerSecond(entry.getValue().load(), limit, atTwice);
                    if (perSecond <= 0.0 || !(container.getSubLevel(entry.getKey()) instanceof ServerSubLevel ship) || ship.isRemoved()) {
                        continue;
                    }
                    double due = OWED.getOrDefault(entry.getKey(), 0.0) + perSecond * EVERY / 20.0;
                    int wears = (int) Math.floor(due);
                    if (wears > 0) {
                        wear(level, ship, wears);
                    }
                    owed.put(entry.getKey(), due - wears);
                }
            }
        }
        OWED.clear();
        OWED.putAll(owed);
        // A vessel no longer over its limit keeps its resting blocks only until they would wear again.
        long now = event.getServer().overworld().getGameTime();
        RESTING.values().forEach(resting -> resting.values().removeIf(until -> until <= now));
        RESTING.values().removeIf(Map::isEmpty);
    }

    /**
     * Wears {@code count} of {@code ship}'s blocks that wear a stage each, the furthest from its centre of mass first, past those that
     * wore within the last second. Returns how many it wore (an addon's refusal counts: that block rests as well).
     */
    static int wear(ServerLevel level, ServerSubLevel ship, int count) {
        ShipSample last = ShipHistory.latest(ship);
        Vec3 centre = ship.logicalPose().transformPositionInverse(last != null ? last.centreOfMass() : ShipHistory.centreOfMass(ship));
        long now = level.getGameTime();
        Map<BlockPos, Long> resting = RESTING.computeIfAbsent(ship.getUniqueId(), key -> new HashMap<>());
        resting.values().removeIf(until -> until <= now);
        List<BlockPos> wearing = new ArrayList<>();
        // Every block, not only those with a block entity (Ships.blocksOf).
        for (BlockPos pos : StationAssembly.blocksOf(level, ship)) {
            if (BlockWearStage.wears(level.getBlockState(pos))) {
                wearing.add(pos);
            }
        }
        int done = 0;
        for (BlockPos pos : furthest(wearing, centre, resting.keySet(), count)) {
            if (ship.isRemoved()) {
                break;
            }
            // A break can split the vessel and take this block with the part cut off: then nothing wears here.
            BlockWearStage.wear(level, pos, 1, BlockWearStage.G_FORCE);
            resting.put(pos.immutable(), now + REST_TICKS);
            done++;
        }
        return done;
    }

    /** What {@code debug gforce ship} says of G-force wear on {@code ship}: the limit, and how fast its load wears it now. */
    public static String line(ServerLevel level, ServerSubLevel ship) {
        double limit = Config.BLOCK_WEAR_G_LIMIT.get();
        if (!Config.BLOCK_WEAR_ENABLED.get() || !(limit > 0.0)) {
            return "G-force wear is off (blockWear.enabled, gLimit)";
        }
        ShipG.Reading read = ShipG.of(level, ship.getUniqueId());
        double perSecond = read == null ? 0.0 : wearsPerSecond(read.load(), limit, Config.BLOCK_WEAR_G_WEARS.get());
        Map<BlockPos, Long> resting = RESTING.get(ship.getUniqueId());
        return String.format(java.util.Locale.ROOT, "Wears over blockWear.gLimit %.2f g: now %.1f blocks a second, %d resting", limit,
                perSecond, resting == null ? 0 : resting.size());
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        OWED.clear();
        RESTING.clear();
    }
}
