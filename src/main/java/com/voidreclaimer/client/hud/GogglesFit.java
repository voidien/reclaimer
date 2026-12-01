package com.voidreclaimer.client.hud;

import com.mojang.blaze3d.vertex.PoseStack;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.FrameCost;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;

/**
 * Draws Create's goggles readout ({@link HiddenLayers#GOGGLE_INFO}) smaller on a small screen, where it covered the crosshair and a third
 * of the view (docs/design/ui.md, "HUD slots"). Create does not say how big its box is, so the size goes by the GUI's width alone: the
 * whole steps of {@link OverlayFit} at which a box {@link #TYPICAL_WIDTH} wide takes no more than half of it. The layer is drawn as it
 * is, in a pose scaled about the crosshair, which the box hangs beside. Nothing of Create's is changed.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class GogglesFit {
    /** A usual readout's width in GUI pixels: a name and three or four lines, as long as ours on Jade, so the two boxes shrink together. */
    static final int TYPICAL_WIDTH = 260;
    private static boolean scaled;

    private GogglesFit() {}

    /** Last of all, and never for a layer something hid: a pose pushed here is always popped in {@link #after}. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void before(RenderGuiLayerEvent.Pre event) {
        long started = FrameCost.start();
        beforeWork(event);
        FrameCost.end(FrameCost.GOGGLES_FIT_BEFORE_LAYER, started);
    }

    private static void beforeWork(RenderGuiLayerEvent.Pre event) {
        if (!HiddenLayers.GOGGLE_INFO.equals(event.getName())) {
            return;
        }
        GuiGraphics graphics = event.getGuiGraphics();
        float fit = OverlayFit.factorFor((int) Minecraft.getInstance().getWindow().getGuiScale(), TYPICAL_WIDTH, graphics.guiWidth());
        if (fit >= 1f) {
            return;
        }
        float x = graphics.guiWidth() / 2f;
        float y = graphics.guiHeight() / 2f;
        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(x, y, 0f);
        pose.scale(fit, fit, 1f);
        pose.translate(-x, -y, 0f);
        scaled = true;
    }

    @SubscribeEvent
    static void after(RenderGuiLayerEvent.Post event) {
        long started = FrameCost.start();
        afterWork(event);
        FrameCost.end(FrameCost.GOGGLES_FIT_AFTER_LAYER, started);
    }

    private static void afterWork(RenderGuiLayerEvent.Post event) {
        if (scaled && HiddenLayers.GOGGLE_INFO.equals(event.getName())) {
            scaled = false;
            event.getGuiGraphics().pose().popPose();
        }
    }
}
