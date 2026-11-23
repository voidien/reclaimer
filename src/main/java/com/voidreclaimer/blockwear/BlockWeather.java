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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Earth's weather on blocks that wear (block wear, cause (c), {@code docs/design/plans.md}, "Block wear and repair"): a block under the
 * open sky on Ruined Earth wears a stage now and then on a random tick, as often as Acid Drizzle falls there, so never over restored
 * ground. Random ticks run only near a player, so a base left alone stays as it was.
 */
public final class BlockWeather {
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
        return wears(roll, chance, drizzle) && BlockWear.wear(level, pos, 1, BlockWearStage.WEATHER) != BlockWearStage.NOT_WORN;
    }
}
