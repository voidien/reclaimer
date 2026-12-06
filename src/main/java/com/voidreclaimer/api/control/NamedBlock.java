package com.voidreclaimer.api.control;

/**
 * A block entity that owns its name, rather than leaving it to vanilla's {@code minecraft:custom_name}: the Station Core, the Station
 * Anchor and the Backup Core implement it, and an addon's block entity may. Every rename (CC's {@code setLabel}, a station's CC
 * {@code setName}, the Backup Core's screen) reaches it through {@link #setName}, after {@code BlockRenameEvent}, with the name already cleaned (filtered,
 * stripped and cut at 32 characters); a block entity that does not implement it keeps its name as {@code minecraft:custom_name}.
 */
public interface NamedBlock {
    /** The name shown for the block: the given one, or the block's own default when none is given. */
    String name();

    /** Gives the block {@code name}, already cleaned; an empty name clears it back to the block's default. Called on the server only. */
    void setName(String name);
}
