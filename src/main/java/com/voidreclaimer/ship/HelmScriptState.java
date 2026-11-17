package com.voidreclaimer.ship;

import com.voidreclaimer.ship.HelmBlockEntity.Computer;
import com.voidreclaimer.ship.HelmBlockEntity.Script;
import java.util.UUID;
import javax.annotation.Nullable;

/**
 * What a Helm knows of the things that fly it besides its pilot (n1116z-ap-state-class, the owner's answer of 2026-11-17): the script of a
 * computer, when it last spoke, the hold the Helm keeps once a script is lost, and the vessel the Helm matches speed with. These were
 * four fields of {@link HelmBlockEntity}, changed from a dozen places; they are one class now, pure (no world, no clock of its own: the
 * game time comes in), so each rule is tested alone. The Helm keeps one and does what the world makes of an answer: it tells the game
 * bus, marks itself changed, reads the config.
 *
 * <p>Only the loss hold and its setting are saved ({@link #savesAsHolding}, {@link #loadSaved}); a script and a match are not: a
 * computer forgets its script's hold over a restart, so a vessel saved under a script comes back as one that lost it.
 */
final class HelmScriptState {
    /** What {@link #give} did: the command the script held {@code before}, whether it was this computer's ({@code own}), whether the new one is {@code kept}, and whether what is saved {@code changed}. */
    record Given(@Nullable Autopilot before, boolean own, boolean kept, boolean changed) {}

    @Nullable
    private Script script;
    /** The game time the script last set anything: the dead man's switch counts from it. */
    private long renewed;
    /** Whether the Helm holds its vessel after losing its script, until a pilot sits or a script speaks again. */
    private boolean lossHold;
    /** Whether a Helm that loses its script lets the vessel coast; false, the default, it holds it. */
    private boolean coastOnLoss;
    /** The vessel this Helm matches speed with (the pilot's, or a script's {@code matchNearestVessel}); a {@code matchVelocity} command has its own. */
    @Nullable
    private UUID matched;

    // ---- the script ----

    /** The script at this Helm, or null. */
    @Nullable
    Script script() {
        return script;
    }

    /** The command the script holds, or null. */
    @Nullable
    Autopilot command() {
        return script == null ? null : script.autopilot();
    }

    /** Whether {@code computer} is the script at this Helm. */
    boolean owns(Computer computer) {
        return script != null && script.computer().equals(computer);
    }

    /** What {@code computer} has set at this Helm, or what a computer new to it starts with. */
    private Script of(Computer computer) {
        return owns(computer) ? script : Script.fresh(computer);
    }

    /**
     * A script takes the Helm, or the one that has it speaks again: its time starts anew and a hold after an earlier loss ends. True when
     * what is saved changed (the Helm was free, or held after a loss), for the Helm to mark itself.
     */
    boolean arrive(long now) {
        renewed = now;
        if (script == null || lossHold) {
            lossHold = false;
            return true;
        }
        return false;
    }

    /**
     * {@code computer} takes the Helm with these axes, in place of any other script; its dampener, RCS lock and command stay as it set
     * them, and both holds are on for a computer new to the Helm. The axes are not kept while the vessel cannot be flown ({@code canFly}).
     * True when what is saved changed.
     */
    boolean input(Computer computer, PilotAxes axes, boolean canFly, long now) {
        Script mine = of(computer);
        boolean changed = arrive(now);
        script = new Script(computer, canFly ? axes : PilotAxes.NONE, mine.dampener(), mine.rcsLock(), mine.autopilot());
        return changed;
    }

    /** {@code computer} sets its dampener, taking the Helm (with no axis touched) if it was not its script already. True when what is saved changed. */
    boolean dampener(Computer computer, boolean dampener, long now) {
        Script mine = of(computer);
        boolean changed = arrive(now);
        script = new Script(computer, mine.axes(), dampener, mine.rcsLock(), mine.autopilot());
        return changed;
    }

    /** {@code computer} sets its RCS lock, taking the Helm (with no axis touched) if it was not its script already. True when what is saved changed. */
    boolean rcsLock(Computer computer, boolean rcsLock, long now) {
        Script mine = of(computer);
        boolean changed = arrive(now);
        script = new Script(computer, mine.axes(), mine.dampener(), rcsLock, mine.autopilot());
        return changed;
    }

