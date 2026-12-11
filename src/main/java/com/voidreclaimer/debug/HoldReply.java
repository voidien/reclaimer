package com.voidreclaimer.debug;

import javax.annotation.Nullable;
import net.minecraft.core.Direction;

/** The reply of {@code debug hold <targets> [up|release|park]} (command/ModCommands): pure, so a unit test reads it. */
public final class HoldReply {
    /** How far down a held body looks for its vessel's blocks before {@code debug hold} warns that it has no deck under it. */
    public static final int DECK_LOOK = 32;

    private HoldReply() {}

    /**
     * How many were let go ({@code up} null), parked or held, and a warning for the {@code floorless} held with no deck of the vessel
     * under them: held with no field, a body falls through the vessel's frame without end (debug-hold-floorless).
     */
    public static String text(@Nullable Direction up, boolean parked, int count, int floorless) {
        if (up == null) {
            return "Let go of " + count;
        }
        String reply = (parked ? "Parked " : "Held ") + count + " in the nearest ship's frame, up " + up.getName();
        return floorless == 0 ? reply
                : reply + "; " + floorless + " with no deck of it under them within " + DECK_LOOK
                        + " blocks: held with no field, they fall through its frame without end (stand them on its deck first)";
    }
}
