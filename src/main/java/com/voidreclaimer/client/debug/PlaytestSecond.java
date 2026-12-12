package com.voidreclaimer.client.debug;

/**
 * One second of the play-test recorder's client row ({@code /vrclient record}, {@link PlaytestRecorder}), gathered as it passes: the frames
 * drawn and the longest gap between two, the blocks the body moved each client tick, and the server's position corrections. Pure: the
 * caller gives every time in nanoseconds, so a test drives it with made-up times. A second ends at the first frame a second or more after
 * it began; {@link #close} gives its numbers and starts the next from there.
 */
public final class PlaytestSecond {
    private static final long SECOND = 1_000_000_000L;

    /** A closed second's numbers: frames a second, the longest frame in ms, the mean speed in blocks a second, the corrections. */
    public record Numbers(double fps, double frameMsMax, double speedBps, int corrections) {}

    private long began = -1L;
    private long lastFrame = -1L;
    private int frames;
    private long longest;
    private double moved;
    private int movedTicks;
    private int corrections;

    /** A frame ended at {@code now}: the first one only starts the clock. */
    public void frame(long now) {
        if (began < 0L) {
            began = now;
            lastFrame = now;
            return;
        }
        longest = Math.max(longest, now - lastFrame);
        lastFrame = now;
        frames++;
    }

    /** A client tick moved the body {@code blocks} by its own flight or walk (a tick the server moved it in is left out by the caller). */
    public void moved(double blocks) {
        moved += blocks;
        movedTicks++;
    }

    /** The server put the body somewhere else. */
    public void correction() {
        corrections++;
    }

    /** Whether the second that began at the first frame is over by {@code now}. */
    public boolean due(long now) {
        return began >= 0L && now - began >= SECOND;
    }

    /** This second's numbers, ending at {@code now}; the next second begins there. */
    public Numbers close(long now) {
        double seconds = Math.max(1L, now - began) / (double) SECOND;
        Numbers numbers = new Numbers(frames / seconds, longest / 1_000_000.0, movedTicks == 0 ? 0.0 : moved / movedTicks * 20.0, corrections);
        began = now;
        frames = 0;
        longest = 0L;
        moved = 0.0;
        movedTicks = 0;
        corrections = 0;
        return numbers;
    }
}
