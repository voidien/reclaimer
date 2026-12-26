package com.voidreclaimer.compat.jei;

import com.voidreclaimer.dust.DustTransfer;

/** Where the dusts a Recycler gives stand on its JEI page: two to a row, from the top left. No game in it, for the unit tests. */
final class DustGrid {
    static final int LEFT = 60, TOP = 5, COLUMN = 50, ROW = 12;
    /** Places on the page. Ours are five kinds; should a pack's item give more than six, the last place stands for the rest. */
    static final int PLACES = 6;

    private DustGrid() {}

    static int x(int place) {
        return LEFT + place % 2 * COLUMN;
    }

    static int y(int place) {
        return TOP + place / 2 * ROW;
    }

    /** How many of {@code kinds} have a place of their own. */
    static int own(int kinds) {
        return kinds > PLACES ? PLACES - 1 : kinds;
    }

    /** The place the mouse is over, or -1: {@code own} places for one kind each, and one more when there are kinds left. */
    static int placeAt(double mouseX, double mouseY, int kinds) {
        if (mouseX < LEFT || mouseX >= LEFT + 2 * COLUMN || mouseY < TOP - 1 || mouseY >= TOP - 1 + PLACES / 2 * ROW) {
            return -1;
        }
        int place = (int) ((mouseX - LEFT) / COLUMN) + 2 * (int) ((mouseY - (TOP - 1)) / ROW);
        return place < Math.min(kinds, PLACES) ? place : -1;
    }

    /** An amount as the goggles write it, never more than there is; what they would call 0 is "&lt;0.1" here, as it is not nothing. */
    static String amount(float amount) {
        String shown = DustTransfer.shown(amount);
        return shown.equals("0") ? "<0.1" : shown;
    }
}
