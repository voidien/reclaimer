package com.voidreclaimer.ship;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.event.ShipCrashEvent;
import com.voidreclaimer.registry.ModSounds;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * How a crash sounds and looks (crash damage PR 1; the owner's answer of 2026-12-18, `docs/design/ships-and-stations.md`, "Crash damage:
 * the feel, the warning and the Repair Bay"): a crunch scaled to the hit's speed, and debris thrown off each block the hit cracked. A block
 * the hit breaks already plays vanilla's break sound and particles (level event 2001, which Sable sends to the players near the vessel and
 * shows on its hull), so it gets only the crunch here. Both go out at the block's own place, a vessel's plot for a vessel's block, which
 * Sable carries to where the hull is. Heard last and uncancelled, so a block an addon keeps makes no debris; a budget a server tick keeps a
 * hit on a thousand blocks from flooding the clients.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class CrashFx {
    private CrashFx() {}

    /** Debris particles sent in all, a server tick. */
    static final int PARTICLE_BUDGET = 240;
    /** Crunches played in all, a server tick. */
    static final int CRUNCH_BUDGET = 6;
    /** One crunch a tick for each cube this many blocks a side ({@code 1 << CELL_SHIFT}): a wide hit is a few crunches, not one a block. */
    static final int CELL_SHIFT = 3;

    private static final Set<Long> CELLS = new HashSet<>();
    private static int particles;
    private static int crunches;

    /** How hard a hit is, 0 to 1: 0 at the safe speed and under, 1 from the speed where a hit starts breaking more than the most blocks. */
    static double severity(double speed, double safe, double morePast) {
        if (speed <= safe) {
            return 0.0;
        }
        return Math.min(1.0, (speed - safe) / Math.max(morePast - safe, 1.0));
    }

    /** The crunch's volume: louder, and so heard further, the harder the hit. */
    static float volume(double severity) {
        return (float) (0.5 + 0.7 * severity);
    }

    /** The crunch's pitch: deeper the harder the hit. */
    static float pitch(double severity) {
        return (float) (1.1 - 0.45 * severity);
    }

    /** Debris particles for one cracked block. */
    static int debris(double severity) {
        return 3 + (int) Math.round(9 * severity);
    }

    /** Of {@code wanted}, how many fit in what is left of a budget of {@code budget} once {@code used} are spent. */
    static int fits(int wanted, int used, int budget) {
        return Math.max(0, Math.min(wanted, budget - used));
    }

    /** The cell a crunch at {@code pos} speaks for. */
    static long cell(BlockPos pos) {
        return BlockPos.asLong(pos.getX() >> CELL_SHIFT, pos.getY() >> CELL_SHIFT, pos.getZ() >> CELL_SHIFT);
    }

    /** Particles sent this server tick so far. For the tests. */
    public static int particlesThisTick() {
        return particles;
    }

    /** Crunches played this server tick so far. For the tests. */
    public static int crunchesThisTick() {
        return crunches;
    }

    @SubscribeEvent
    static void onTickStart(ServerTickEvent.Pre event) {
        CrashTripwire.guard(event.getServer(), "CrashFx tick start", () -> tickStart(event));
    }

    private static void tickStart(ServerTickEvent.Pre event) {
        CELLS.clear();
        particles = 0;
        crunches = 0;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onShipCrash(ShipCrashEvent event) {
        CrashTripwire.guard(event.getLevel().getServer(), "CrashFx crash", () -> crash(event));
    }

    private static void crash(ShipCrashEvent event) {
        ServerLevel level = event.getLevel();
        BlockPos pos = event.getPos();
        BlockState state = level.getBlockState(pos);
        if (state.isAir()) {
            return;
        }
        double severity = severity(event.getSpeed(), Config.CRASH_SAFE_SPEED.get(), Config.CRASH_MORE_PAST.get());
        if (crunches < CRUNCH_BUDGET && CELLS.add(cell(pos))) {
            crunches++;
            level.playSound(null, pos, ModSounds.CRASH_CRUNCH.get(), SoundSource.BLOCKS, volume(severity), pitch(severity));
        }
        if (event.isBreak()) {
            return;
        }
        int count = fits(debris(severity), particles, PARTICLE_BUDGET);
        if (count > 0) {
            particles += count;
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                    count, 0.35, 0.35, 0.35, 0.15);
        }
    }
}
