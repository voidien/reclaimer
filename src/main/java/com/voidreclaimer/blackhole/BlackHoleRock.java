package com.voidreclaimer.blackhole;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.event.RockTornByBlackHoleEvent;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModTags;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.space.OrbitMath;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * A black hole's inner band breaks the world's own rock too (the owner's answer of 2026-11-14), as it tears a vessel's blocks
 * ({@link BlackHoleTides}): four times a second, for each black hole a body is within the reach of, the band tries places in the ball
 * inside its outer side at random, as many as {@code blackHoles.rockTearChance} a second of its volume would give and at most
 * {@link #MOST_TRIES}; rock found there ({@code #void_reclaimer:torn_by_black_holes}, asteroid rock by default) breaks with a chance of
 * its depth ({@link OrbitMath#depth}: 1 at the edge and inside it, none at the band's outer side) over its hardness's cost
 * ({@link TideMath#cost}), so the rock nearest the black hole goes the soonest and harder rock lasts longer. It breaks to nothing, with no
 * drops, since the tides grind it fine. Only loaded chunks are looked at, and none is loaded for it. What no crash breaks
 * ({@code #void_reclaimer:crash_proof}) or nothing can break stays, and an addon can keep any block ({@link RockTornByBlackHoleEvent}).
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class BlackHoleRock {
    /** How often the band is looked at, in server ticks: a quarter of a second. */
    static final int EVERY = 5;
    /** The most places one look tries in one black hole's band, so a large one costs no more than a medium one. */
    static final int MOST_TRIES = 4_096;

    private BlackHoleRock() {}

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        long started = com.voidreclaimer.debug.TickCost.start();
        serverTick(event);
        com.voidreclaimer.debug.TickCost.end(com.voidreclaimer.debug.TickCost.BLACK_HOLE_ROCK, started);
    }

    private static void serverTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % EVERY != 0) {
            return;
        }
        double chance = Config.BLACK_HOLE_ROCK_TEARS.get();
        if (!(chance > 0)) {
            return;
        }
        double hardness = Config.BLACK_HOLE_TEAR_HARDNESS.get();
        for (ServerLevel level : event.getServer().getAllLevels()) {
            if (!ModDimensions.isDeepSpace(level) || level.players().isEmpty()) {
                continue;
            }
            // Each black hole once, however many bodies are near it.
            Map<Vec3, BlackHoles.Hole> near = new LinkedHashMap<>();
            for (ServerPlayer player : level.players()) {
                BlackHoles.Hole hole = BlackHolePull.nearest(level, player.getX(), player.getZ());
                if (hole != null && player.position().distanceTo(hole.centre()) <= hole.reach()) {
                    near.putIfAbsent(hole.centre(), hole);
                }
            }
            for (BlackHoles.Hole hole : near.values()) {
                look(level, hole, chance, hardness, EVERY / 20.0, level.getRandom());
            }
        }
    }

    /** One look at {@code hole}'s band over {@code seconds}: returns how many blocks of rock broke. */
    public static int look(ServerLevel level, BlackHoles.Hole hole, double chance, double hardness, double seconds, RandomSource random) {
        double band = hole.innerBand();
        int tries = tries(band, chance, seconds, random.nextDouble());
        int broken = 0;
        for (int i = 0; i < tries; i++) {
            Vec3 at = pointInBall(hole.centre(), band, random.nextDouble(), random.nextDouble(), random.nextDouble());
            if (tear(level, hole, BlockPos.containing(at), hardness, random.nextDouble())) {
                broken++;
            }
        }
        if (broken > 0) {
            VoidReclaimer.LOGGER.debug("A black hole's inner band broke {} blocks of rock near {}", broken, BlockPos.containing(hole.centre()));
        }
        return broken;
    }

    /**
     * Breaks the rock at {@code pos} if it is loaded rock in {@code hole}'s band and {@code roll} (0 to 1) comes under its chance, unless an
     * addon keeps it. What one try of {@link #look} does; GameTests call it directly.
     */
    public static boolean tear(ServerLevel level, BlackHoles.Hole hole, BlockPos pos, double hardness, double roll) {
        // Never loads a chunk: getBlockState on one not loaded would.
        if (!level.isLoaded(pos)) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        if (!state.is(ModTags.TORN_BY_BLACK_HOLES) || state.is(ModBlocks.CRASH_PROOF)) {
            return false;
        }
        float destroy = state.getDestroySpeed(level, pos);
        double depth = OrbitMath.depth(Vec3.atCenterOf(pos).distanceTo(hole.centre()), hole.edge(), hole.innerBand());
        if (destroy < 0f || !breaks(depth, destroy, hardness, roll)) {
            return false;
        }
        if (NeoForge.EVENT_BUS.post(new RockTornByBlackHoleEvent(level, pos, state, hole.kindId(), hole.centre(), hole.edge(), depth)).isCanceled()) {
            return false;
        }
        level.destroyBlock(pos, false);
        return true;
    }

    /** How many places one look tries in a band {@code band} blocks out: {@code chance} a second of its ball's volume, rounded by {@code roll}. Pure. */
    static int tries(double band, double chance, double seconds, double roll) {
        if (!(band > 0) || !(chance > 0) || !(seconds > 0)) {
            return 0;
        }
        double wanted = 4.0 / 3.0 * Math.PI * band * band * band * chance * seconds;
        return (int) Math.min(MOST_TRIES, Math.floor(wanted + Math.max(0.0, Math.min(roll, 1.0))));
    }

    /** Whether a block {@code depth} deep in the band, as hard as {@code destroy}, breaks on {@code roll} (0 to 1). Pure. */
    static boolean breaks(double depth, double destroy, double hardness, double roll) {
        return depth > 0 && roll < Math.min(1.0, depth) / TideMath.cost(destroy, hardness);
    }

    /** A point in the ball of {@code radius} around {@code centre}, evenly spread for {@code u}, {@code v} and {@code w} evenly spread in 0 to 1. Pure. */
    static Vec3 pointInBall(Vec3 centre, double radius, double u, double v, double w) {
        double r = radius * Math.cbrt(u);
        double cos = 2.0 * v - 1.0;
        double sin = Math.sqrt(Math.max(0.0, 1.0 - cos * cos));
        double angle = 2.0 * Math.PI * w;
        return centre.add(r * sin * Math.cos(angle), r * cos, r * sin * Math.sin(angle));
    }
}
