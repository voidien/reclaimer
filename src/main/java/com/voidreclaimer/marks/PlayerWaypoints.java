package com.voidreclaimer.marks;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.ship.jump.JumpPlaces;
import com.voidreclaimer.network.WaypointPayload;
import com.voidreclaimer.ship.jump.JumpMarks;
import java.util.function.Function;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * A player's waypoints on the server (`docs/design/ui.md`, "HUD Link"; the {@code gps-marks} PR): saved in the {@code hud_marks}
 * attachment ({@link HudMarks#waypoints}), kept on death and synced to the player alone. Every change goes through here, at most
 * {@code jump.mostMarks} of them (the owner's answer of 2026-12-14: the Jump Drive's cap, reused).
 *
 * <p>The Jump Drive's marks from a save before the one list ({@link JumpPlaces#oldMarks}) join the waypoints the first time anything here
 * reads them, and as the player logs in, so the client is sent them at once: every one kept, a clash of names taking "name (2)", and their
 * old place is emptied in the same step, so they join once ({@link Waypoints#joined}).
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class PlayerWaypoints {
    private PlayerWaypoints() {}

    /** {@code player}'s waypoints, the old jump marks joined first if any still wait. */
    public static Waypoints of(ServerPlayer player) {
        convert(player);
        return player.getData(ModAttachments.HUD_MARKS).waypoints();
    }

    /** The most waypoints a player keeps: {@code jump.mostMarks}. */
    public static int most() {
        return Config.JUMP_MOST_MARKS.get();
    }

    /** Adds {@code waypoint}, or puts it in place of the one with its name ({@link Waypoints#put}): refused past {@link #most}. */
    public static Waypoints.Change put(ServerPlayer player, Waypoint waypoint) {
        return change(player, waypoints -> waypoints.put(waypoint, most()));
    }

    public static Waypoints.Change rename(ServerPlayer player, String from, String to) {
        return change(player, waypoints -> waypoints.renamed(from, to));
    }

    public static Waypoints.Change recolour(ServerPlayer player, String name, int colour) {
        return change(player, waypoints -> waypoints.changed(name, waypoint -> waypoint.coloured(colour)));
    }

    public static Waypoints.Change show(ServerPlayer player, String name, boolean shown) {
        return change(player, waypoints -> waypoints.changed(name, waypoint -> waypoint.showing(shown)));
    }

    public static Waypoints.Change remove(ServerPlayer player, String name) {
        return change(player, waypoints -> waypoints.without(name));
    }

    /** Empties the list the player sees; a waypoint that cannot be read stays as saved. The list as it was, for a count. */
    public static Waypoints clear(ServerPlayer player) {
        Waypoints before = of(player);
        save(player, before.cleared());
        return before;
    }

    /**
     * Makes the change {@code payload} asks for {@code player}, checked here: a name empty once clean, a second waypoint of one name, one
     * past {@link #most}, a point the client names (an add at a point) not finite or farther than {@link #reach} from the player's eyes, and a waypoint not there are each
     * refused and change nothing. What came of it, for the action bar.
     */
    public static Component edit(ServerPlayer player, WaypointPayload payload) {
        String name = Waypoint.cleanName(payload.name());
        Waypoints.Change change;
        String done;
        switch (payload.action()) {
            case ADD_HERE, ADD_AT -> {
                // Here is the server's own point (a long vessel's middle may be far from the body, as the jump list's Mark here allows);
                // only a point the client names is held to the reach.
                boolean here = payload.action() == WaypointPayload.Action.ADD_HERE;
                Vec3 at = here ? JumpMarks.here(player) : payload.point().orElse(null);
                if (!here && (at == null || !Double.isFinite(at.x) || !Double.isFinite(at.y) || !Double.isFinite(at.z)
                        || at.distanceTo(player.getEyePosition()) > reach(player))) {
                    return Component.translatable("message.void_reclaimer.waypoint.too_far");
                }
                change = put(player, new Waypoint(name, player.level().dimension(), at, payload.colour(), payload.shown(), Waypoint.PLAYER));
                done = "added";
            }
            case RENAME -> {
                change = rename(player, name, payload.text());
                done = "renamed";
            }
            case RECOLOUR -> {
                change = recolour(player, name, payload.colour());
                done = "recoloured";
            }
            case SHOW -> {
                change = show(player, name, payload.shown());
                done = payload.shown() ? "shown" : "hidden";
            }
            case REMOVE -> {
                change = remove(player, name);
                done = "removed";
            }
            default -> throw new IllegalStateException("unknown waypoint action " + payload.action());
        }
        return switch (change.result()) {
            case DONE -> Component.translatable("message.void_reclaimer.waypoint." + done, name, Waypoint.cleanName(payload.text()));
            case NONE_NAMED -> Component.translatable("message.void_reclaimer.waypoint.none_named", name);
            case UNNAMED -> Component.translatable("message.void_reclaimer.waypoint.unnamed");
            case NAME_TAKEN -> Component.translatable("message.void_reclaimer.waypoint.name_taken", Waypoint.cleanName(payload.text()));
            case FULL -> Component.translatable("message.void_reclaimer.waypoint.full", most());
        };
    }

    /**
     * How far from the player's eyes a waypoint at a point may be made, in blocks: the server's view distance, as a player can look at
     * nothing farther. At least 64.
     */
    public static double reach(ServerPlayer player) {
        return Math.max(64.0, player.server.getPlayerList().getViewDistance() * 16.0);
    }

    private static Waypoints.Change change(ServerPlayer player, Function<Waypoints, Waypoints.Change> how) {
        Waypoints.Change change = how.apply(of(player));
        if (change.done()) {
            save(player, change.after());
        }
        return change;
    }

    private static void save(ServerPlayer player, Waypoints waypoints) {
        HudMarks marks = player.getData(ModAttachments.HUD_MARKS);
        if (!marks.waypoints().equals(waypoints)) {
            player.setData(ModAttachments.HUD_MARKS, marks.withWaypoints(waypoints));
        }
    }

    /**
     * Moves {@code player}'s old jump marks, if any wait, to the end of their waypoints, and empties their old place in the same step.
     * Whether any moved.
     */
    public static boolean convert(ServerPlayer player) {
        JumpPlaces places = player.getData(ModAttachments.JUMP_PLACES);
        if (!places.hasOldMarks()) {
            return false;
        }
        HudMarks marks = player.getData(ModAttachments.HUD_MARKS);
        player.setData(ModAttachments.HUD_MARKS, marks.withWaypoints(marks.waypoints().joined(places.oldMarks(), places.unreadOldMarks())));
        player.setData(ModAttachments.JUMP_PLACES, places.withoutOldMarks());
        VoidReclaimer.LOGGER.info("{}'s {} jump marks joined their waypoints ({} that cannot be read kept as saved)", player.getScoreboardName(),
                places.oldMarks().size(), places.unreadOldMarks().size());
        return true;
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            convert(player);
        }
    }
}
