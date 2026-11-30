package com.voidreclaimer.blockwear;

import com.voidreclaimer.Config;
import com.voidreclaimer.api.blockwear.BlockWearStage;
import com.voidreclaimer.earth.EarthAtmosphere;
import com.voidreclaimer.earth.RuinedEarth;
import com.voidreclaimer.earth.SectorMap;
import com.voidreclaimer.ship.Ships;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/**
 * Earth's weather on blocks that wear (block wear, cause (c), {@code docs/design/plans.md}, "Block wear and repair"): a block under the
 * open sky on Ruined Earth wears a stage now and then on a random tick, as often as Acid Drizzle falls there, so never over restored
 * ground. Random ticks run only near a player, so a base left alone stays as it was.
 */
public final class BlockWeather {
    /** How far over a block's centre the look for a hull over it starts, in blocks: past its corners at any turn (0.87). */
    static final double CLEAR = 0.9;

    private BlockWeather() {}

    /** Whether a random tick wears the block: a roll under the chance, times the drizzle there (0 to 1). Pure. */
    public static boolean wears(double roll, double chance, float drizzle) {
        return drizzle > 0f && roll < chance * drizzle;
    }

    /**
     * Nothing over the block: the heightmap, as {@code AcidDrizzle.underOpenSky} reads it, so a roof counts the moment it is placed (sky
     * light catches up later). Read twice for a block aboard a vessel, whose blocks stand in a column of its plot, far from the world:
     * at the block's own position, where only the vessel's own blocks over it count, and at {@code at}, where the block is in the world
     * ({@link Ships#worldCentre}), where only the world's roof counts. For a block in the world they are the one place.
     */
    private static boolean openAbove(ServerLevel level, BlockPos pos, Vec3 at) {
        var map = net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING;
        return level.getHeight(map, pos.getX(), pos.getZ()) <= pos.getY() + 1
                && level.getHeight(map, Mth.floor(at.x), Mth.floor(at.z)) <= Mth.floor(at.y) + 1;
    }

    /** A wearing block's random tick: anywhere but Ruined Earth it ends at the first check, so a hull in deep space costs next to nothing. */
    public static void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        weather(state, level, pos, random.nextDouble(), Config.BLOCK_WEAR_WEATHER_CHANCE.get());
    }

    /**
     * One random tick's weather at {@code pos}, with the roll and the chance given (a test gives its own): only on Ruined Earth, with
     * Acid Drizzle on in the config, for a block with nothing over it, aboard a vessel too: a vessel parked under a roof in the world is
     * sheltered by it, as one block of the vessel over another shelters it, and the drizzle is the one where the vessel is. A block
     * aboard a vessel that is not loaded is not weathered. Returns whether it wore.
     */
    public static boolean weather(BlockState state, ServerLevel level, BlockPos pos, double roll, double chance) {
        if (!RuinedEarth.is(level) || !BlockWear.wearsNow(state) || !Config.EARTH_ACID_DRIZZLE.get()) {
            return false;
        }
        Vec3 at = Ships.worldCentre(level, pos);
        if (at == null || !openAbove(level, pos, at)) {
            return false;
        }
        float drizzle = EarthAtmosphere.drizzle(SectorMap.of(level), Mth.floor(at.x), Mth.floor(at.z));
        // The look up only for a tick that would wear the block: most rolls miss, so a hull in the drizzle costs next to nothing.
        return wears(roll, chance, drizzle) && !underAHull(level, at) && BlockWear.wear(level, pos, 1, BlockWearStage.WEATHER) != BlockWearStage.NOT_WORN;
    }

    /**
     * Whether a vessel's blocks stand over {@code at}, a block's place in the world: a look straight up, in the world, from past the
     * block's own corners however its vessel is turned (half a cube's diagonal is under {@link #CLEAR}). Another vessel's blocks stand in
     * its own plot, where neither heightmap {@link #openAbove} reads sees them, and a hull is a roof, as it is for a body
     * ({@code AcidDrizzle.underOpenSky}; L169, 2026-11-30: a bridge of hulls did not shelter the vessel under it).
     */
    private static boolean underAHull(ServerLevel level, Vec3 at) {
        Vec3 from = at.add(0, CLEAR, 0);
        Vec3 top = new Vec3(at.x, level.getMaxBuildHeight(), at.z);
        return from.y < top.y && level.clip(new ClipContext(from, top, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()))
                .getType() != HitResult.Type.MISS;
    }
}
