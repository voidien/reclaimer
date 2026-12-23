package com.voidreclaimer.body.lifter;

import java.util.Locale;
import net.minecraft.network.chat.Component;

/** Whether a Lifter lifts a block, or sets one down, and why not; each but {@link #OK} is one line on the action bar. */
public enum LiftCheck {
    OK,
    /** Not in {@code #void_reclaimer:lifter_can_carry}, or without a block entity to keep an id in. */
    NOT_CARRIED,
    /** In {@code #void_reclaimer:lifter_never_carries} or {@code #c:relocation_not_supported}. */
    NEVER_MOVED,
    /** Part of a bigger tank, vault or machine, or half of a pair that does not come apart as a double chest does. */
    JOINED,
    /** The only block of its vessel, which would be gone with it. */
    LAST_OF_VESSEL,
    OWNED, LOCKED,
    /** It keeps things of a mod that is gone, or would not come back whole. */
    UNREADABLE,
    NOT_ALLOWED, NO_POWER,
    /** Its place could not be written to the disk, and nothing is moved before it is. */
    NOT_SAVED,
    CARRYING,
    NO_ROOM,
    /** Beside a block of its kind it would become one with: a vault beside a vault. */
    WOULD_JOIN,
    /** Aboard a vessel, or beside one, with no surface aimed at: a block left in the open there would be in its way. */
    NEAR_VESSEL,
    /** A crash cut a move in two and the vessel it was on is not here yet, so nobody can tell where the block is. */
    IN_DOUBT;

    public String key() {
        return "message.void_reclaimer.lifter." + name().toLowerCase(Locale.ROOT);
    }

    public Component text() {
        return Component.translatable(key());
    }
}
