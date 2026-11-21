package com.voidreclaimer.client.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Rect2i;
import snownee.jade.api.IWailaClientRegistration;

/**
 * Jade's box sits at the top centre, where the Dust Sensor's, the Ore Prospector's and the weather's lines are (docs/design/ui.md, "HUD
 * slots"): it moves under them, and ours stay put. A wide box (a block with long lines) also reaches the dust meter and the pinned
 * objective at the top left on a narrow screen: it slides sideways clear of them where it fits ({@link KeepOut#aside}), and otherwise
 * moves under every top piece that claimed its box this frame ({@link HudKeepOut}), as the HUD's marks do. Our toasts at the top right it slides clear of while they show, where it fits beside them; it never goes down for one, since a wide box went on down under the pinned objective, over the crosshair ({@link ToastClearance#box}, {@link KeepOut#place}). A box that takes over half the GUI's width or a third of its height is first made smaller ({@link OverlayFit}). Jade works out its box every frame and then calls this before drawing it at the box's place. Reached only from
 * the Jade plugin's client registration, so only with Jade, on the client.
 */
public final class JadeClearance {
    private JadeClearance() {}

    public static void register(IWailaClientRegistration registration) {
        registration.addBeforeRenderCallback((box, rect, graphics, accessor) -> {
            Rect2i at = rect.rect;
            // A box that takes too much of a small screen is drawn a whole GUI-scale step or two smaller, about its centre line. Jade
            // works out the box it wants and its scale afresh every frame (expectedRect) and lets the drawn box chase it, so the
            // smaller box is set from the wanted one each frame, never from the last frame's.
            Rect2i wanted = rect.expectedRect;
            float fit = OverlayFit.factor((int) Minecraft.getInstance().getWindow().getGuiScale(), wanted.getWidth(), wanted.getHeight(),
                    graphics.guiWidth(), graphics.guiHeight());
            if (fit < 1f) {
                int width = Math.round(wanted.getWidth() * fit);
                at.setX(wanted.getX() + (wanted.getWidth() - width) / 2);
                at.setWidth(width);
                at.setHeight(Math.round(wanted.getHeight() * fit));
                rect.scale *= fit;
            }
            int y = TopCentreLayer.below(at.getX(), at.getY(), at.getWidth(), at.getHeight(), graphics.guiWidth());
            // Beside a corner piece where it fits, so it stays at the top; under it only where it does not. Our toasts at the top right,
            // which draw after the HUD and so over the box, it slides clear of where it fits beside them, and never goes down for
            // (ToastClearance#box, KeepOut#place).
            int[] placed = KeepOut.place(at.getX(), y, at.getWidth(), at.getHeight(), HudKeepOut.rects(),
                    HudCorners.toastBox(graphics.guiWidth()), graphics.guiWidth(), 2);
            at.setX(placed[0]);
            at.setY(placed[1]);
            // The marks' labels go under the box in their turn; the marks stay on their targets.
            HudKeepOut.claimForLabels("jade", graphics, at.getX(), at.getY(), at.getX() + at.getWidth(), at.getY() + at.getHeight());
            // False draws the box; true would cancel it.
            return false;
        });
    }
}
