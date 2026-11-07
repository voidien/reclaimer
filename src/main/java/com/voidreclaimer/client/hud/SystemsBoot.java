package com.voidreclaimer.client.hud;

import java.util.Collection;
import java.util.Set;
import java.util.function.Predicate;
import javax.annotation.Nullable;

/**
 * The HUD's "systems online" boot (docs/design/ui.md, "Systems online"): when it plays, and how it looks at each moment of its second.
 * Pure, for the tests; {@link BootLayer} watches the body and draws it.
 */
public final class SystemsBoot {
    /** How long the boot lasts, in ticks: a second. */
    public static final int TICKS = 20;
    /** The share of the boot the scan line takes to cross the screen. */
    static final double SWEEP = 0.5;
    /** The share at each end over which the text fades in or out. */
    static final double FADE = 0.25;
    /** While the scan line runs, the text blinks this many ticks on, then as many off. */
    static final int BLINK_HALF = 2;

    private SystemsBoot() {}

    /** What came online: a frame of a size class the body did not have a tick before, or a part not fitted before this session. */
    public record Change<F, P>(@Nullable F frame, @Nullable P part) {
        public boolean any() {
            return frame != null || part != null;
        }
    }

    /**
     * What came online between the last look, whose frame was {@code lastFrame} (null when there was none: the player has only just joined
     * or come back), and this one. A new frame wins over a new part, since a new frame brings its own parts. {@code seenParts} is every part
     * fitted this session: one fitted again comes back quietly, and so does all a body has at the first look.
     */
    public static <F, P> Change<F, P> change(@Nullable F lastFrame, Set<P> seenParts, F frame, Collection<P> parts) {
        if (lastFrame == null) {
            return new Change<>(null, null);
        }
        if (!lastFrame.equals(frame)) {
            return new Change<>(frame, null);
        }
        for (P part : parts) {
            if (!seenParts.contains(part)) {
                return new Change<>(null, part);
            }
        }
        return new Change<>(null, null);
    }

    /**
     * The lang key of the AI's own line in the chat when the thing named by {@code descriptionId} comes online: the item's description id
     * (or a size class's name key) and {@code .online}. A pack or an addon gives its sensor or frame a line by adding that key.
     */
    public static String onlineKey(String descriptionId) {
        return descriptionId + ".online";
    }

    /** The line the AI writes: its own when the language has it, else {@code fallback}, which is null when there is none and so no line. */
    @Nullable
    public static String logKey(String own, @Nullable String fallback, Predicate<String> exists) {
        return exists.test(own) ? own : fallback;
    }

    /** How the boot looks: where the scan line is, as a share of the screen's height down (-1 when there is none), and the text's alpha (0 to 1). */
    public record Look(double scan, double text) {}

    /**
     * The boot {@code t} of the way through (0 to 1), {@code tick} ticks in. A scan line crosses the screen top to bottom over the first half
     * while the text blinks, then the text holds and fades out. With flashing reduced there is no line and no blink: the text fades in and out.
     */
    public static Look at(double t, boolean reduceFlashing, int tick) {
        double fadeOut = Math.max(0.0, Math.min(1.0, (1.0 - t) / FADE));
        if (reduceFlashing) {
            return new Look(-1, Math.min(Math.max(0.0, Math.min(1.0, t / FADE)), fadeOut));
        }
        if (t < SWEEP) {
            return new Look(Math.max(0.0, t) / SWEEP, Flashing.shown(false, tick, BLINK_HALF) ? 1.0 : 0.0);
        }
        return new Look(-1, fadeOut);
    }
}
