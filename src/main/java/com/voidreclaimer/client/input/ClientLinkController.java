package com.voidreclaimer.client.input;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.network.UnlinkPayload;
import com.voidreclaimer.registry.ModAttachments;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** The link's keys: the Uplink, separating, the Signal Map, the far screens list and the Leave Shell key (two presses, see {@link LeaveConfirm}). */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class ClientLinkController {
    private static final LeaveConfirm CONFIRM = new LeaveConfirm();

    static {
        // i102, 2026-11-12: a first press in one world must not count toward leaving a shell in the next.
        com.voidreclaimer.client.ClientResets.register("leave shell first press", () -> CONFIRM.armed() ? 1 : 0, CONFIRM::reset);
    }

    private ClientLinkController() {}

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        long started = FrameCost.start();
        clientTick(event);
        FrameCost.end(FrameCost.LINK_CONTROLLER_TICK, started);
    }

    private static void clientTick(ClientTickEvent.Post event) {
        LocalPlayer player = Minecraft.getInstance().player;
        while (ModKeyMappings.OPEN_UPLINK.consumeClick()) {
            if (player != null) {
                PacketDistributor.sendToServer(new com.voidreclaimer.network.OpenUplinkPayload());
            }
        }
        while (ModKeyMappings.FAR_SCREENS.consumeClick()) {
            if (player != null) {
                // This ask's answer opens the list, even one the server gives with a closed Control tab's waiting ask (far-ask-limit):
                // the tab's claim on it ends here.
                com.voidreclaimer.client.screen.ControlScreen.settle();
                PacketDistributor.sendToServer(new com.voidreclaimer.network.AskFarScreensPayload());
            }
        }
        while (ModKeyMappings.JUMP_LIST.consumeClick()) {
            if (player != null) {
                // Read from the vessel the pilot sits in; the list opens on the server's answer (JumpListPayload).
                PacketDistributor.sendToServer(new com.voidreclaimer.network.AskJumpListPayload(java.util.Optional.empty()));
            }
        }
        while (ModKeyMappings.SEPARATE.consumeClick()) {
            if (player != null) {
                PacketDistributor.sendToServer(new com.voidreclaimer.network.SeparateBodyPayload());
            }
        }
        while (ModKeyMappings.SIGNAL_MAP.consumeClick()) {
            if (player != null && com.voidreclaimer.link.SignalMapper.has(player)) {
                boolean on = !com.voidreclaimer.ClientConfig.SIGNAL_MAP.get();
                com.voidreclaimer.ClientConfig.SIGNAL_MAP.set(on);
                com.voidreclaimer.ClientConfig.SIGNAL_MAP.save();
                player.displayClientMessage(net.minecraft.network.chat.Component.translatable(on ? "message.void_reclaimer.signal_map_on" : "message.void_reclaimer.signal_map_off")
                        .withStyle(net.minecraft.ChatFormatting.AQUA), true);
            }
        }
        while (ModKeyMappings.UNLINK.consumeClick()) {
            // The home dust cap is set only while linked: out of a shell the key has nothing to do.
            if (player == null || player.getData(ModAttachments.HOME_DUST_CAPACITY) < 0f) {
                continue;
            }
            if (CONFIRM.press(player.tickCount)) {
                PacketDistributor.sendToServer(new UnlinkPayload());
            } else {
                player.displayClientMessage(Component.translatable("message.void_reclaimer.link.leave_confirm"), true);
            }
        }
    }
}
