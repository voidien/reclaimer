package com.voidreclaimer.client.hud;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.FrameCost;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;

/**
 * Claims Create's goggles readout ({@link HiddenLayers#GOGGLE_INFO}) for the marks' labels, as Jade's box is (docs/design/ui.md, "HUD
 * slots"): a label pushed under Jade's box, or a mark's label beside the crosshair, sat on the readout at small GUIs (known issue L187).
 * Create draws the box through NeoForge's tooltip events, and the colour event comes once the box is placed, with its corner and its
 * lines as drawn, so the claim is the box as it is, in the pose {@link GogglesFit} scales. Only while the goggles layer draws: every
 * other tooltip is left alone. Nothing of Create's is changed.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class GogglesClaim {
    /** Create's frame round the text: 3 px at the sides and 4 above and under, taken as 4 all round. */
    static final int FRAME = 4;
    private static boolean drawing;

    private GogglesClaim() {}

    /** Last of all, so a layer something hid ({@link HiddenLayers}) is never taken as drawing: a cancelled event does not reach here. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void before(RenderGuiLayerEvent.Pre event) {
        long started = FrameCost.start();
        beforeWork(event);
        FrameCost.end(FrameCost.GOGGLES_CLAIM_BEFORE_LAYER, started);
    }

    private static void beforeWork(RenderGuiLayerEvent.Pre event) {
        if (HiddenLayers.GOGGLE_INFO.equals(event.getName())) {
            drawing = true;
        }
    }

    @SubscribeEvent
    static void after(RenderGuiLayerEvent.Post event) {
        long started = FrameCost.start();
        afterWork(event);
        FrameCost.end(FrameCost.GOGGLES_CLAIM_AFTER_LAYER, started);
    }

    private static void afterWork(RenderGuiLayerEvent.Post event) {
        if (HiddenLayers.GOGGLE_INFO.equals(event.getName())) {
            drawing = false;
        }
    }

    @SubscribeEvent
    static void onColour(RenderTooltipEvent.Color event) {
        long started = FrameCost.start();
        colour(event);
        FrameCost.end(FrameCost.GOGGLES_CLAIM_TOOLTIP_COLOUR, started);
    }

    private static void colour(RenderTooltipEvent.Color event) {
        if (!drawing) {
            return;
        }
        List<ClientTooltipComponent> lines = event.getComponents();
        Font font = event.getFont();
        int[] widths = new int[lines.size()];
        int[] heights = new int[lines.size()];
        for (int i = 0; i < widths.length; i++) {
            widths[i] = lines.get(i).getWidth(font);
            heights[i] = lines.get(i).getHeight();
        }
        int[] box = box(event.getX(), event.getY(), widths, heights);
        HudKeepOut.claimForLabels("goggles", event.getGraphics(), box[0], box[1], box[2], box[3]);
    }

    /**
     * The box round lines {@code widths} wide and {@code heights} tall whose text starts at {@code x, y}, as {@code {x1, y1, x2, y2}}:
     * the widest line and every line's height, with {@link #FRAME} round them.
     */
    static int[] box(int x, int y, int[] widths, int[] heights) {
        int width = 0;
        int height = 0;
        for (int i = 0; i < widths.length; i++) {
            width = Math.max(width, widths[i]);
            height += heights[i];
        }
        return new int[] {x - FRAME, y - FRAME, x + width + FRAME, y + height + FRAME};
    }
}
