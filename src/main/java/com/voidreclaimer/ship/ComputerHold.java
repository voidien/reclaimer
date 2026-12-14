package com.voidreclaimer.ship;

import javax.annotation.Nullable;

/**
 * What a computer has set on a ship block, and which computer set it: a thruster's power ({@code setPower}, the owner's answers
 * {@code n1214e-q-thr-*}). The setting beats redstone and a Helm until that computer lets go ({@link #release}) or is no longer attached
 * to the block's peripheral (turned off, broken, unloaded, or cut off); then the block follows redstone again. The last computer to set
 * it holds it, and another computer's release does nothing ({@code n1214e-da-thr-two-computers}). It holds for as long as the computer
 * is on: no dead man's switch ({@code n1214e-q-thr-deadman}). Not saved: after a restart the block follows redstone
 * ({@code n1214e-q-thr-redstone}). Holds no CC type, so the ship code needs no CC to load. Server thread only.
 *
 * @param <T> what the computer sets
 */
public final class ComputerHold<T> {
    @Nullable
    private HelmBlockEntity.Computer holder;
    @Nullable
    private T value;

    /** {@code computer} sets {@code value} and holds the block, taking it from any other computer. */
    public void set(HelmBlockEntity.Computer computer, T value) {
        this.holder = computer;
        this.value = value;
    }

    /** Lets go if {@code computer} holds the block; whether it did. */
    public boolean release(HelmBlockEntity.Computer computer) {
        if (holder != null && holder.equals(computer)) {
            clear();
            return true;
        }
        return false;
    }

    /** What the holding computer set, or null when no attached computer holds the block (one that went is let go here). */
    @Nullable
    public T held() {
        if (holder != null && !holder.attached()) {
            clear();
        }
        return holder == null ? null : value;
    }

    /** Whether an attached computer holds the block. */
    public boolean isHeld() {
        return held() != null;
    }

    private void clear() {
        holder = null;
        value = null;
    }
}
