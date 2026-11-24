package com.voidreclaimer.client.hud;

import com.voidreclaimer.VoidReclaimer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The boxes the HUD's top pieces took on screen lately, so marks and their labels keep out of them ({@link KeepOut}; docs/design/ui.md,
 * "HUD slots"). Each piece claims its box as it draws, in its own pose's units, so a corner drawn bigger or smaller (HudCorners) claims
 * the box it really covers, with {@link #PAD} round its sides and bottom. A claim lasts {@link #FRESH_MS}: a piece that stops drawing
 * (hidden, empty, or a layer drawn later in the frame) lets go of its box within a few frames. Render thread only.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class HudKeepOut {
    static final long FRESH_MS = 150;
    /** Half a mark's size: the marker shapes are 7 px across. */
    private static final int MARK = 4;
    private static final int LABEL_HEIGHT = 9;
    /** Room kept round each piece, so a label never butts against the meter's amounts and reads as part of them. */
    private static final int PAD = 3;
    private static final Map<String, KeepOut.Claim> CLAIMS = new HashMap<>();
    /** A line of labels: the text's 9 px and one between. */
    static final int LABEL_LINE = 10;
    /** The marks' labels placed so far this frame, each {@code {x, y, width}}. */
    private static final List<int[]> LABELS = new ArrayList<>();

    private HudKeepOut() {}

    /** {@code id}'s box this frame, from {@code x1, y1} to {@code x2, y2} in {@code graphics}' current pose. */
    public static void claim(String id, GuiGraphics graphics, int x1, int y1, int x2, int y2) {
        CLAIMS.put(id, new KeepOut.Claim(rect(graphics, x1, y1, x2, y2), Util.getMillis(), false));
    }

    private static int[] rect(GuiGraphics graphics, int x1, int y1, int x2, int y2) {
        Matrix4f pose = graphics.pose().last().pose();
        Vector3f a = pose.transformPosition(x1, y1, 0f, new Vector3f());
        Vector3f b = pose.transformPosition(x2, y2, 0f, new Vector3f());
        return new int[] {Mth.floor(Math.min(a.x, b.x)) - PAD, Mth.floor(Math.min(a.y, b.y)), Mth.ceil(Math.max(a.x, b.x)) + PAD,
                Mth.ceil(Math.max(a.y, b.y)) + PAD};
    }

    /**
     * A box only labels keep out of, such as Jade's: it comes and goes with what the player looks at and can reach far down a small
     * screen, so a mark stays where its target is and only its text moves under the box.
     */
    public static void claimForLabels(String id, GuiGraphics graphics, int x1, int y1, int x2, int y2) {
        CLAIMS.put(id, new KeepOut.Claim(rect(graphics, x1, y1, x2, y2), Util.getMillis(), true));
    }

    static List<int[]> rects() {
        return KeepOut.fresh(CLAIMS.values(), Util.getMillis(), FRESH_MS, false);
    }

    /** {@code point}, a mark's centre, moved straight down out of the top pieces: a mark at the screen's top edge slides down past them. */
    static ScreenProjection.Point clear(ScreenProjection.Point point) {
        int y = KeepOut.below(point.x() - MARK, point.y() - MARK, 2 * MARK + 1, 2 * MARK + 1, rects(), 1) + MARK;
        return y == point.y() ? point : new ScreenProjection.Point(point.x(), y, point.onScreen());
    }

    /**
     * The top for a mark's label {@code width} wide at {@code x, y}, clear of the top pieces, of Jade's box and of every label a marker layer has
     * placed this frame, whichever layer it was: marks far off in one direction all land on the same stretch of the screen's edge,
     * a station's beside a wreck's. {@code up} for a mark in the lower half, whose labels stack upwards. The place is taken until
     * the next frame. The layers draw in the same order every frame, so a label keeps its place.
     */
    static int label(int x, int y, int width, boolean up) {
        int placed = KeepOut.label(x, y, width, up, LABELS, KeepOut.fresh(CLAIMS.values(), Util.getMillis(), FRESH_MS, true), LABEL_LINE, LABEL_HEIGHT);
        LABELS.add(new int[] {x, placed, width});
        return placed;
    }

    /**
     * Where the labels of one layer's marks go, each {@code {x, y}} or null for a mark with no label ({@link KeepOut#labels}): clear of
     * the layer's own dots as well as of the top pieces, Jade's box and the labels placed this frame. The places are taken until the next frame.
     */
    static int[][] labels(List<int[]> dots, int[] widths, int screenWidth, int screenHeight) {
        return KeepOut.labels(dots, widths, screenWidth, screenHeight, LABELS, KeepOut.fresh(CLAIMS.values(), Util.getMillis(), FRESH_MS, true), LABEL_LINE,
                LABEL_HEIGHT);
    }

    @SubscribeEvent
    static void onFrame(RenderGuiEvent.Pre event) {
        LABELS.clear();
    }
}
