package com.voidreclaimer.api.gravity;

import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * A block entity that gravity fields pull on, and through it the vessel that carries it, as the Artificial Mass block does (the
 * owner's answer of 2026-11-11: addons may make pulled masses). After each physics step every field that reaches the block, its own
 * vessel's included, pushes the vessel where the block stands, by {@link #pulledMass}. A block in the world, on no vessel, is pulled
 * nowhere. Server side only: on a client {@link #add} and {@link #remove} do nothing.
 *
 * <p>A pulled mass tells the mod when it comes and goes, as a block entity's {@code onLoad}, {@code setRemoved} and
 * {@code onChunkUnloaded} do: {@link #add} when it is loaded, {@link #remove} when it is removed or its chunk unloads. Its
 * {@link #pulledMass} is read at every physics step, on the server's thread, so it may change at any time with no call; it must be
 * cheap and must not change the world.
 */
public interface PulledMass {
    /**
     * How much of it the fields pull now, in Artificial Mass blocks: 1 is one block at full mass, 0 is none (switched off, out of
     * power). Held to 0..1, as that block's own setting is; a heavier pull takes more blocks.
     */
    double pulledMass();

    /** {@code mass} came into its level: placed, or its chunk loaded. */
    static <T extends BlockEntity & PulledMass> void add(T mass) {
        com.voidreclaimer.station.MassPull.add(mass);
    }

    /** {@code mass} left: broken, or its chunk unloaded. */
    static <T extends BlockEntity & PulledMass> void remove(T mass) {
        com.voidreclaimer.station.MassPull.remove(mass);
    }
}
