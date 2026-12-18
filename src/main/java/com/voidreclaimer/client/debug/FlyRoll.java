package com.voidreclaimer.client.debug;

import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.voidreclaimer.flight.ThrusterFlight;
import com.voidreclaimer.registry.ModAttachments;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/**
 * {@code /vrclient flyroll <degrees>}: sets the local flyer's flight roll without the roll keys (idea n1202c-scene-portal-flyer), so the
 * {@code portal_flyer} scene's flyer is rolled exactly; the roll is the client's own ({@code flight_roll}, unsynced), which a server command
 * cannot set. Only while the body keeps its own attitude (on thrusters, or adrift): anywhere else the roll is let go at once anyway. The
 * client tells the server its roll as it does after the roll keys.
 */
public final class FlyRoll {
    private FlyRoll() {}

    public static LiteralArgumentBuilder<CommandSourceStack> command() {
        return Commands.literal("flyroll").then(Commands.argument("degrees", FloatArgumentType.floatArg(-180f, 180f))
                .executes(ctx -> set(ctx.getSource(), FloatArgumentType.getFloat(ctx, "degrees"))));
    }

    private static int set(CommandSourceStack source, float degrees) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || !ThrusterFlight.keepsAttitude(player)) {
            source.sendFailure(Component.literal("Not flying on thrusters or adrift: a view held, seated or in gravity has no roll of its own"));
            return 0;
        }
        float roll = Mth.wrapDegrees(degrees);
        player.setData(ModAttachments.FLIGHT_ROLL, roll);
        source.sendSuccess(() -> Component.literal("Flight roll set to " + roll + "°"), false);
        return 1;
    }
}
