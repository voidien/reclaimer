package com.voidreclaimer.client.hud;

import com.voidreclaimer.ClientConfig;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.client.input.ModKeyMappings;
import com.voidreclaimer.client.screen.HudSettingsScreen;
import com.voidreclaimer.debug.FrameCost;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * The HUD mode key (F6 by default, the owner's answer {@code n1202k-ui-hud-modes}): each press steps the client config {@code hud.mode} to
 * the next {@link HudMode}, saves it, and says the new mode on the action bar; {@link HiddenLayers} hides what the mode leaves out. Shift+F6
 * opens the HUD screen ({@link HudSettingsScreen}) when no other screen is up. Alt+F6 steps the world marks ({@code hud.worldMarks},
 * {@link WorldMarks}) in the same way.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class HudModes {
    private HudModes() {}

    /** The mode the client config holds now; {@link HudMode#FULL} before the config has loaded. */
    public static HudMode current() {
        return ClientConfig.SPEC.isLoaded() ? ClientConfig.HUD_MODE.get() : HudMode.FULL;
    }

    /** The world marks' step the client config holds now; {@link WorldMarks#NAMES} before the config has loaded. */
    public static WorldMarks worldMarks() {
        return ClientConfig.SPEC.isLoaded() ? ClientConfig.WORLD_MARKS.get() : WorldMarks.NAMES;
    }

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        long started = FrameCost.start();
        tick();
        FrameCost.end(FrameCost.HUD_MODES_TICK, started);
    }

    private static void tick() {
        Minecraft mc = Minecraft.getInstance();
        while (ModKeyMappings.HUD_MODE.consumeClick()) {
            HudMode next = current().next();
            ClientConfig.HUD_MODE.set(next);
            ClientConfig.HUD_MODE.save();
            if (mc.player != null) {
                mc.player.displayClientMessage(Component.translatable(next.messageKey(), Component.keybind(ModKeyMappings.HUD_MODE.getName())).withStyle(ChatFormatting.AQUA), true);
            }
        }
        while (ModKeyMappings.WORLD_MARKS.consumeClick()) {
            WorldMarks next = worldMarks().next();
            ClientConfig.WORLD_MARKS.set(next);
            ClientConfig.WORLD_MARKS.save();
            if (mc.player != null) {
                mc.player.displayClientMessage(Component.translatable(next.messageKey()).withStyle(ChatFormatting.AQUA), true);
            }
        }
        while (ModKeyMappings.HUD_SETTINGS.consumeClick()) {
            if (mc.screen == null) {
                mc.setScreen(new HudSettingsScreen());
            }
        }
    }
}
