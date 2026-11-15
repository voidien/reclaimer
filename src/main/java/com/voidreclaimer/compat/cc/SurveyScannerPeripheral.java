package com.voidreclaimer.compat.cc;

import com.voidreclaimer.Config;
import com.voidreclaimer.asteroid.OreProspector;
import com.voidreclaimer.ship.Ships;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Survey Scanner (CC: Tweaked, track item 12): a plain block with no block entity and no power, attached through CC's block capability like the
 * Sky Sensor. It reads the ore in reach the way the Ore Prospector module does ({@link OreProspector}, through any rock, real blocks, loaded
 * chunks only), but lists every ore and rich rock block, nearest first and at most {@link Config#SURVEY_LIMIT}, where the module marks one a kind.
 * After a scan the block waits {@link Config#SURVEY_COOLDOWN} seconds before it scans again (the owner's answer "an energy cost or cooldown":
 * a cooldown, as the block has no energy meter). The wait is kept per block in memory, not saved: a restart ends it.
 */
public final class SurveyScannerPeripheral extends SpawnTravelPeripherals.AtBlock {
    /** The game tick each scanner may scan again, per level; touched on the server thread only (every function using it runs on it). */
    private static final Map<Level, Map<BlockPos, Long>> READY_AT = new WeakHashMap<>();

    public SurveyScannerPeripheral(Level level, BlockPos pos) {
        super(level, pos, "survey_scanner");
    }

    /**
     * The ore blocks within {@link #getRange()} of this block, nearest first, at most {@link #getLimit()}: {@code x}, {@code y}, {@code z}
     * (blocks from the scanner, x east, y up, z south), {@code block} (the ore's id) and {@code distance}. On a vessel it is from the vessel's
     * place in the world; a scanner in a vessel's plot with no vessel reads nothing. A scan starts the block's cooldown, even one that finds
     * nothing; a scan before {@link #getCooldown()} reaches 0 gets the error "Cooling down: N s left" and no scan.
     */
    @LuaFunction(mainThread = true)
    public final List<Map<String, Object>> scan() throws LuaException {
        if (!(level instanceof ServerLevel server)) {
            return List.of();
        }
        Vec3 from = Ships.worldCentre(level, pos);
        if (from == null) {
            return List.of();
        }
        long now = level.getGameTime();
        long left = ticksLeft(now);
        if (left > 0) {
            throw new LuaException(String.format(Locale.ROOT, "Cooling down: %.1f s left", left / 20.0));
        }
        long wait = Config.SURVEY_COOLDOWN.get() * 20L;
        Map<BlockPos, Long> ready = READY_AT.computeIfAbsent(level, l -> new HashMap<>());
        ready.values().removeIf(at -> at <= now);
        if (wait > 0) {
            ready.put(pos, now + wait);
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

    /** Seconds until this block may {@link #scan()} again: 0 when it may now. */
    @LuaFunction(mainThread = true)
    public final double getCooldown() {
        return ticksLeft(level.getGameTime()) / 20.0;
    }

    /** How many ticks this block still waits at game tick {@code now}. */
    private long ticksLeft(long now) {
        Map<BlockPos, Long> ready = READY_AT.get(level);
        Long at = ready == null ? null : ready.get(pos);
        // Capped at the config's wait, so lowering it (to 0, say) shortens a wait already running.
        return at == null ? 0 : Math.max(0, Math.min(at - now, Config.SURVEY_COOLDOWN.get() * 20L));
    }

    /** Ends the cooldown of the scanner at {@code pos}, as a restart does: for GameTests that scan one block more than once. */
    public static void endCooldown(Level level, BlockPos pos) {
        Map<BlockPos, Long> ready = READY_AT.get(level);
        if (ready != null) {
            ready.remove(pos);
        }
    }
}
