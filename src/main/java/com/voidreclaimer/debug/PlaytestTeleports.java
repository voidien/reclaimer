package com.voidreclaimer.debug;

import java.util.List;
import javax.annotation.Nullable;

/**
 * Why the server moved a player (record-teleports, 2026-12-11): the play-test recorder's {@code teleport} line names a cause read from the
 * stack of the teleport call ({@code mixin/PlaytestTeleportMixin}), so {@code tools/playtest_report.py} can tell a console {@code /tp} from a
 * lag snap. Pure: it reads class and method names (NeoForge runs on Mojang's names, so they hold in a real game too) and nothing else.
 */
public final class PlaytestTeleports {
    /** A command: vanilla's, ours, or anything brigadier ran. */
    public static final String COMMAND = "command";
    /** One of our debug scenes or tools ({@code com.voidreclaimer.debug}), by command or not. */
    public static final String DEBUG_SCENE = "debug_scene";
    /** A portal ({@code Entity.handlePortal}, or a class named for one, such as our ship portal's travel). */
    public static final String PORTAL = "portal";
    /** A respawn. */
    public static final String RESPAWN = "respawn";
    /** A hold placing the body ({@code space/hold}): a park, a set-down, a resume. */
    public static final String HOLD = "hold";
    /** Our own flight check pulling a stuck body out ({@code flight/ServerFlightHandler}): a correction, which the report does not excuse. */
    public static final String CORRECTION = "correction";
    /** Anything else. */
    public static final String OTHER = "other";

    /** One frame of the teleport call's stack: its class's full name and its method. */
    public record Frame(String className, String method) {}

    /** The cause and the innermost caller worth naming ({@code TeleportCommand.performTeleport}). */
    public record Cause(String cause, String site) {}

    private PlaytestTeleports() {}

    /**
     * The cause of a teleport whose stack is {@code frames}, innermost first; null for one that is no deliberate move: vanilla's own pull
     * back or a wait for the client's answer ({@code handleMovePlayer}, which the recorder writes as a {@code pullback}), and a join.
     */
    @Nullable
    public static Cause of(List<Frame> frames) {
        String cause = cause(frames);
        return cause == null ? null : new Cause(cause, site(frames));
    }

    /** No deliberate move: vanilla's pull back or a join. */
    private static final String NONE = "";

    /** The innermost frame that names a cause decides (a debug scene run by command is a scene, a command a scene runs a command). */
    @Nullable
    private static String cause(List<Frame> frames) {
        for (Frame frame : frames) {
            String cause = cause(frame);
            if (cause != null) {
                return cause.equals(NONE) ? null : cause;
            }
        }
        return OTHER;
    }

    /** The cause one frame names, {@link #NONE} for no deliberate move, or null for none. */
    @Nullable
    private static String cause(Frame frame) {
        String name = frame.className();
        String method = frame.method();
        if (name.startsWith("com.voidreclaimer.debug.") && !name.startsWith("com.voidreclaimer.debug.Playtest")) {
            return DEBUG_SCENE;
        }
        if (name.startsWith("net.minecraft.server.commands.") || name.startsWith("com.mojang.brigadier.") || name.startsWith("com.voidreclaimer.command.")) {
            return COMMAND;
        }
        if (name.equals("net.minecraft.server.players.PlayerList")) {
            return method.equals("respawn") ? RESPAWN : method.equals("placeNewPlayer") ? NONE : null;
        }
        if (name.equals("net.minecraft.server.network.ServerGamePacketListenerImpl")
                && (method.equals("handleMovePlayer") || method.equals("handleMoveVehicle") || method.equals("updateAwaitingTeleport"))) {
            return NONE;
        }
        if (name.startsWith("com.voidreclaimer.space.hold.")) {
            return HOLD;
        }
        if (name.equals("com.voidreclaimer.flight.ServerFlightHandler")) {
            return CORRECTION;
        }
        if (method.equals("handlePortal") || name.contains("Portal")) {
            return PORTAL;
        }
        return null;
    }

    /**
     * The innermost frame that is not the teleport's own plumbing (the connection, the player, an entity's move, the recorder, Java) nor a
     * method a mixin added (another mod's wrapper of the call, such as {@code mixinextras$bridge$teleportTo$22}).
     */
    private static String site(List<Frame> frames) {
        for (Frame frame : frames) {
            String name = frame.className();
            if (name.startsWith("java.") || name.startsWith("jdk.") || name.startsWith("com.voidreclaimer.mixin.")
                    || name.startsWith("com.voidreclaimer.debug.Playtest") || name.equals("net.minecraft.server.network.ServerGamePacketListenerImpl")
                    || name.equals("net.minecraft.server.level.ServerPlayer") || name.startsWith("net.minecraft.world.entity.")
                    || mixinMethod(frame.method())) {
                continue;
            }
            int dot = name.lastIndexOf('.');
            return name.substring(dot + 1) + "." + frame.method();
        }
        return "";
    }

    /** A method a mixin added to its target: its name holds a {@code $}, as a lambda's does not start with. */
    private static boolean mixinMethod(String method) {
        return method.indexOf('$') >= 0 && !method.startsWith("lambda$");
    }
}
