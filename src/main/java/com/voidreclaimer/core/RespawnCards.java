package com.voidreclaimer.core;

/** Pure helpers for the respawn cards on the death screen, kept free of rendering classes so they can be unit-tested. */
public final class RespawnCards {
    public static final char FULL = '●';
    public static final char EMPTY = '○';

    private RespawnCards() {}

    /** Charge pips such as "●●○": {@code charges} full pips out of {@code max}. Out-of-range values are clamped. */
    public static String pips(int charges, int max) {
        int total = Math.max(0, max);
        int full = Math.max(0, Math.min(total, charges));
        return String.valueOf(FULL).repeat(full) + String.valueOf(EMPTY).repeat(total - full);
    }

    /**
     * How many of {@code total} cards show in {@code room} px of screen, each {@code cardHeight} tall with {@code gap} under it: all of them
     * when they fit, and otherwise as many as leave room for the "more" button ({@code moreHeight}) under them. Never fewer than one.
     */
    public static int shown(int total, int room, int cardHeight, int gap, int moreHeight) {
        int step = cardHeight + gap;
        // The last card needs no gap under it.
        if (total * step - gap <= room) {
            return Math.max(0, total);
        }
        return Math.max(1, Math.min(total, (room - moreHeight) / step));
    }

    /** The first card of the next page: {@code shown} further on, the last page ending on the last card, and after it back to the first. */
    public static int nextPage(int first, int total, int shown) {
        if (first + shown >= total) {
            return 0;
        }
        return Math.min(first + shown, Math.max(0, total - shown));
    }

    /** The first card after the mouse wheel moved the list by {@code rows}, kept inside the list. */
    public static int scrolled(int first, int rows, int total, int shown) {
        return Math.max(0, Math.min(first + rows, total - shown));
    }

    /**
     * The choice to keep when the cards are built again over an open death screen (a core's charges changed): the one chosen while it is
     * still among the cards that can be chosen, and otherwise {@code fallback} (the spawn).
     */
    public static <T> T kept(T chosen, java.util.List<T> choices, T fallback) {
        return choices.contains(chosen) ? chosen : fallback;
    }

    /** Whole blocks between the death spot and a core, for "123 m away". */
    public static int blocks(double dx, double dy, double dz) {
        return (int) Math.round(Math.sqrt(dx * dx + dy * dy + dz * dz));
    }

    /** The lang key of a card's "N blocks from here": its own for one block, so it reads "1 block from here". */
    public static String distanceKey(long blocks) {
        return blocks == 1 ? "screen.void_reclaimer.respawn.distance_one" : "screen.void_reclaimer.respawn.distance";
    }

    /**
     * The lang key of the death screen's line on the way back, "Your body's wreck holds 42 stacks; this Drone carries 18" (the owner's
     * answer n1123e-death-trips): its own for a wreck of one stack, and none when the death left no wreck, which draws no line.
     */
    public static java.util.Optional<String> wreckLineKey(int wreckStacks) {
        return wreckStacks <= 0 ? java.util.Optional.empty()
                : java.util.Optional.of(wreckStacks == 1 ? "screen.void_reclaimer.respawn.wreck_line_one" : "screen.void_reclaimer.respawn.wreck_line");
    }

    /**
     * The lang key of the death screen's warning under the wreck line, "No HUD Link: no marker will lead back to the wreck": only when the
     * death left a wreck and the HUD is not complete, since the death marker waits for the Link ({@code HudGate.WAITS}; the owner's answer
     * on the 12-20 playthrough's item 21, over showing the marker without the Link).
     */
    public static java.util.Optional<String> noLinkLineKey(int wreckStacks, boolean hudComplete) {
        return wreckStacks <= 0 || hudComplete ? java.util.Optional.empty() : java.util.Optional.of("screen.void_reclaimer.respawn.no_link");
    }
}
