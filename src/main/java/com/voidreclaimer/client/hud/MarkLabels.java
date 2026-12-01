package com.voidreclaimer.client.hud;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.FrameCost;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

/**
 * The labels of every marker layer's marks, placed together once all the marks of the frame are drawn: a label keeps clear of every
 * mark, whichever layer drew it, as well as of the labels before it and the top pieces ({@link KeepOut#labels}; the owner's answer of
 * 2026-11-24, row {@code n1123r-labels-clear-every-mark}, after the Ore Prospector's rule of 2026-11-23). A layer draws its mark and
 * hands it over with {@link #add}; this layer, drawn after all of them, writes the labels in the order they came, which is the same
 * every frame, so a label keeps its place.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class MarkLabels {
    public static final ResourceLocation ID = VoidReclaimer.id("mark_labels");

    /** A mark drawn this frame: its centre, and its label if it has one. */
    private record Mark(int x, int y, @Nullable Component label, int width, int colour) {}

    private static final List<Mark> MARKS = new ArrayList<>();

    private MarkLabels() {}

    /** A mark drawn at {@code x, y} this frame, with the label to write by it ({@code null} for none) and its colour. */
    static void add(int x, int y, @Nullable Component label, int colour) {
        MARKS.add(new Mark(x, y, label, label == null ? 0 : Minecraft.getInstance().font.width(label), colour));
    }

    /** The same for a label whose width is known already. */
    static void add(int x, int y, @Nullable Component label, int width, int colour) {
        MARKS.add(new Mark(x, y, label, label == null ? 0 : width, colour));
    }

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        if (MARKS.isEmpty()) {
            return;
        }
        List<int[]> dots = new ArrayList<>(MARKS.size());
        int[] widths = new int[MARKS.size()];
        for (int i = 0; i < widths.length; i++) {
            dots.add(new int[] {MARKS.get(i).x(), MARKS.get(i).y()});
            widths[i] = MARKS.get(i).width();
        }
        int[][] places = HudKeepOut.labels(dots, widths, graphics.guiWidth(), graphics.guiHeight());
        for (int i = 0; i < places.length; i++) {
            if (places[i] != null) {
                graphics.drawString(Minecraft.getInstance().font, MARKS.get(i).label(), places[i][0], places[i][1], MARKS.get(i).colour());
            }
        }
        MARKS.clear();
    }

    /** A frame in which this layer did not draw (the HUD hidden part-way) leaves nothing for the next. */
    @SubscribeEvent
    static void onFrame(RenderGuiEvent.Pre event) {
        long started = FrameCost.start();
        frame(event);
        FrameCost.end(FrameCost.MARK_LABELS_START, started);
    }

    private static void frame(RenderGuiEvent.Pre event) {
        MARKS.clear();
    }
}
