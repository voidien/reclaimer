package com.voidreclaimer.railgun;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** What a Railgun Crate tells a player who takes from it (a class of its own, so a test can read it without starting the game). */
final class CargoCrateText {
    private CargoCrateText() {}

    /** What a take says: its own for one stack, so it reads "You took 1 stack", not "1 stacks"; what is left follows as a count, with nothing to agree with. */
    static MutableComponent taken(int taken, int left) {
        return Component.translatable(taken == 1 ? "message.void_reclaimer.crate.taken_one" : "message.void_reclaimer.crate.taken", taken, left);
    }
}
