package com.voidreclaimer.client.hud;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.client.screen.Kit;
import com.voidreclaimer.flight.FlightPhysics;
import com.voidreclaimer.flight.ThrusterFlight;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

/**
 * The centre notification slot (the UI audit's centre one-offs; the owner's answer n1211z-q-falling-slot): a walking Mech off a ledge
 * gets "FALLING: SPACE FOR THRUSTERS" (the jump key as bound) on a dim plate ({@link HudPlate}), centred over vanilla's action bar line,
 * which stands over the stacks over the hotbar ({@link HudSlots#fallingTop}). Its own layer, {@code void_reclaimer:falling}, drawn after the
 * health, energy and air rows have set their heights; it was the flight layer's, at a fixed 62 px over the bottom.
 */
public final class FallingLayer {
    public static final ResourceLocation ID = VoidReclaimer.id("falling");

    private FallingLayer() {}

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || !(mc.getCameraEntity() instanceof Player player) || ThrusterFlight.isActive(player)) {
            return;
        }
        // A Mech walks until Space fires its thrusters: off a ledge there is nothing else to say so.
        if (!ThrusterFlight.canEngage(player) || player.onGround() || !FlightPhysics.falling(player.getDeltaMovement().y)) {
            return;
        }
        // The jump key as bound, in capitals like the rest of the line.
        Component warning = Component.translatable("hud.void_reclaimer.falling_engage",
                mc.options.keyJump.getTranslatedKeyMessage().getString().toUpperCase(java.util.Locale.ROOT));
        int width = mc.font.width(warning);
        int x = (graphics.guiWidth() - width) / 2;
        int y = HudSlots.fallingTop(graphics.guiHeight(), Math.max(mc.gui.leftHeight, mc.gui.rightHeight));
        HudPlate.draw(graphics, x, y, x + width, y + HudSlots.FALLING_LINE - 1);
        graphics.drawString(mc.font, warning, x, y, Kit.CRITICAL);
        HudKeepOut.claim("falling", graphics, x - HudPlate.PAD, y - HudPlate.PAD, x + width + HudPlate.PAD, y + HudSlots.FALLING_LINE + HudPlate.PAD);
    }
}
