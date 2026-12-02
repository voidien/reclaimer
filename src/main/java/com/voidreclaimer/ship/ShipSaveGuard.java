package com.voidreclaimer.ship;

import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.server.level.ServerLevel;

/**
 * Takes a ship that Sable has marked removed off its level's list before the level saves (the full CI's crash of 2026-12-01,
 * {@code ci-red-body-removed}). Sable 2.0.6 marks a ship removed the moment a block change leaves it with no mass or no blocks, or
 * when it strays out of the height range, and takes it off the list only at the head of its level's next tick. Its save serializes
 * every listed ship, asking each body for its speed, and a marked ship's is refused: "Body has been removed" ends the server. A Docking
 * Clamp's dock and a station's set-down empty a vessel so (Simulated's disassembly moves its blocks and leaves the empty ship to Sable),
 * from a block entity's tick, after the head of the level's tick; so does breaking a ship's last block from anything that runs later
 * in the tick. One such in the tick an autosave falls on crashed the game: in the Aeronautics suite 32 ships, most of them docks, were
 * left so for a tick, several within 30 ticks of the first autosave. This does at the save what the level's next tick would have done:
 * Sable's own {@code processSubLevelRemovals}, only when a listed ship is marked removed, so a save with none is untouched.
 */
public final class ShipSaveGuard {
    private ShipSaveGuard() {}

    /** Called by {@code ServerLevelSaveMixin} as {@code level} starts to save. Returns how many marked ships were listed. */
    public static int beforeSave(ServerLevel level) {
        ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container == null) {
            return 0;
        }
        int marked = markedRemoved(container);
        // Sable's pass walks the list it removes from, so a marked ship just after one it removed is skipped: pass again while it helps.
        for (int left = marked, before = Integer.MAX_VALUE; left > 0 && left < before; ) {
            container.processSubLevelRemovals();
            before = left;
            left = markedRemoved(container);
        }
        return marked;
    }

    /** How many of the ships {@code container} lists are marked removed, which a save would crash on. */
    public static int markedRemoved(ServerSubLevelContainer container) {
        int marked = 0;
        for (ServerSubLevel ship : container.getAllSubLevels()) {
            if (ship.isRemoved()) {
                marked++;
            }
        }
        return marked;
    }
}
