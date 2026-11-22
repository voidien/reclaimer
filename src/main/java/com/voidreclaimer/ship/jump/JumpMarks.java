package com.voidreclaimer.ship.jump;

import com.voidreclaimer.Config;
import com.voidreclaimer.blackhole.BlackHoleShips;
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
 * vessel the player is aboard (seated at its Helm or on it, standing on it, or held in its frame), or else the player's own spot.
 */
public final class JumpMarks {
    private JumpMarks() {}

    public static JumpPlaces of(ServerPlayer player) {
        return player.getData(ModAttachments.JUMP_PLACES);
    }

    /**
     * Marks where {@code player} is as {@code name} (kept clean, {@link JumpPlaces#cleanName}): a mark of that name moves here. Empty when
     * the player already has {@code jump.mostMarks} other marks, or the name is empty once clean, and nothing changes.
     */
    public static Optional<JumpPlaces.Mark> mark(ServerPlayer player, String name) {
        return markAt(player, name, player.level().dimension(), here(player));
    }

    /**
     * Marks {@code at} in {@code dimension} as {@code name} for {@code player}, wherever they are ({@code debug jumpmarkat}): the same rules as
     * {@link #mark}, and a dimension no level has now is kept as named, as a mark saved with a mod's dimension is when the mod is gone.
     */
    public static Optional<JumpPlaces.Mark> markAt(ServerPlayer player, String name, ResourceKey<Level> dimension, Vec3 at) {
        JumpPlaces.Mark mark = new JumpPlaces.Mark(name, dimension, at);
        Optional<JumpPlaces> next = of(player).withMark(mark, Config.JUMP_MOST_MARKS.get());
        next.ifPresent(places -> player.setData(ModAttachments.JUMP_PLACES, places));
        return next.map(places -> mark);
    }

    /** Empties {@code player}'s list ({@link JumpPlaces#cleared}); the list as it was, for a count. */
    public static JumpPlaces clear(ServerPlayer player) {
        JumpPlaces before = of(player);
        player.setData(ModAttachments.JUMP_PLACES, before.cleared());
        return before;
    }

    /** Takes the mark named {@code name} off; whether there was one. */
    public static boolean unmark(ServerPlayer player, String name) {
        JumpPlaces before = of(player);
        JumpPlaces after = before.withoutMark(name);
        if (after == before) {
            return false;
        }
        player.setData(ModAttachments.JUMP_PLACES, after);
        return true;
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