    /**
     * {@code computer} gives the Helm a command, taking it (with no axis touched) if it was not its script already; the command takes the
     * place of any before it. It is kept only while the vessel can be flown ({@code canFly}); otherwise the script holds none.
     */
    Given give(Computer computer, Autopilot command, boolean canFly, long now) {
        Autopilot before = command();
        boolean own = owns(computer);
        Script mine = of(computer);
        boolean changed = arrive(now);
        script = new Script(computer, mine.axes(), mine.dampener(), mine.rcsLock(), canFly ? command : null);
        return new Given(before, own, canFly, changed);
    }

    /** The script's command ends and it keeps the Helm, with its axes and holds: the command it held, or null. */
    @Nullable
    Autopilot endCommand() {
        Autopilot ended = command();
        if (script != null) {
            script = new Script(script.computer(), script.axes(), script.dampener(), script.rcsLock(), null);
        }
        return ended;
    }

    /** Whether the script asks anything of the vessel: an axis touched or a command given. */
    boolean busy() {
        return script != null && (script.axes().isActive() || script.autopilot() != null);
    }

    /** The script asks nothing of the vessel any more, as it must when the vessel cannot be flown; its computer and holds stay. The command it held, or null. */
    @Nullable
    Autopilot idle() {
        Autopilot ended = command();
        if (script != null) {
            script = script.idle();
        }
        return ended;
    }

    /** The script lets go of the Helm. The command it held, or null. */
    @Nullable
    Autopilot release() {
        Autopilot ended = command();
        script = null;
        return ended;
    }

    /**
     * Whether the script has set nothing for longer than the dead man's switch allows ({@code timeout} ticks); never with the switch off
     * (0).
     */
    boolean timedOut(long now, int timeout) {
        return timeout > 0 && now - renewed > timeout;
    }

    /**
     * Whether the script is lost: its computer is gone ({@code askDue}, the tick the Helm asks, and {@link Computer#attached} says no: nothing
     * tells the Helm when it goes) or it stopped renewing. Never asks the computer when {@code askDue} is false.
     */
    boolean lost(long now, boolean askDue, int timeout) {
        return script != null && (askDue && !script.computer().attached() || timedOut(now, timeout));
    }

    /** The script is lost: its input is dropped, and the Helm holds the vessel or lets it coast, as it was set to. The command it held, or null. */
    @Nullable
    Autopilot lose() {
        Autopilot ended = command();
        script = null;
        lossHold = !coastOnLoss;
        return ended;
    }

    /** The game time the script last set anything. */
    long renewed() {
        return renewed;
    }

    // ---- the hold after a loss ----

    /** Whether the Helm holds its vessel because its script was lost. */
    boolean holdsAfterLoss() {
        return lossHold;
    }

    /** Ends the hold after a loss, if there is one: true if there was. */
    boolean endLossHold() {
        if (!lossHold) {
            return false;
        }
        lossHold = false;
        return true;
    }

    /** A pilot's hand ends the hold after a loss: from here the Helm is the pilot's. True when it ended one. */
    boolean pilotEndsLossHold(boolean pilotSits) {
        return pilotSits && endLossHold();
    }

    /** Whether a Helm that loses its script lets the vessel coast; false, the default, it holds it. */
    boolean coastsOnLoss() {
        return coastOnLoss;
    }

    /** What a Helm does when it loses its script. A Helm already holding after a loss follows the setting: told to coast, it lets go. True when it changed. */
    boolean setCoastOnLoss(boolean coast) {
        if (coastOnLoss == coast) {
            return false;
        }
        coastOnLoss = coast;
        lossHold &= !coast;
        return true;
    }

    /** Whether to save the Helm as holding: it holds after a loss, or a script flies it and a loss would hold it (a computer forgets its script over a restart). */
    boolean savesAsHolding() {
        return lossHold || (script != null && !coastOnLoss);
    }

    /** What was saved: the setting, and whether the Helm held. A Helm that coasts never holds. */
    void loadSaved(boolean coast, boolean holding) {
        coastOnLoss = coast;
        lossHold = holding && !coast;
    }

    // ---- the match ----

    /** The id of the vessel this Helm matches speed with, or null. */
    @Nullable
    UUID matched() {
        return matched;
    }

    /** Whether the Helm matches speed with a vessel. */
    boolean matching() {
        return matched != null;
    }

    /** Matches speed with {@code vessel}; null ends the match. */
    void match(@Nullable UUID vessel) {
        matched = vessel;
    }

    /** Ends the match. */
    void unmatch() {
        matched = null;
    }
}
