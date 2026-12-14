package com.voidreclaimer.client.debug;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.client.hud.HudGate;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

/**
 * {@code /vrclient hudgate}: whether the HUD waits for the HUD Link ({@link HudGate}, docs/design/ui.md, "HUD Link"): the config
 * {@code hud.needsLink} and whose value it is (the server's, or this game's own file), whether the body's core carries a Link as the client
 * sees it, and while the HUD is not complete, the pieces and lines that wait. In chat and the log ({@code [hudgate]}). Read only.
 */
public final class HudGateCheck {
    private HudGateCheck() {}

    public static LiteralArgumentBuilder<CommandSourceStack> command() {
        return Commands.literal("hudgate").executes(c -> {
            for (String line : HudGate.report()) {
                c.getSource().sendSuccess(() -> Component.literal(line), false);
                VoidReclaimer.LOGGER.info("[hudgate] {}", line);
            }
            return 1;
        });
    }
}
