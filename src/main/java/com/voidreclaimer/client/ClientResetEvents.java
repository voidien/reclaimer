package com.voidreclaimer.client;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.client.debug.FrameCostClient;
import com.voidreclaimer.client.render.BlackHoleFar;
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
 * the lists the server sends, so a count straight after joining a world is a leak from the last one, and {@code /vrclient blackholes},
 * the black holes in sight as the last frame drew them ({@link BlackHoleFar#readout}).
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
        // /vrclient framecost: our client code's cost a frame (FrameCostClient).
        event.getDispatcher().register(Commands.literal("vrclient").then(FrameCostClient.command()));
        event.getDispatcher().register(Commands.literal("vrclient").then(Commands.literal("statics").executes(c -> {
            List<String> lines = ClientResets.lines();
            c.getSource().sendSuccess(() -> Component.literal(ClientResets.heading(lines.size())), false);
            for (String line : lines) {
                c.getSource().sendSuccess(() -> Component.literal("  " + line), false);
            }
            return ClientResets.held();
        })).then(Commands.literal("blackholes").executes(c -> {
            List<String> lines = BlackHoleFar.readout();
            for (int i = 0; i < lines.size(); i++) {
                String line = (i == 0 ? "" : "  ") + lines.get(i);
                c.getSource().sendSuccess(() -> Component.literal(line), false);
            }
            return lines.size() - 1;
        })));
    }
}
