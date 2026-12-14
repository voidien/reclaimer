package com.voidreclaimer.client.hud;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.FrameCost;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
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
    /** The marks drawn so far this frame, each {@code {x, y}} ({@link #apart}). */
    private static final List<int[]> MARKS = new ArrayList<>();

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

    /** The top pieces' claims: the corners' and the top centre's, which the program panels start under. */
    private static final java.util.Set<String> TOP_PIECES = java.util.Set.of("signal_bars", "signal_map", "swarm_status", "top_centre", "pinned_objective");

    /**
     * How far down the top pieces that reach right of {@code x} end, in GUI pixels, their pad included: 0 for none. From what they claimed
     * lately, so a piece drawn later in the frame counts from the frame before ({@link ProgramPanelsLayer}).
     */
    static int topPiecesBottom(int x) {
        long now = Util.getMillis();
        int bottom = 0;
        for (Map.Entry<String, KeepOut.Claim> claim : CLAIMS.entrySet()) {
            int[] rect = claim.getValue().rect();
            if (TOP_PIECES.contains(claim.getKey()) && now - claim.getValue().at() <= FRESH_MS && rect[2] > x) {
                bottom = Math.max(bottom, rect[3]);
            }
        }
        return bottom;
    }

    static List<int[]> rects() {
        return KeepOut.fresh(CLAIMS.values(), Util.getMillis(), FRESH_MS, false);
    }

    /**
     * {@code point}, a mark about to be drawn, moved out of the top pieces ({@link #clear}) and then along its row off the marks drawn
     * before it this frame, whichever layer drew them ({@link #apart}).
     */
    static ScreenProjection.Point mark(ScreenProjection.Point point) {
        return apart(clear(point));
    }

    /**
     * {@code point}, a mark about to be drawn, moved along its row off the marks drawn before it this frame ({@link KeepOut#apart}), and
     * taken for the rest of the frame: marks of several things in one direction each stay readable. The layers draw in the same order
     * every frame, so a mark keeps its place.
     */
    static ScreenProjection.Point apart(ScreenProjection.Point point) {
        int x = KeepOut.apart(point.x(), point.y(), MARKS, Minecraft.getInstance().getWindow().getGuiScaledWidth());
        MARKS.add(new int[] {x, point.y()});
        return x == point.x() ? point : new ScreenProjection.Point(x, point.y(), point.onScreen());
    }

    /**
     * {@code point}, a mark's centre, moved straight down out of the top pieces and up out of the clusters on the screen's foot
     * ({@link KeepOut#clear}): a mark at the screen's top edge slides down past them, one at its foot up over a cluster's plate.
     */
    static ScreenProjection.Point clear(ScreenProjection.Point point) {
        int y = KeepOut.clear(point.x() - MARK, point.y() - MARK, 2 * MARK + 1, 2 * MARK + 1, rects(),
                Minecraft.getInstance().getWindow().getGuiScaledHeight(), 1) + MARK;
        return y == point.y() ? point : new ScreenProjection.Point(point.x(), y, point.onScreen());
    }

    /**
     * Where the labels of the frame's marks go, each {@code {x, y}} or null for a mark with no label ({@link KeepOut#labels}): clear of
     * every mark's dot, whichever layer drew it, as well as of the top pieces, Jade's box and the labels placed this frame: marks far
     * off in one direction all land on the same stretch of the screen's edge, a station's beside a wreck's. The places are taken until
     * the next frame. {@link MarkLabels} asks once a frame, with the marks in the order their layers drew them, the same every frame,
     * so a label keeps its place.
     */
    static int[][] labels(List<int[]> dots, int[] widths, int screenWidth, int screenHeight) {
        return KeepOut.labels(dots, widths, screenWidth, screenHeight, LABELS, KeepOut.fresh(CLAIMS.values(), Util.getMillis(), FRESH_MS, true), LABEL_LINE,
                LABEL_HEIGHT);
    }

    @SubscribeEvent
    static void onFrame(RenderGuiEvent.Pre event) {
        long started = FrameCost.start();
        frame(event);
        FrameCost.end(FrameCost.HUD_KEEP_OUT_START, started);
    }

    private static void frame(RenderGuiEvent.Pre event) {
        LABELS.clear();
        MARKS.clear();
    }
}
