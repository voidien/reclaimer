package com.voidreclaimer.machine;

import net.neoforged.neoforge.items.IItemHandler;

/**
 * A machine a player can feed and empty by hand ({@link MachineBlock}): a click with an item puts in what a hopper could put in,
 * and a click with an empty hand takes out what a hopper could take out. The owner's answer of 2026-11-23 (n1122b-spinner-by-hand).
 */
public interface HandFed {
    /** The slots automation sees: the same rules hold for a hand. */
    IItemHandler items();
}
