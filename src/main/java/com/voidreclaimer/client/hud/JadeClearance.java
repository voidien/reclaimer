package com.voidreclaimer.client.hud;

import net.minecraft.client.renderer.Rect2i;
import snownee.jade.api.IWailaClientRegistration;

/**
 * Jade's box sits at the top centre, where the Dust Sensor's, the Ore Prospector's and the weather's lines are (docs/design/ui.md, "HUD
 * slots"): it moves under them, and ours stay put. A wide box (a block with long lines) also reaches the dust meter and the pinned
 * objective at the top left on a narrow screen, so it moves under every top piece that claimed its box this frame ({@link HudKeepOut}),
 * as the HUD's marks do. Jade works out its box every frame and then calls this before drawing it at the box's place. Reached only from
 * the Jade plugin's client registration, so only with Jade, on the client.
 */
public final class JadeClearance {
    private JadeClearance() {}

    public static void register(IWailaClientRegistration registration) {
        registration.addBeforeRenderCallback((box, rect, graphics, accessor) -> {
            Rect2i at = rect.rect;
            int y = TopCentreLayer.below(at.getX(), at.getY(), at.getWidth(), at.getHeight(), graphics.guiWidth());
            at.setY(KeepOut.below(at.getX(), y, at.getWidth(), at.getHeight(), HudKeepOut.rects(), 2));
            // The marks' labels go under the box in their turn; the marks stay on their targets.
            HudKeepOut.claimForLabels("jade", graphics, at.getX(), at.getY(), at.getX() + at.getWidth(), at.getY() + at.getHeight());
            // False draws the box; true would cancel it.
            return false;
        });
    }
}
