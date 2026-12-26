package com.voidreclaimer.machine.press;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

/** The Powered Press's sums, with no game in them: which pads a stroke presses, the dust it takes, the power it holds and why it stands still. */
public final class PressRules {
    /** Pads on its bed: as many things go in one stroke. */
    public static final int PADS = 4;
    /** Slots a stroke's results are taken from. */
    public static final int OUTPUTS = 8;
    /** Strokes its buffer holds the power for. */
    public static final int STROKES_HELD = 40;
    /** The most dust its tank holds. */
    public static final float DUST_CAPACITY = 16f;

    /** What it does, as its goggles and a computer read it: the end of a {@code goggles.void_reclaimer.press.*} key. */
    public static final String PRESSING = "pressing", EMPTY = "empty", FULL = "full", NO_POWER = "no_power", NO_DUST = "no_dust", REDSTONE = "redstone",
            SWITCHED_OFF = "switched_off", DISABLED = "disabled";

    /** Dust is counted in floats: this much short of a whole one is a whole one. */
    static final float EPSILON = 1.0E-4f;

    private PressRules() {}

    /**
     * How many things it can pay for: {@code paid} that dust taken earlier still covers, and {@code perDust} for each whole dust in its tank.
     * With {@code perDust} 0 pressing takes no dust.
     */
    public static int affordable(int paid, float dust, int perDust) {
        if (perDust <= 0) {
            return Integer.MAX_VALUE;
        }
        long whole = (long) Math.floor(Math.max(0f, dust) + EPSILON);
        return (int) Math.min(Integer.MAX_VALUE, Math.max(0, paid) + whole * perDust);
    }

    /**
     * How much to draw from the tanks touching it, which hold {@code there} between them: as far as its own tank has room, and only up to a
     * whole dust, as a part of one presses nothing. 0 when what is there makes no whole one more.
     */
    public static float toDraw(float dust, float there) {
        double whole = Math.floor(Math.min(DUST_CAPACITY, (double) dust + there) + EPSILON);
        return whole <= Math.floor(dust + EPSILON) ? 0f : Math.min(there, (float) (whole - dust));
    }

    /** Whole dust to take for {@code pressed} things, {@code paid} of them covered already. */
    public static int dustDue(int pressed, int paid, int perDust) {
        int owed = pressed - Math.max(0, paid);
        return perDust <= 0 || owed <= 0 ? 0 : (owed + perDust - 1) / perDust;
    }

    /** How many more things the dust taken covers once {@code pressed} are done and {@link #dustDue} is paid. */
    public static int paidAfter(int pressed, int paid, int perDust) {
        return perDust <= 0 ? Math.max(0, paid) : Math.max(0, paid) + dustDue(pressed, paid, perDust) * perDust - pressed;
    }

    /** The pads a stroke presses: those {@code ready}, in order, as far as the dust goes. */
    public static List<Integer> going(boolean[] ready, int affordable) {
        List<Integer> pads = new ArrayList<>();
        for (int pad = 0; pad < ready.length && pads.size() < affordable; pad++) {
            if (ready[pad]) {
                pads.add(pad);
            }
        }
        return pads;
    }

    /** The Forge Energy it holds: {@link #STROKES_HELD} strokes of {@code ticks} at {@code perTick}. */
    public static int capacity(int perTick, int ticks) {
        return (int) Math.min(Integer.MAX_VALUE, (long) perTick * ticks * STROKES_HELD);
    }

    /**
     * What it does this tick, the first of these that holds: {@code allowed} in the settings, {@code enabled} by a computer, a {@code held} result
     * that found no room, something on its pads it can press, no redstone signal (asked only by then, as it reads the blocks round it), dust, power.
     */
    public static String status(boolean allowed, boolean enabled, boolean held, boolean anyReady, BooleanSupplier signal, int affordable, boolean powered) {
        if (!allowed) {
            return DISABLED;
        }
        if (!enabled) {
            return SWITCHED_OFF;
        }
        if (held) {
            return FULL;
        }
        if (!anyReady) {
            return EMPTY;
        }
        if (signal.getAsBoolean()) {
            return REDSTONE;
        }
        if (affordable <= 0) {
            return NO_DUST;
        }
        return powered ? PRESSING : NO_POWER;
    }
}
