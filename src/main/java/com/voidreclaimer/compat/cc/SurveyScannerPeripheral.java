package com.voidreclaimer.compat.cc;

import com.voidreclaimer.Config;
import com.voidreclaimer.asteroid.OreProspector;
import com.voidreclaimer.ship.Ships;
import dan200.computercraft.api.lua.LuaFunction;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Survey Scanner (CC: Tweaked, track item 12): a plain block with no block entity and no power, attached through CC's block capability like the
 * Sky Sensor. It reads the ore in reach the way the Ore Prospector module does ({@link OreProspector}, through any rock, real blocks, loaded
 * chunks only), but lists every ore and rich rock block, nearest first and at most {@link Config#SURVEY_LIMIT}, where the module marks one a kind.
 */
public final class SurveyScannerPeripheral extends SpawnTravelPeripherals.AtBlock {
    public SurveyScannerPeripheral(Level level, BlockPos pos) {
        super(level, pos, "survey_scanner");
    }

    /**
     * The ore blocks within {@link #getRange()} of this block, nearest first, at most {@link #getLimit()}: {@code x}, {@code y}, {@code z}
     * (blocks from the scanner, x east, y up, z south), {@code block} (the ore's id) and {@code distance}. On a vessel it is from the vessel's
     * place in the world; a scanner in a vessel's plot with no vessel reads nothing.
     */
    @LuaFunction(mainThread = true)
    public final List<Map<String, Object>> scan() {
        if (!(level instanceof ServerLevel server)) {
            return List.of();
        }
        Vec3 from = Ships.worldCentre(level, pos);
        if (from == null) {
            return List.of();
        }
        List<ProspectorReadings.Seen> seen = OreProspector.survey(server, from, getRange(), getLimit()).stream()
                .map(mark -> new ProspectorReadings.Seen(mark.at(), BuiltInRegistries.BLOCK.getKey(mark.block()))).toList();
        return ProspectorReadings.marks(seen, BlockPos.containing(from), from);
    }

    /** How far {@link #scan()} reaches, in blocks: the Ore Prospector's range. */
    @LuaFunction
    public final int getRange() {
        return Config.PROSPECTOR_RANGE.get();
    }

    /** How many ore blocks {@link #scan()} lists at most. */
    @LuaFunction
    public final int getLimit() {
        return Config.SURVEY_LIMIT.get();
    }
}
