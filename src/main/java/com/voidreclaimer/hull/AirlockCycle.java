package com.voidreclaimer.hull;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.StringRepresentable;

/**
 * An airlock's rule: of the ways out of its room, only one stands open at a time. Asked for the next one, or finding a second one opened by
 * hand, it shuts them all, waits until they are at rest and {@link #PAUSE} ticks more, and opens the one asked for. A way that redstone
 * holds open can't be shut: it stays, and the others are shut. One that redstone holds shut can't be opened, so it is passed over. Pure, so it can be unit tested; {@link AirlockPanelBlockEntity} feeds it what
 * it sees and does what it says.
 */
public final class AirlockCycle {
    /** Ticks every way stays shut before the next one opens. */
    public static final int PAUSE = 20;
    private static final int NONE = -1;

    /** What the panel's lamp shows. */
    public enum Look implements StringRepresentable {
        /** No airlock here: the room is not closed, or has fewer than two ways out. */
        OFF("off"),
        READY("ready"),
        CYCLING("cycling"),
        /** Redstone holds a way open, so the others stay shut. */
        HELD("held");

        private final String name;

        Look(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    /**
     * One way out as it is now.
     *
     * @param open  whether it is open at all, or on its way open
     * @param still whether nothing of it moves
     * @param held  whether redstone holds it as it is: open, or shut (shut by a hand while the signal is on)
     */
    public record Way(boolean open, boolean still, boolean held) {}

    /** What to do now: the ways to shut, the one to open (-1 for none) and the lamp. */
    public record Step(List<Integer> shut, int open, Look look) {}

    /** The way that stands open, or stood open last. */
    private int last = NONE;
    /** The way to open once all are shut. */
    private int asked = NONE;
    private int waited;

    public int last() {
        return last;
    }

    /** Another room, or the same one after a load: it starts over, knowing at most which way was open last. */
    public void restart(int last) {
        this.last = last;
        this.asked = NONE;
        this.waited = 0;
    }

    /** The way that opens once all are shut, or -1. */
    public int asked() {
        return asked;
    }

    /** Goes on with a cycle that was cut off, by a restart say: {@code asked} opens once all are shut. */
    public void resume(int last, int asked) {
        restart(last);
        this.asked = asked;
    }

    public boolean cycling() {
        return asked != NONE;
    }

    /** Asks for the way after the last one opened that can be opened. False while it is already cycling, or if redstone leaves it none. */
    public boolean next(List<Way> ways) {
        for (int i = 0; i < ways.size(); i++) {
            if (ask(ways, (last + 1 + i) % ways.size())) {
                return true;
            }
        }
        return false;
    }

    /**
     * Asks for one way. False while it is already cycling, while redstone holds a way open or this one shut, or if this one is the one open
     * already.
     */
    public boolean ask(List<Way> ways, int way) {
        if (way < 0 || way >= ways.size() || ways.size() < 2 || cycling() || ways.get(way).held() || ways.stream().anyMatch(other -> other.open() && other.held())) {
            return false;
        }
        if (ways.get(way).open() && ways.stream().filter(Way::open).count() == 1) {
            return false;
        }
        asked = way;
        waited = 0;
        return true;
    }

    /** What to do now, {@code ticks} after it was last asked. */
    public Step step(List<Way> ways, int ticks) {
        if (ways.size() < 2) {
            restart(NONE);
            return new Step(List.of(), NONE, Look.OFF);
        }
        List<Integer> open = new ArrayList<>();
        List<Integer> free = new ArrayList<>();
        int held = NONE;
        for (int i = 0; i < ways.size(); i++) {
            if (!ways.get(i).open()) {
                continue;
            }
            open.add(i);
            if (ways.get(i).held()) {
                held = i;
            } else {
                free.add(i);
            }
        }
        if (held != NONE) {
            restart(held);
            return new Step(free, NONE, Look.HELD);
        }
        if (cycling()) {
            if (open.equals(List.of(asked)) && restAreStill(ways)) {
                // Another panel in the same room was first.
                restart(asked);
                return new Step(List.of(), NONE, Look.READY);
            }
            if (!open.isEmpty() || !ways.stream().allMatch(Way::still)) {
                waited = 0;
                return new Step(open, NONE, Look.CYCLING);
            }
            waited += ticks;
            if (waited < PAUSE) {
                return new Step(List.of(), NONE, Look.CYCLING);
            }
            int opening = asked;
            restart(opening);
            return new Step(List.of(), opening, Look.CYCLING);
        }
        if (open.size() > 1) {
            asked = open.stream().filter(way -> way != last).findFirst().orElse(open.get(0));
            waited = 0;
            return new Step(open, NONE, Look.CYCLING);
        }
        if (open.size() == 1) {
            last = open.get(0);
        }
        return new Step(List.of(), NONE, Look.READY);
    }

    /** Whether every way but the one asked for is at rest. */
    private boolean restAreStill(List<Way> ways) {
        for (int i = 0; i < ways.size(); i++) {
            if (i != asked && !ways.get(i).still()) {
                return false;
            }
        }
        return true;
    }
}
