package com.voidreclaimer.client.hud;

import com.mojang.blaze3d.platform.Window;
import com.voidreclaimer.ClientConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.LayeredDraw;

/**
 * Draws the HUD's corner layers at the client config's {@code hud.hudScale} ({@link HudScale}), or a cluster's own size in
 * {@code hud.clusterScales}: wraps each top corner as it is registered (VoidReclaimerClient), so the layer draws as it always does and the
 * pose makes it bigger or smaller about its corner. The bottom clusters set their own pose ({@link BodyClusterLayer}, {@link RightOfHotbarLayer}).
 */
public final class HudCorners {
    private HudCorners() {}

    /** The top left corner's scale this frame: the pinned objective. */
    public static HudScale topLeftScale() {
        Window window = Minecraft.getInstance().getWindow();
        return HudScale.topLeft(guiScale(window), setting(HudScale.TOP_LEFT, ClientConfig.HUD_SCALE.get()), window.getGuiScaledWidth(),
                window.getGuiScaledHeight());
    }

    /** The top right corner's scale this frame: the signal bars and the map. */
    public static HudScale topRightScale() {
        Window window = Minecraft.getInstance().getWindow();
        return HudScale.topRight(guiScale(window), setting(HudScale.TOP_RIGHT, ClientConfig.HUD_SCALE.get()), window.getGuiScaledWidth(),
                window.getGuiScaledHeight());
    }

    /** The body's cluster's scale this frame (bottom left): the GUI scale unless {@code hud.clusterScales} sets one. */
    public static HudScale bottomLeftScale() {
        Window window = Minecraft.getInstance().getWindow();
        return HudScale.bottomLeft(guiScale(window), setting(HudScale.BOTTOM_LEFT, 0), window.getGuiScaledWidth(), window.getGuiScaledHeight());
    }

    /** The vessel's cluster's scale this frame (bottom right). */
    public static HudScale bottomRightScale() {
        Window window = Minecraft.getInstance().getWindow();
        return HudScale.bottomRight(guiScale(window), setting(HudScale.BOTTOM_RIGHT, 0), window.getGuiScaledWidth(), window.getGuiScaledHeight());
    }

    /** {@code cluster}'s size set in {@code hud.clusterScales}, else {@code fallback}. */
    public static int setting(String cluster, int fallback) {
        return HudScale.clusterSetting(ClientConfig.HUD_CLUSTER_SCALES.get(), cluster, fallback);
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
            int drop = TOASTS.drop(net.minecraft.Util.getMillis());
            if (scale.none() && drop == 0) {
                layer.render(graphics, delta);
                return;
            }
            graphics.pose().pushPose();
            try {
                // Under our toasts first (in GUI pixels), then the corner's own scale.
                graphics.pose().translate(scale.none() ? 0f : scale.rightShift(graphics.guiWidth()), drop, 0f);
                if (!scale.none()) {
                    graphics.pose().scale(scale.factor(), scale.factor(), 1f);
                }
                layer.render(graphics, delta);
            } finally {
                graphics.pose().popPose();
            }
        };
    }

    /** Where our toasts reach down to, so the top right corner starts under them ({@link ToastClearance}). */
    private static final ToastClearance TOASTS = new ToastClearance();

    static {
        com.voidreclaimer.client.ClientResets.register("toast clearance", () -> TOASTS.drop(net.minecraft.Util.getMillis()) > 0 ? 1 : 0, TOASTS::reset);
    }

    /** One of our toasts, {@code height} tall, is drawing now with {@code graphics} moved to its top left corner. */
    public static void noteToast(net.minecraft.client.gui.GuiGraphics graphics, int height) {
        org.joml.Matrix4f pose = graphics.pose().last().pose();
        float left = pose.transformPosition(0f, 0f, 0f, new org.joml.Vector3f()).x;
        float bottom = pose.transformPosition(0f, height, 0f, new org.joml.Vector3f()).y;
        TOASTS.note(net.minecraft.Util.getMillis(), net.minecraft.util.Mth.floor(left), net.minecraft.util.Mth.ceil(bottom));
    }

    /** Our toasts' box showing now on a screen {@code guiWidth} wide, null with none ({@link ToastClearance#box}): Jade's box keeps clear of it. */
    @javax.annotation.Nullable
    public static int[] toastBox(int guiWidth) {
        return TOASTS.box(net.minecraft.Util.getMillis(), guiWidth);
    }

    /** Where our leftmost toast showing now starts, in GUI pixels: {@link ToastClearance#NONE} with none, so the top centre keeps left of it. */
    public static int toastLeft() {
        return TOASTS.left(net.minecraft.Util.getMillis());
    }
}
