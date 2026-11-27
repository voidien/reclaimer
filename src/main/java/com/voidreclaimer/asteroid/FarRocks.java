package com.voidreclaimer.asteroid;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.event.FarRockRemoveEvent;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.station.StationAssembly;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * Bare rock that has drifted far out of the world is removed (the owner's answer of 2026-11-26, row n1126i-far-rocks-pile-up). A piece
 * that breaks off ({@link Fracture}) is pushed along its way out for good, and one sent straight up never leaves the chunk columns a base
 * keeps loaded: a replay save held nine such vessels 20,000 to 59,000 blocks above its rig, each still counted against
 * {@code asteroids.mostPieces}. A vessel of nothing but {@code #void_reclaimer:asteroid_blocks}, of any size, goes once its middle is
 * {@code asteroids.farRockGone} blocks past the level's top or bottom, where nothing is built or generated and no body stays.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class FarRocks {
    /** The look is this many ticks apart: a piece at 3 blocks a second goes 15 blocks between two. */
    private static final int EVERY = 100;

    private FarRocks() {}

    @SubscribeEvent
    static void onLevelTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level && level.getGameTime() % EVERY == 0) {
            sweep(level);
        }
    }

    /** Whether height {@code y} is more than {@code margin} blocks past a level from {@code floor} to {@code top}; never with a margin of 0. */
    public static boolean past(double y, int floor, int top, int margin) {
        return margin > 0 && (y > top + margin || y < floor - margin);
    }

    /** Removes every loaded vessel of bare rock that far out of {@code level} which no listener keeps, and says how many went. */
    public static int sweep(ServerLevel level) {
        int margin = Config.ASTEROID_FAR_ROCK_GONE.get();
        SubLevelContainer container = SubLevelContainer.getContainer(level);
        if (margin <= 0 || container == null) {
            return 0;
        }
        List<ServerSubLevel> gone = new ArrayList<>();
        for (var sub : container.getAllSubLevels()) {
            if (sub instanceof ServerSubLevel ship && !ship.isRemoved()) {
                var middle = ship.logicalPose().position();
                if (past(middle.y(), level.getMinBuildHeight(), level.getMaxBuildHeight(), margin)) {
                    int blocks = bareRock(level, ship);
                    if (blocks > 0 && !NeoForge.EVENT_BUS.post(new FarRockRemoveEvent(level, ship.getUniqueId(),
                            new Vec3(middle.x(), middle.y(), middle.z()), blocks)).isCanceled()) {
                        gone.add(ship);
                    }
                }
            }
        }
        for (ServerSubLevel ship : gone) {
            container.removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
        }
        return gone.size();
    }

    /** How many blocks {@code ship} has if every one is asteroid rock or ore; 0 for an empty vessel or one with anything else aboard. */
    static int bareRock(ServerLevel level, ServerSubLevel ship) {
        List<BlockPos> blocks = StationAssembly.blocksOf(level, ship);
        for (BlockPos pos : blocks) {
            if (!level.getBlockState(pos).is(ModBlocks.ASTEROID_BLOCKS)) {
                return 0;
            }
        }
        return blocks.size();
    }
}
