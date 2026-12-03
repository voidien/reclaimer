package com.voidreclaimer.client.debug;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.client.screen.VanillaKit;
import com.voidreclaimer.client.screen.VanillaKitLayout;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

/**
 * {@code /vrclient vanillakit}: which vanilla container screens kit 3 restyled and why the others were left alone ({@code docs/design/ui.md},
 * "Vanilla screens in kit 3"): the client config's switch, the open screen's verdict, then up to {@link VanillaKitLayout#VERDICTS_KEPT}
 * screen classes seen in this world, newest first, each "restyled" or "left alone: why". In chat with short class names, and in the log
 * ({@code [vanillakit]}) with full ones. Read only: it draws and changes nothing.
 */
public final class VanillaKitCheck {
    private VanillaKitCheck() {}

    public static LiteralArgumentBuilder<CommandSourceStack> command() {
        return Commands.literal("vanillakit").executes(c -> {
            Screen open = Minecraft.getInstance().screen;
            String openClass = open == null ? null : open.getClass().getName();
            boolean container = open instanceof AbstractContainerScreen<?>;
            boolean switchOn = VanillaKit.switchOn();
            List<VanillaKitLayout.Verdict> kept = VanillaKit.verdicts();
            for (String line : VanillaKitLayout.checkLines(switchOn, openClass, container, kept, false)) {
                c.getSource().sendSuccess(() -> Component.literal(line), false);
            }
            for (String line : VanillaKitLayout.checkLines(switchOn, openClass, container, kept, true)) {
                VoidReclaimer.LOGGER.info("[vanillakit] {}", line);
            }
            return 1;
        });
    }
}
