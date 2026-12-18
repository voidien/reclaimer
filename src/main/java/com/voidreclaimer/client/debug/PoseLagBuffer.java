package com.voidreclaimer.client.debug;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;

/**
 * The delay behind {@code /vrclient poselag} ({@link PoseLag}): each ship's last few poses, so the pose a ship takes this tick is the
 * one it had {@code ticks} updates ago. A ship seen for fewer updates than that gives its oldest; one not updated between two
 * {@link #dropUnseen} calls is dropped. No game classes, so it is unit-tested ({@code PoseLagBufferTest}).
 */
public final class PoseLagBuffer<K, P> {
    private final int cap;
    private final UnaryOperator<P> copy;
    private final Map<K, ArrayDeque<P>> past = new HashMap<>();
    private final Set<K> seen = new HashSet<>();
    private int ticks;

    /** {@code copy}: a copy of a pose the caller may change after handing it in. */
    public PoseLagBuffer(int cap, UnaryOperator<P> copy) {
        this.cap = Math.max(0, cap);
        this.copy = copy;
    }

    /** Sets the delay, held to 0 to the cap, and says what it was set to; 0 forgets every pose. */
    public int setTicks(int wanted) {
        ticks = Math.max(0, Math.min(cap, wanted));
        if (ticks == 0) {
            clear();
        }
        // A shortened lag drops a ship's older poses at its next update (trim).
        return ticks;
    }

    public int ticks() {
        return ticks;
    }

    public int cap() {
        return cap;
    }

    /** The pose {@code ship} takes for {@code newest}: {@code newest} itself with the delay off, else the one {@link #ticks} updates back. */
    public P delayed(K ship, P newest) {
        if (ticks == 0) {
            return newest;
        }
        ArrayDeque<P> poses = past.computeIfAbsent(ship, key -> new ArrayDeque<>());
        poses.addLast(copy.apply(newest));
        trim(poses);
        seen.add(ship);
        return poses.peekFirst();
    }

    /** Drops each ship not updated since the last call (gone, or out of sight); called once a client tick. */
    public void dropUnseen() {
        for (Iterator<K> ships = past.keySet().iterator(); ships.hasNext();) {
            if (!seen.contains(ships.next())) {
                ships.remove();
            }
        }
        seen.clear();
    }

    /** How many ships have poses held. */
    public int ships() {
        return past.size();
    }

    public void clear() {
        past.clear();
        seen.clear();
    }

    private void trim(ArrayDeque<P> poses) {
        while (poses.size() > ticks + 1) {
            poses.pollFirst();
        }
    }
}
