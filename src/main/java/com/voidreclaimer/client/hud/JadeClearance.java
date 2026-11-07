package com.voidreclaimer.client.hud;

import net.minecraft.client.renderer.Rect2i;
import snownee.jade.api.IWailaClientRegistration;

/**
 * Jade's box sits at the top centre, where the Dust Sensor's, the Ore Prospector's and the weather's lines are (docs/design/ui.md, "HUD
 * slots"): it moves under them, and ours stay put. Jade works out its box every frame and then calls this before drawing it at the box's
 * place. Reached only from the Jade plugin's client registration, so only with Jade, on the client.
 */
public final class JadeClearance {
    private JadeClearance() {}

    public static void register(IWailaClientRegistration registration) {
        registration.addBeforeRenderCallback((box, rect, graphics, accessor) -> {
            Rect2i at = rect.rect;
            at.setY(TopCentreLayer.below(at.getX(), at.getY(), at.getWidth(), at.getHeight(), graphics.guiWidth()));
            // False draws the box; true would cancel it.
            return false;
        });
    }
}
