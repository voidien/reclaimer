package com.voidreclaimer.ship.jump;

import com.voidreclaimer.blackhole.BlackHoleShips;
import com.voidreclaimer.marks.PlayerWaypoints;
import com.voidreclaimer.marks.Waypoint;
import com.voidreclaimer.marks.Waypoints;
import com.voidreclaimer.registry.ModAttachments;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3dc;

/**
 * A player's jump places on the server (jump drive PR 2b): the saved {@link JumpPlaces}, and "Mark here", which marks the middle of the
 * vessel the player is aboard (seated at its Helm or on it, standing on it, or held in its frame), or else the player's own spot. Since
 * 2026-12-14 a mark is one of the player's waypoints ({@link PlayerWaypoints}): the jump list shows every waypoint as a mark.
 */
public final class JumpMarks {
    private JumpMarks() {}

    /** The places {@code player}'s jump drives know by themselves; their marks are their waypoints ({@link PlayerWaypoints#of}). */
    public static JumpPlaces of(ServerPlayer player) {
        PlayerWaypoints.convert(player);
        return player.getData(ModAttachments.JUMP_PLACES);
    }

    /**
     * Marks where {@code player} is as {@code name} (kept clean, {@link JumpPlaces#cleanName}): a waypoint of that name moves here,
     * keeping its colour and whether the HUD shows it, and becomes the player's own (one a program made is theirs from then on, a jump place). Empty when the player already has {@code jump.mostMarks} other waypoints, or the
     * name is empty once clean, and nothing changes.
     */
    public static Optional<Waypoint> mark(ServerPlayer player, String name) {
        return markAt(player, name, player.level().dimension(), here(player));
    }

    /**
     * Marks {@code at} in {@code dimension} as {@code name} for {@code player}, wherever they are ({@code debug jumpmarkat}): the same rules as
     * {@link #mark}, and a dimension no level has now is kept as named, as a mark saved with a mod's dimension is when the mod is gone.
     */
    public static Optional<Waypoint> markAt(ServerPlayer player, String name, ResourceKey<Level> dimension, Vec3 at) {
        Waypoint mark = PlayerWaypoints.of(player).named(name).map(old -> new Waypoint(name, dimension, at, old.colour(), old.shown(), Waypoint.PLAYER)).orElseGet(() -> Waypoint.mark(name, dimension, at));
        return PlayerWaypoints.put(player, mark).done() ? Optional.of(mark) : Optional.empty();
    }

    /**
     * Empties {@code player}'s list: their waypoints and the places they know ({@code debug jumpplaces clear}); a waypoint that cannot be
     * read is kept as saved. The waypoints and places as they were, for a count.
     */
    public static Cleared clear(ServerPlayer player) {
        JumpPlaces before = of(player);
        Waypoints waypoints = PlayerWaypoints.clear(player);
        player.setData(ModAttachments.JUMP_PLACES, before.cleared());
        return new Cleared(waypoints, before);
    }

    /** What {@link #clear} took: the waypoints and the known places. */
    public record Cleared(Waypoints waypoints, JumpPlaces places) {}

    /** Takes the waypoint named {@code name} off; whether there was one. */
    public static boolean unmark(ServerPlayer player, String name) {
        return PlayerWaypoints.remove(player, name).done();
    }

    /** Where a mark made now goes: the middle of the vessel {@code player} is aboard, or the player's own spot. */
    public static Vec3 here(ServerPlayer player) {
        ServerSubLevel vessel = aboard(player);
        if (vessel == null) {
            return player.position();
        }
        Vector3dc middle = vessel.logicalPose().position();
        return new Vec3(middle.x(), middle.y(), middle.z());
    }

    /**
     * The vessel {@code player} is aboard, as the rest of the game counts it ({@link BlackHoleShips#vesselOf}): the one whose Helm they sit
     * at, the one they stand on or ride a seat on, or the one whose frame holds them; null when they are aboard none.
     */
    @Nullable
    static ServerSubLevel aboard(ServerPlayer player) {
        return BlackHoleShips.vesselOf(player) instanceof ServerSubLevel ship && !ship.isRemoved() ? ship : null;
    }
}
