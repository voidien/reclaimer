package com.voidreclaimer.client.hud;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.client.input.ClientPilotController;
import com.voidreclaimer.debug.FrameCost;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.CustomizeGuiOverlayEvent;

/**
 * Raises the chat over the HUD at the bottom of the screen (docs/design/ui.md, "HUD slots"). Vanilla draws it 40 px over the bottom
 * whatever is there, so on most GUI sizes it covered the health numbers, and while piloting the attitude indicator. It now ends a pixel
 * over each thing it reaches: the stacks over the hotbar's two halves (the health bar and its numbers, vanilla's armour; the energy
 * cells), the stack right of the hotbar, and the attitude indicator or the held down mark in its place. It never goes lower than
 * vanilla or another mod put it. While the chat is open for typing, vanilla draws it in its own place.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class ChatClearance {
    private ChatClearance() {}

    /** Low priority, so a mod that places the chat itself goes first and the chat only rises from there. */
    @SubscribeEvent(priority = EventPriority.LOW)
    static void onChat(CustomizeGuiOverlayEvent.Chat event) {
        long started = FrameCost.start();
        chat(event);
        FrameCost.end(FrameCost.CHAT_CLEARANCE, started);
    }

    private static void chat(CustomizeGuiOverlayEvent.Chat event) {
        Minecraft mc = Minecraft.getInstance();
        Gui gui = mc.gui;
        ChatComponent chat = gui.getChat();
        int width = event.getGuiGraphics().guiWidth();
        int height = event.getGuiGraphics().guiHeight();
        double scale = chat.getScale();
        // The stacks over the hotbar were all drawn before the chat's layer this frame, so their heights are final.
        List<HudSlots.Below> below = new ArrayList<>(4);
        below.add(HudSlots.overHotbarLeft(width, height, gui.leftHeight));
        below.add(HudSlots.overHotbarRight(width, height, gui.rightHeight));
        // The vessel's cluster at the bottom right (the UI redo), as wide as its widest piece: a wide chat reaches it only where it does.
        below.add(new HudSlots.Below(RightOfHotbarLayer.left(), RightOfHotbarLayer.top()));
        // The body's cluster at the bottom left (the UI redo), which starts at the screen's edge as the chat does.
        below.add(new HudSlots.Below(HudSlots.EDGE, BodyClusterLayer.top()));
        LocalPlayer player = mc.player;
        if (player != null && ClientPilotController.isPiloting(player)) {
            boolean onShip = ClientPilotController.readout().onShip();
            below.add(new HudSlots.Below(PilotHudLayer.attitudeLeft(mc.font, width, onShip), HudSlots.attitudeTop(height, onShip)));
        } else if (player != null && HeldDownLayer.shows(player)) {
            // The held down mark takes the attitude box's place, never wider or taller.
            below.add(new HudSlots.Below(PilotHudLayer.attitudeLeft(mc.font, width, false), HudSlots.attitudeTop(height, false)));
        }
        int bottom = HudSlots.chatBottom(HudSlots.chatRight(event.getPosX(), chat.getWidth(), scale), height, below);
        event.setPosY(HudSlots.chatPosY(event.getPosY(), height, bottom, scale));
    }
}
