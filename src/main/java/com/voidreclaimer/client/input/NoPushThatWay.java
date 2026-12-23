package com.voidreclaimer.client.input;

import com.voidreclaimer.ship.PilotInput;

/**
 * Which way a pilot has just asked the vessel to push that none of its thrusters can: the key does nothing, and without a word a pilot takes
 * it for a fault (play finding of 12-23e). Pure; the ways are the Helm readout's {@code move}, forward 0, back 1, right 2, left 3, up 4, down 5.
 */
final class NoPushThatWay {
    /** The lang keys' last parts, by way. */
    static final String[] WAYS = {"forward", "back", "right", "left", "up", "down"};

    private NoPushThatWay() {}

    /**
     * The first way that {@code now} asks for and {@code last} did not, with nothing in {@code reach} to push it; -1 for none. A held key is
     * told of once, as it goes down.
     */
    static int asked(PilotInput last, PilotInput now, double[] reach) {
        int[] before = {last.surge(), last.sway(), last.heave()};
        int[] after = {now.surge(), now.sway(), now.heave()};
        for (int axis = 0; axis < after.length; axis++) {
            int way = axis * 2 + (after[axis] < 0 ? 1 : 0);
            if (after[axis] != 0 && after[axis] != before[axis] && reach[way] <= 0.0) {
                return way;
            }
        }
        return -1;
    }
}
