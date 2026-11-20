package com.voidreclaimer.client;

import com.voidreclaimer.VoidReclaimer;
import java.util.List;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;

/**
 * Empties {@link ClientResets} when the player leaves a world, and answers {@code /vrclient statics}, whose count (and result) leaves out
 * the lists the server sends, so a count straight after joining a world is a leak from the last one.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class ClientResetEvents {
    private ClientResetEvents() {}

    @SubscribeEvent
    static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        List<String> failed = ClientResets.resetAll();
        if (!failed.isEmpty()) {
            VoidReclaimer.LOGGER.warn("[client] could not reset on leaving the world: {}", failed);
        }
    }

    @SubscribeEvent
    static void onRegisterCommands(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("vrclient").then(Commands.literal("statics").executes(c -> {
            List<String> lines = ClientResets.lines();
            c.getSource().sendSuccess(() -> Component.literal(ClientResets.heading(lines.size())), false);
            for (String line : lines) {
                c.getSource().sendSuccess(() -> Component.literal("  " + line), false);
            }
            return ClientResets.held();
        })));
    }
}
