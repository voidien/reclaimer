package com.voidreclaimer.debug;

import com.voidreclaimer.marks.PlayerWaypoints;
import com.voidreclaimer.marks.Waypoint;
import com.voidreclaimer.marks.Waypoints;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.ship.jump.JumpMarks;
import com.voidreclaimer.ship.jump.JumpPlaces;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * {@code debug waypoints [player]} (the {@code gps-marks} PR): a player's waypoints as the server holds them, each with its point, how far
 * it is, its colour, whether the HUD shows it and who made it; the ones that can't be read, and the Jump Drive's old marks still waiting to
 * join, counted. The list alone is read-only: it converts nothing and saves nothing. {@code add} and {@code remove} change it as the
 * waypoint payload does, at the player's own spot ("Mark here"'s point) and shown on the HUD.
 */
public final class WaypointsReadout {
    private WaypointsReadout() {}

    /** Runs it for {@code player}, saying each line to {@code source}. Returns the number of waypoints. */
    public static int command(CommandSourceStack source, ServerPlayer player) {
        lines(player).forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
        return player.getData(ModAttachments.HUD_MARKS).waypoints().size();
    }

    /** The readout's lines: a header, then one line a waypoint, numbered from 1 in the saved order. */
    public static List<String> lines(ServerPlayer player) {
        Waypoints waypoints = player.getData(ModAttachments.HUD_MARKS).waypoints();
        JumpPlaces places = player.getData(ModAttachments.JUMP_PLACES);
        String name = player.getGameProfile().getName();
        List<String> lines = new ArrayList<>();
        String extra = (waypoints.unread().isEmpty() ? "" : ", " + waypoints.unread().size() + " that can't be read (kept as saved)")
                + (places.hasOldMarks() ? ", " + (places.oldMarks().size() + places.unreadOldMarks().size()) + " old jump marks waiting to join" : "");
        lines.add(name + "'s waypoints: " + waypoints.size() + " of " + PlayerWaypoints.most() + extra);
        for (int i = 0; i < waypoints.size(); i++) {
            Waypoint waypoint = waypoints.list().get(i);
            String where = String.format(Locale.ROOT, "%.0f %.0f %.0f", waypoint.at().x, waypoint.at().y, waypoint.at().z)
                    + (player.level().dimension().equals(waypoint.dimension())
                    ? String.format(Locale.ROOT, ", %.0f blocks off", player.position().distanceTo(waypoint.at()))
                    : " in " + waypoint.dimension().location());
            lines.add(String.format(Locale.ROOT, "  %d. %s: %s, #%06X, %s, by %s", i + 1, waypoint.name(), where, waypoint.colour(),
                    waypoint.shown() ? "shown" : "hidden", waypoint.source()));
        }
        return lines;
    }

    /** {@code debug waypoints <player> add <name>}: a waypoint at the player's "Mark here" point, shown, in the default colour. */
    public static int add(CommandSourceStack source, ServerPlayer player, String name) {
        Waypoint waypoint = new Waypoint(name, player.level().dimension(), JumpMarks.here(player), Waypoint.DEFAULT_COLOUR, true, Waypoint.PLAYER);
        Waypoints.Change change = PlayerWaypoints.put(player, waypoint);
        if (!change.done()) {
            source.sendFailure(Component.literal("Refused (" + change.result().name().toLowerCase(Locale.ROOT) + "): "
                    + player.getScoreboardName() + " has " + change.after().size() + " of " + PlayerWaypoints.most() + " waypoints"));
            return 0;
        }
        source.sendSuccess(() -> Component.literal(String.format(Locale.ROOT, "Waypoint %s at %.1f %.1f %.1f in %s", waypoint.name(),
                waypoint.at().x, waypoint.at().y, waypoint.at().z, waypoint.dimension().location())), false);
        return 1;
    }

    /** {@code debug waypoints <player> remove <name>}. */
    public static int remove(CommandSourceStack source, ServerPlayer player, String name) {
        if (!PlayerWaypoints.remove(player, name).done()) {
            source.sendFailure(Component.literal(player.getScoreboardName() + " has no waypoint " + name));
            return 0;
        }
        source.sendSuccess(() -> Component.literal("Took the waypoint " + name + " off"), false);
        return 1;
    }
}
