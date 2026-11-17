package com.voidreclaimer.api.event;

import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.Event;

/**
 * A command a script gave a Helm's autopilot has ended, on the game bus and the server side, whatever ended it: {@link #getReason}
 * says what. The Helm has dropped the command by the time this is told. After the command's own end ({@link #OUT_OF_RANGE},
 * {@link #REFUSED}, {@link #NOT_READY}), {@link #CLEARED} by {@code clearAutopilot} and {@link #PILOT} its script still has the Helm, with its axes and
 * its holds; after {@link #SCRIPT_LOST} the Helm has no script, and after {@link #REPLACED} it has the script that took the
 * command's place, with its new command if it gave one and that was kept (none while a pilot sits).
 *
 * <p>Every end is told once. Not an end: a command of the same name given again by the same computer (a script renews
 * {@code faceDirection} or {@code holdPosition} that way, with new numbers or the old), which goes on as one command.
 *
 * <p>Not told: a command that goes with its Helm, the block broken, its chunk unloaded, the server stopped, or the vessel taken
 * apart or split by something other than a clamp (its Helm is then made anew, with no script). Nothing is left there to tell of it.
 *
 * <p>Posted from the Helm's own tick for the command's own end, {@link #SCRIPT_LOST} and, as a rule, {@link #PILOT}; from a
 * computer's call for {@link #CLEARED} and {@link #REPLACED} (and for {@link #PILOT}, when the script gives another command while
 * a pilot sits, before the Helm has ticked); and as the clamp takes the vessel (inside {@code ShipDockedEvent}) for
 * {@link #DOCKED}. Told only, nothing to change.
 */
public class HelmAutopilotEndedEvent extends Event {
    /** A reason: the vessel the command kept pace with is too far off or gone, or the Docking Clamp it flew in to is out of range, gone or took another vessel. */
    public static final String OUT_OF_RANGE = "out_of_range";
    /**
     * A reason: a Docking Clamp took the vessel, the one {@code approachDock} flew in to or, under any other command
     * ({@link #getCommand} says which), whichever clamp did. The vessel is then no more, its blocks the station's:
     * {@link #getHelm} is where the Helm stood in the vessel's plot, and {@link #getShip} the vessel's id that was.
     */
    public static final String DOCKED = "docked";
    /** A reason: the Docking Clamp {@code approachDock} flew in to turned the vessel away for good: a cell it would land in is taken. Not lined up is not this: the command lines up again. */
    public static final String REFUSED = "refused";
    /**
     * A reason: {@code approachDock} waited off its Docking Clamp for 30 seconds on end and the clamp would not take the vessel
     * all that time: it has no redstone signal, its face is blocked, or the vessel cannot line up. The script still has the Helm.
     */
    public static final String NOT_READY = "not_ready";
    /**
     * A reason: the script ended the command itself, with {@code clearAutopilot}, by letting go of the Helm ({@code clearInput}), or,
     * for {@code matchVelocity}, by ending the match it kept pace with ({@code clearMatchedVessel}, a {@code matchNearestVessel} that
     * found none; any computer at the Helm can end the match).
     */
    public static final String CLEARED = "cleared";
    /**
     * A reason: something else took the command's place: a command of another name from the same computer, or another computer
     * taking the Helm, with a command or without. Told once the new script or command stands at the Helm.
     */
    public static final String REPLACED = "replaced";
    /** A reason: a player took the Helm's chair. The script keeps the Helm and its holds, its axes and its command dropped. */
    public static final String PILOT = "pilot";
    /** A reason: the Helm lost its script: its computer was shut down, moved, broken or cut off, or set nothing for longer than the dead man's switch allows. */
    public static final String SCRIPT_LOST = "script_lost";

    private final ServerLevel level;
    private final BlockPos helm;
    @Nullable
    private final UUID ship;
    private final String command;
    private final String reason;
    @Nullable
    private final BlockPos movedTo;
    private final long serial;
    private final boolean byScript;

    public HelmAutopilotEndedEvent(ServerLevel level, BlockPos helm, @Nullable UUID ship, String command, String reason) {
        this(level, helm, ship, command, reason, null);
    }

    /** An end that moved the Helm: {@code movedTo} is its block now ({@link #getMovedTo}). */
    public HelmAutopilotEndedEvent(ServerLevel level, BlockPos helm, @Nullable UUID ship, String command, String reason, @Nullable BlockPos movedTo) {
        this(level, helm, ship, command, reason, movedTo, 0, CLEARED.equals(reason));
    }

    /**
     * An end with its command's number and whether the script caused it ({@link #getSerial}, {@link #isByScript}); the shorter forms say
     * 0 (not numbered) and that a {@link #CLEARED} end is the script's.
     */
    public HelmAutopilotEndedEvent(ServerLevel level, BlockPos helm, @Nullable UUID ship, String command, String reason, @Nullable BlockPos movedTo,
            long serial, boolean byScript) {
        this.serial = serial;
        this.byScript = byScript;
        this.movedTo = movedTo == null ? null : movedTo.immutable();
        this.level = level;
        this.helm = helm.immutable();
        this.ship = ship;
        this.command = command;
        this.reason = reason;
    }

    public ServerLevel getLevel() {
        return level;
    }

    /** The Helm's block: in its ship's plot when it is built into one. */
    public BlockPos getHelm() {
        return helm;
    }

    /**
     * Where the Helm is now, when the end moved it: after {@link #DOCKED}, its block in the station's plot, where the vessel's
     * blocks went ({@link #getHelm} is then where it was, in the vessel's plot, which is empty by now). Null for every other end,
     * and for a dock that did not say where the blocks went.
     */
    @Nullable
    public BlockPos getMovedTo() {
        return movedTo;
    }

    /** The ship the Helm is built into, by Sable's id for it; null for a Helm on no ship, which keeps a command and flies nothing. */
    @Nullable
    public UUID getShip() {
        return ship;
    }

    /** The command that ended, by the name of the Lua function that gives it: {@code "matchVelocity"}, {@code "approachDock"}, {@code "holdPosition"} and so on. */
    public String getCommand() {
        return command;
    }

    /**
     * How it ended, a word: {@link #OUT_OF_RANGE}, {@link #DOCKED}, {@link #REFUSED}, {@link #NOT_READY}, {@link #CLEARED}, {@link #REPLACED},
     * {@link #PILOT} or {@link #SCRIPT_LOST}. More may come: a listener treats a word it does not know as an end like any other.
     */
    public String getReason() {
        return reason;
    }

    /**
     * The number the ended command had at its Helm: each new command a script gives takes the next number, and a command given again by the
     * same computer under the same name (a renewal) keeps its own. Told to a script, it tells this command's end from an older one's. 0 for
     * an end that was not numbered. Not saved: the numbers start again with a Helm that loads.
     */
    public long getSerial() {
        return serial;
    }

    /**
     * Whether the Helm's own script caused this end: it ended its command ({@link #CLEARED}) or gave another that took its place, as against
     * the world's doing ({@link #OUT_OF_RANGE}, {@link #DOCKED}, {@link #PILOT}, {@link #SCRIPT_LOST}...) or another computer's
     * ({@link #REPLACED} by a computer that is not the script).
     */
    public boolean isByScript() {
        return byScript;
    }
}
