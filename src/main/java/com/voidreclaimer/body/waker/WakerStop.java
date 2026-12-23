package com.voidreclaimer.body.waker;

import net.minecraft.network.chat.Component;

/** Why a Waker does nothing, or stopped; each but the silent ones is one line to its player. */
public enum WakerStop {
    /** No wreck that can be woken has a block in reach. */
    NO_WRECK("no_wreck"),
    /** The wreck in reach is awake already. */
    AWAKE("awake"),
    /** Not enough energy for the next tick. */
    NO_POWER("no_power"),
    /** The wreck it was charging is out of reach now. */
    TOO_FAR("too_far"),
    /** Something is in a hand. */
    HAND_FULL("hand_full"),
    /** The key was let go, the pack came off or its body is gone: the player did that and needs no telling. */
    LET_GO("");

    private final String line;

    WakerStop(String line) {
        this.line = line;
    }

    boolean told() {
        return !line.isEmpty();
    }

    Component text(float reach) {
        return Component.translatable("message.void_reclaimer.waker." + line, net.minecraft.util.Mth.floor(reach));
    }
}
