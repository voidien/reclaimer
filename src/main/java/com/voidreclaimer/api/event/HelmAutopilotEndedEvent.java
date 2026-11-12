package com.voidreclaimer.api.event;

import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.Event;

/**
 * A command a script gave a Helm's autopilot has come to its own end, on the game bus and the server side: the vessel it kept pace with
 * went out of range, say. The Helm has dropped the command; its script still has the Helm, with its axes and its holds.
 *
 * <p>Not told: a command the script ended or replaced itself, and one that went with a pilot taking the seat, a clamp taking the
 * vessel, or the script's loss. Those are not the command's own end.
 *
 * <p>Posted from the Helm's own tick. Told only, nothing to change.
 */
public class HelmAutopilotEndedEvent extends Event {
    /** A reason: the vessel the command kept pace with is too far off, or gone. */
    public static final String OUT_OF_RANGE = "out_of_range";

    private final ServerLevel level;
    private final BlockPos helm;
    @Nullable
    private final UUID ship;
    private final String command;
    private final String reason;

    public HelmAutopilotEndedEvent(ServerLevel level, BlockPos helm, @Nullable UUID ship, String command, String reason) {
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

    /** The ship the Helm is built into, by Sable's id for it. Never null today: only a Helm on a ship flies. */
    @Nullable
    public UUID getShip() {
        return ship;
    }

    /** The command that ended, by the name of the Lua function that gives it: {@code "matchVelocity"}. */
    public String getCommand() {
        return command;
    }

    /** How it ended, a word: {@link #OUT_OF_RANGE}. More may come with more commands. */
    public String getReason() {
        return reason;
    }
}
