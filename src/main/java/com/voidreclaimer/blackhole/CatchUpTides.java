package com.voidreclaimer.blackhole;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.space.OrbitPath;
import com.voidreclaimer.station.StationAssembly;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.DoubleFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * The orbit catch-up's tides (black holes Phase 5): what a black hole's inner band would have torn off a vessel on its passes while it was
 * away, torn off once the catch-up has moved it (the owner's n1129j-catchup-unsafe: losses and all). Its blocks are lined up as they lie
 * now, turned as it was while away (only its place moves, n1129j-catchup-spin), and its passes replayed as the live looks tear
 * ({@link TideReplay}), at most {@link BlackHoleTides#MOST} blocks a tick (n1129k-wake-tide-rate: one look that breaks anything a tick,
 * and up to {@link #LOOKS} that break nothing). Each torn block leaves its ghost and drops nothing, and what it held or what stood on it is
 * lost to the black hole with it (n1129k-wake-tide-loot): the items and experience a tear would let loose are kept out of the level. An addon
 * may keep a block ({@code ShipTornByBlackHoleEvent}), as from a live look. Not saved: a vessel unloaded, or a server stopped, before its
 * replay ends is let off the rest. Server thread.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class CatchUpTides {
    /** The most looks a tick that break nothing: 20 seconds of a path's time in the band, so a long one is replayed in seconds. */
    static final int LOOKS = 80;

    /** A replay in progress: the vessel's level, the black hole, its blocks' places in its plot by index, and how many it has torn. */
    private static final class Replay {
        final ServerLevel level;
        final BlackHoles.Hole hole;
        final TideReplay.Cursor cursor;
        final List<BlockPos> blocks;
        int torn;

        Replay(ServerLevel level, BlackHoles.Hole hole, TideReplay.Cursor cursor, List<BlockPos> blocks) {
            this.level = level;
            this.hole = hole;
            this.cursor = cursor;
            this.blocks = blocks;
        }
    }

    private static final Map<UUID, Replay> REPLAYS = new HashMap<>();
    /** How many blocks each vessel's last replay tore off, by its Sable id, for the GameTests. */
    private static final Map<UUID, Integer> TORN = new HashMap<>();
    /** The level whose loose items and experience are kept out while a replay tears, or null. */
    private static ServerLevel swallowing;

    private CatchUpTides() {}

    /**
     * {@code ship} in {@code level} has been caught up along a path round {@code hole} whose middle was at {@code middleAt.apply(seconds)}
     * and which spent {@code windows} in its inner band: its tears are owed, to be torn from the next tick on.
     */
    public static void start(ServerLevel level, ServerSubLevel ship, BlackHoles.Hole hole, DoubleFunction<Vec3> middleAt, List<OrbitPath.Window> windows) {
        double perSecond = Config.BLACK_HOLE_TEARS.get();
        if (windows.isEmpty() || perSecond <= 0.0) {
            return;
        }
        double hardness = Config.BLACK_HOLE_TEAR_HARDNESS.get();
        Pose3dc pose = ship.logicalPose();
        Vec3 middle = new Vec3(pose.position().x(), pose.position().y(), pose.position().z());
        List<BlockPos> places = new ArrayList<>();
        List<TideReplay.Block> blocks = new ArrayList<>();
        for (BlockPos pos : StationAssembly.blocksOf(level, ship)) {
            if (BlackHoleTides.breakable(level, pos)) {
                places.add(pos.immutable());
                blocks.add(new TideReplay.Block(pose.transformPosition(Vec3.atCenterOf(pos)).subtract(middle),
                        TideMath.cost(level.getBlockState(pos).getDestroySpeed(level, pos), hardness)));
            }
        }
        if (blocks.isEmpty()) {
            return;
        }
        OrbitPath.Hole view = new OrbitPath.Hole(hole.centre(), hole.strength(), hole.edge(), hole.innerBand(), hole.reach());
        REPLAYS.put(ship.getUniqueId(), new Replay(level, hole, new TideReplay.Cursor(view, middleAt, windows, blocks, perSecond), places));
        TORN.put(ship.getUniqueId(), 0);
    }

    /** Whether {@code ship}'s catch-up still owes it tears. */
    public static boolean replaying(UUID ship) {
        return REPLAYS.containsKey(ship);
    }

    /** How many blocks {@code ship}'s last catch-up has torn off so far, or 0. */
    public static int torn(UUID ship) {
        return TORN.getOrDefault(ship, 0);
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        long started = com.voidreclaimer.debug.TickCost.start();
        serverTick(event);
        com.voidreclaimer.debug.TickCost.end(com.voidreclaimer.debug.TickCost.CATCH_UP_TIDES, started);
    }

    private static void serverTick(ServerTickEvent.Post event) {
        if (REPLAYS.isEmpty()) {
            return;
        }
        for (Iterator<Map.Entry<UUID, Replay>> it = REPLAYS.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Replay> entry = it.next();
            Replay replay = entry.getValue();
            SubLevelContainer container = SubLevelContainer.getContainer(replay.level);
            SubLevel found = container == null ? null : container.getSubLevel(entry.getKey());
            if (!(found instanceof ServerSubLevel ship) || ship.isRemoved()) {
                it.remove();
                continue;
            }
            swallowing = replay.level;
            try {
                replay.torn += replay.cursor.tick(LOOKS, (index, distance) -> !ship.isRemoved()
                        && BlackHoleTides.tearOne(replay.level, ship, replay.hole, new BlackHoleTides.InBand(replay.blocks.get(index), distance), false));
            } catch (RuntimeException e) {
                VoidReclaimer.LOGGER.error("The catch-up's tides of vessel {} failed; it is let off the rest", entry.getKey(), e);
                it.remove();
                continue;
            } finally {
                swallowing = null;
            }
            TORN.put(entry.getKey(), replay.torn);
            if (replay.cursor.done() || ship.isRemoved()) {
                VoidReclaimer.LOGGER.info("The vessel {} ({}) caught up through a black hole's inner band: {} of its blocks torn off", ship.getName(),
                        entry.getKey(), replay.torn);
                it.remove();
            }
        }
    }

    /** What a replay's tear lets loose (a chest's contents, what stood on the block, experience) goes into the black hole, not the level. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onJoin(EntityJoinLevelEvent event) {
        if (swallowing != null && event.getLevel() == swallowing && !event.loadedFromDisk()
                && (event.getEntity() instanceof ItemEntity || event.getEntity() instanceof ExperienceOrb)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        REPLAYS.clear();
        TORN.clear();
        swallowing = null;
    }
}
