package com.voidreclaimer.client.debug;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.voidreclaimer.space.hold.HoldReadout;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

/**
 * {@code /vrclient held} (row n1201d-vrclient-held): the client's own copy of the local player's hold (its frame, face, feet, speed and
 * standing, as {@code debug held} words the server's, {@link HoldReadout}), then {@code debug held} itself asked of the server, so the two
 * copies stand one under the other and a disagreement shows at once. Read only: the client's copy is read as it is, and the server's is
 * asked as the player would type it, only when the player may run it.
 */
public final class HeldProbe {
    private HeldProbe() {}

    /** What heads the client's lines, so they are told apart from the server's that follow. */
    public static final String CLIENT = "Client's copy: ";

    public static LiteralArgumentBuilder<CommandSourceStack> command() {
        return Commands.literal("held").executes(c -> {
            LocalPlayer player = Minecraft.getInstance().player;
            if (player == null) {
                c.getSource().sendFailure(Component.literal("No player in a world."));
                return 0;
            }
            List<String> lines = HoldReadout.lines(player);
            for (int i = 0; i < lines.size(); i++) {
                String line = (i == 0 ? CLIENT : "") + lines.get(i);
                c.getSource().sendSuccess(() -> Component.literal(line), false);
            }
            if (player.hasPermissions(2)) {
                c.getSource().sendSuccess(() -> Component.literal("Server's copy (debug held):"), false);
                player.connection.sendCommand("void_reclaimer debug held");
            } else {
                c.getSource().sendSuccess(() -> Component.literal("Server's copy: debug held needs cheats on"), false);
            }
            return lines.size();
        });
    }
}
