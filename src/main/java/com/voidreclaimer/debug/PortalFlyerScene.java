package com.voidreclaimer.debug;

import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyTurning;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.registry.ModAttachments;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.Pose3d;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * The test scene {@code portal_flyer} (idea n1202c-scene-portal-flyer, known issue flyer-roll-crossing): the {@code portal} scene's lit
 * portal and ship ({@link PortalScene#litWithShip}), the ship pitched {@link #TILT} degrees bow down, and the player in a Mech-class body on
 * thrusters over its stern corner, its flight roll {@link #ROLL} degrees, so a flyer's crossing aboard a tilted ship can be seen in one
 * look. The scene sets the server's side of the flyer (its body, thrusters on, the dampener off, the roll the server heard); the client's
 * own roll is set with {@code /vrclient flyroll}. As the ship starts to drift the flyer is given the ship's speed, so with the dampener off it
 * drifts over the deck as the ship does. Whether it then crosses as the ship's crew is the game's call: {@code debug portal why} says.
 */
public final class PortalFlyerScene {
    /** Every ship of this scene's name starts with this: not {@link PortalScene#PREFIX}, so neither scene takes the other's ship away. */
    public static final String PREFIX = "Flyer portal ";
    public static final String NAME = PREFIX + "ship";
    /** The ship's pitch, bow down, in degrees. */
    public static final double TILT = 20.0;
    /** The flyer's flight roll, in degrees. */
    public static final float ROLL = 30f;
    /** The client command that rolls your own view as the scene rolls the flyer; its chat line runs it on a click. */
    public static final String FLYROLL = "/vrclient flyroll " + (int) ROLL;
    /** How far over the deck's top the flyer's feet start, along the deck's up, in blocks: clear of the tilted stone. */
    static final double OVER_DECK = 0.3;
    /** The key of the flyer's push as the ship starts to drift (the drift's own is this class). */
    private static final String PUSH_KEY = "portal_flyer push";

    /** What was built, where to stand and what to tell the player. */
    public record Built(TestScenes.View view, List<String> lines) {}

    private PortalFlyerScene() {}

    /** Builds the scene with the portal's lower west inside corner at {@code origin}; {@code player} (null in a test of the ship alone) is made the flyer. */
    public static Built build(ServerLevel level, BlockPos origin, @Nullable ServerPlayer player) {
        remove(level);
        ServerSubLevel ship = PortalScene.litWithShip(level, origin, NAME, PortalFlyerScene.class);
        BlockPos middle = PortalScene.deckMiddle(origin);
        // The stern's east corner on top of the deck, in the ship's own frame, taken while the ship is still level: then pitched with it.
        Pose3d level0 = new Pose3d(ship.logicalPose());
        Vec3 corner = level0.transformPositionInverse(Vec3.atBottomCenterOf(middle.offset(1, 1, -1)));
        Quaterniond tilt = new Quaterniond().rotateX(Math.toRadians(TILT));
        var at = level0.position();
        RigidBodyHandle.of(ship).teleport(new Vector3d(at.x(), at.y(), at.z()), tilt);
        Pose3d tilted = new Pose3d(level0);
        tilted.orientation().set(tilt);
        Vec3 up = tilted.transformNormal(new Vec3(0, 1, 0));
        Vec3 feet = tilted.transformPosition(corner).add(up.scale(OVER_DECK));
        // Looking south along the pitched deck, at the portal.
        TestScenes.View view = new TestScenes.View(feet, 0f, (float) TILT);
        List<String> lines = new ArrayList<>();
        if (player == null) {
            lines.add("No player: no flyer.");
            return new Built(view, lines);
        }
        lines.addAll(makeFlyer(player, view));
        long builtAt = level.getGameTime();
        SceneArrival.whenLoaded(PUSH_KEY, () -> level.getGameTime() - builtAt >= PortalScene.START_TICKS, () -> {
            if (!player.hasDisconnected() && !ship.isRemoved()) {
                // The ship's own speed, south: drifting with it, the flyer stays over the deck as it goes.
                player.setDeltaMovement(0, 0, PortalScene.SPEED / 20.0);
                player.hurtMarked = true;
            }
        }, () -> { });
        lines.add("The ship is pitched " + (int) TILT + "° bow down and drifts into the portal " + PortalScene.START_TICKS / 20
                + " s after this; you get its speed then. Roll your own view: " + FLYROLL + ". Who would cross with it: /void_reclaimer debug portal why.");
        return new Built(view, lines);
    }

    /**
     * A line of the scene's chat as a component: the {@link #FLYROLL} in it, if any, is a link that runs it on a click (a client command:
     * NeoForge sends a clicked command through {@code ClientCommandHandler} first), so a portal crossing's look can be scripted end to end
     * (n1218h-idea-pflyer-click, the owner's Build it of 2026-12-18). The text reads the same.
     */
    public static Component chat(String line) {
        int at = line.indexOf(FLYROLL);
        if (at < 0) {
            return Component.literal(line);
        }
        return Component.literal(line.substring(0, at))
                .append(Component.literal(FLYROLL).withStyle(style -> style.withColor(ChatFormatting.AQUA).withUnderlined(true)
                        .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, FLYROLL))))
                .append(line.substring(at + FLYROLL.length()));
    }

    /** Makes {@code player} the flyer: a Mech-class body, thrusters on, the dampener off, rolled {@link #ROLL} as the server hears it. */
    static List<String> makeFlyer(ServerPlayer player, TestScenes.View view) {
        List<String> lines = new ArrayList<>();
        if (!BuiltinBodies.MECH_SIZE.equals(Bodies.view(player).chassis().sizeClass())) {
            Bodies.store(player, Bodies.preset(BuiltinBodies.MECH));
            lines.add("Your body is now a basic Mech (body preset @s mech): the scene needs a Mech-class flyer.");
        }
        var settings = player.getData(ModAttachments.FLIGHT_SETTINGS).withThrustersOff(false).withDampener(false);
        if (player.isCreative()) {
            settings = settings.withCreativeThrusters(true);
        }
        player.setData(ModAttachments.FLIGHT_SETTINGS, settings);
        lines.add("Thrusters on, inertial dampener off" + (player.isCreative() ? ", creative thrusters on" : "") + " (your flight settings).");
        player.setYRot(view.yaw());
        player.setXRot(view.pitch());
        player.setData(ModAttachments.FLIGHT_ROLL, ROLL);
        // What the flying client's heading payload would have told the server of a view rolled so.
        BodyTurning.heard(player, false, view.yaw(), view.pitch(), ROLL);
        return lines;
    }

    /** Takes the scene's old ships away. */
    static void remove(ServerLevel level) {
        SubLevelContainer container = SubLevelContainer.getContainer(level);
        for (ServerSubLevel ship : ships(level)) {
            container.removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
        }
    }

    /** The ships the scene built that are still in {@code level}. */
    public static List<ServerSubLevel> ships(ServerLevel level) {
        return SubLevelContainer.getContainer(level).getAllSubLevels().stream()
                .filter(ship -> ship instanceof ServerSubLevel && !ship.isRemoved() && ship.getName() != null && ship.getName().startsWith(PREFIX))
                .map(ship -> (ServerSubLevel) ship).toList();
    }
}
