package com.voidreclaimer.client.debug;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.voidreclaimer.body.BodyTurning;
import com.voidreclaimer.client.input.ClientFlightRoll;
import com.voidreclaimer.debug.OrientationReadout;
import com.voidreclaimer.space.hold.Hold;
import com.voidreclaimer.space.hold.Holds;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Quaternionf;

/**
 * {@code /vrclient orientation}: the local player's view, body heading, holding frame, velocity and camera rotation as the last frame
 * had them ({@link OrientationReadout}; row n1207a-physics-tools). Client only, because the camera lives here; read only: it sends
 * nothing to the server and changes nothing.
 */
public final class OrientationProbe {
    private OrientationProbe() {}

    public static LiteralArgumentBuilder<CommandSourceStack> command() {
        return Commands.literal("orientation").executes(c -> {
            Minecraft mc = Minecraft.getInstance();
            LocalPlayer player = mc.player;
            if (player == null) {
                c.getSource().sendFailure(Component.literal("No player in a world."));
                return 0;
            }
            List<String> lines = OrientationReadout.lines(pose(player, mc.gameRenderer.getMainCamera()));
            for (int i = 0; i < lines.size(); i++) {
                String line = (i == 0 ? "" : "  ") + lines.get(i);
                c.getSource().sendSuccess(() -> Component.literal(line), false);
            }
            return lines.size();
        });
    }

    /** The frame as {@code debug held} names it: the world's own, or its ship's name, else its id. */
    private static String name(LocalPlayer player, java.util.UUID frame) {
        if (Holds.isWorld(frame)) {
            return "the world's own frame";
        }
        SubLevel ship = Holds.ship(player.level(), frame);
        return "ship " + (ship == null ? frame + " (not here)" : ship.getName() != null ? ship.getName() : frame.toString());
    }

    private static OrientationReadout.Pose pose(LocalPlayer player, Camera camera) {
        Hold hold = Holds.of(player);
        OrientationReadout.Frame frame = null;
        if (hold != null) {
            String name = name(player, hold.ship);
            Vec3 exact = hold.exactUp == null ? Vec3.atLowerCornerOf(hold.up.getNormal()) : hold.exactUp;
            frame = new OrientationReadout.Frame(name, hold.up.getSerializedName(), exact, Holds.worldUp(player), hold.velocity);
        }
        Quaternionf turn = camera.rotation();
        return new OrientationReadout.Pose(player.getYRot(), player.getXRot(), ClientFlightRoll.roll(player, 1f), BodyTurning.of(player),
                BodyTurning.turning(player), frame, player.getDeltaMovement(), new Quaterniond(turn.x, turn.y, turn.z, turn.w),
                new Vec3(camera.getLookVector()), new Vec3(camera.getUpVector()), camera.isDetached());
    }
}
