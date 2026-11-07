package com.voidreclaimer.api.holo;

import java.util.function.IntSupplier;

/**
 * One thing a Holo Projector can show, registered in {@code void_reclaimer:holo_mode}: the built-in text, readout, model,
 * body, globe, ship and map, and whatever an addon adds. This is the server's half: what to do for the mode while it is
 * shown. A projector saves its mode by id, so a mode that is gone (its addon removed) is kept and comes back with it.
 *
 * @param refresh           the server's work for the mode, run when the mode is chosen through
 *                          {@link HoloProjector#refresh()} and then every {@code every} ticks; {@link Refresh#NONE} for a
 *                          mode the client draws from what it already has
 * @param every             ticks between two refreshes, read each time so a config option can drive it; at least 1
 * @param keepsWrittenLines whether a line a program writes to a projector in this mode joins the lines it shows (text);
 *                          otherwise the write starts fresh text. Either way the projector then shows text
 */
public record HoloMode(Refresh refresh, IntSupplier every, boolean keepsWrittenLines) {
    /** A mode with no server work, such as a model the client draws by itself. */
    public static HoloMode still(boolean keepsWrittenLines) {
        return new HoloMode(Refresh.NONE, () -> Integer.MAX_VALUE, keepsWrittenLines);
    }

    /** Whether a projector on its {@code tick} (its own count, so projectors spread out) refreshes now. */
    public boolean due(long tick) {
        return refresh != Refresh.NONE && Math.floorMod(tick, Math.max(1, every.getAsInt())) == 0;
    }

    /** The server's work for a mode, on the server thread. */
    @FunctionalInterface
    public interface Refresh {
        Refresh NONE = projector -> {};

        void refresh(HoloProjector projector);
    }
}
