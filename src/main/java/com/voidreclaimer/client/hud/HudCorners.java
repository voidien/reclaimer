package com.voidreclaimer.client.hud;

import com.mojang.blaze3d.platform.Window;
import com.voidreclaimer.ClientConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.LayeredDraw;

/**
 * Draws the HUD's corner layers at the client config's {@code hud.hudScale} ({@link HudScale}): wraps each as it is registered
 * (VoidReclaimerClient), so the layer draws as it always does and the pose makes it bigger or smaller about its corner.
 */
public final class HudCorners {
    private HudCorners() {}

    /** The top left corner's scale this frame: the dust meter and the pinned objective. */
    public static HudScale topLeftScale() {
        Window window = Minecraft.getInstance().getWindow();
        return HudScale.topLeft(guiScale(window), ClientConfig.HUD_SCALE.get(), window.getGuiScaledWidth(), window.getGuiScaledHeight());
    }

    /** The top right corner's scale this frame: the signal bars and the map. */
    public static HudScale topRightScale() {
        Window window = Minecraft.getInstance().getWindow();
        return HudScale.topRight(guiScale(window), ClientConfig.HUD_SCALE.get(), window.getGuiScaledWidth(), window.getGuiScaledHeight());
    }

    private static int guiScale(Window window) {
        return (int) Math.round(window.getGuiScale());
    }

    /** {@code layer} scaled about the screen's top left corner. */
    public static LayeredDraw.Layer topLeft(LayeredDraw.Layer layer) {
        return (graphics, delta) -> {
            HudScale scale = topLeftScale();
            if (scale.none()) {
                layer.render(graphics, delta);
                return;
            }
            graphics.pose().pushPose();
            try {
                graphics.pose().scale(scale.factor(), scale.factor(), 1f);
                layer.render(graphics, delta);
            } finally {
                graphics.pose().popPose();
            }
        };
    }

    /** {@code layer} scaled about the screen's top right corner: it still measures from the GUI's width, which lands on the screen's edge. */
    public static LayeredDraw.Layer topRight(LayeredDraw.Layer layer) {
        return (graphics, delta) -> {
            HudScale scale = topRightScale();
            if (scale.none()) {
                layer.render(graphics, delta);
                return;
            }
            graphics.pose().pushPose();
            try {
                graphics.pose().translate(scale.rightShift(graphics.guiWidth()), 0f, 0f);
                graphics.pose().scale(scale.factor(), scale.factor(), 1f);
                layer.render(graphics, delta);
            } finally {
                graphics.pose().popPose();
            }
        };
    }
}
