package com.voidreclaimer.ship;

import javax.annotation.Nullable;

/**
 * The Helm's record of the autopilot commands its script gave (n1116z-ap-command-serial, -last-end and -self-flag, the owner's answers of
 * 2026-11-17): a rising number for each new command, so a script can tell this command's end from an older one's, and how the last
 * command ended, including whether the script itself caused the end (it ended or replaced the command) or the world did (the vessel
 * went out of range, a clamp took it, a pilot sat). Pure, so the rules are tested without a world; the Helm keeps one and feeds it.
 * Not saved: a script that starts again after a restart starts its numbers again too.
 */
public final class CommandLog {
    /**
     * How a command ended: its {@code serial}, its {@code command} name, the {@code reason} (one of {@code HelmAutopilotEndedEvent}'s), and
     * {@code own}, whether the Helm's own script caused it.
     */
    public record End(long serial, String command, String reason, boolean own) {}

    /** The reasons that are always the script's own doing: it ended its command with {@code clearAutopilot}, or let go of the Helm. */
    private static final String CLEARED = com.voidreclaimer.api.event.HelmAutopilotEndedEvent.CLEARED;

    private long issued;
    private long standing;
    @Nullable
    private End last;

    /**
     * A command is given to the Helm. A renewal of the standing command (the same computer giving the same name again) keeps its number;
     * any other is a new command and takes the next. Returns the number the standing command has.
     */
    public long give(boolean renewal) {
        if (!renewal || standing == 0) {
            standing = ++issued;
        }
        return standing;
    }

    /** The number of the command that stands, or 0 when none does. */
    public long standing() {
        return standing;
    }

    /** No command stands any more, and none ended (a command that was never kept). */
    public void forget() {
        standing = 0;
    }

    /**
     * The command {@code command} ended for {@code reason}; {@code own} says the script caused it. It is remembered as the last end.
     * {@code serial} is the number the ended command had: the standing one (0 reads as that), or an earlier one the caller kept from before
     * a new command took its place. Ending the standing command leaves none standing; ending an earlier one leaves the new one as it is.
     */
    public End end(long serial, String command, String reason, boolean own) {
        long ended = serial != 0 ? serial : standing;
        End end = new End(ended, command, reason, own);
        last = end;
        if (ended == standing) {
            standing = 0;
        }
        return end;
    }

    /** How the last command ended, or null when none has ended since the Helm was loaded. */
    @Nullable
    public End last() {
        return last;
    }

    /**
     * Whether an end for {@code reason} is the script's own doing when nothing else says: {@code "cleared"} is; every other reason
     * ({@code "replaced"} by another computer, {@code "out_of_range"}, {@code "docked"}, {@code "pilot"}, {@code "script_lost"}...) is the
     * world's, or another script's. A command replaced by the same computer's own new command is told with {@code own} set by the caller.
     */
    public static boolean ownByReason(String reason) {
        return CLEARED.equals(reason);
    }
}
