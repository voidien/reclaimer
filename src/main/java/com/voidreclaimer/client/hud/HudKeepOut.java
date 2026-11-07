package com.voidreclaimer.client.hud;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The boxes the HUD's top pieces took on screen lately, so marks and their labels keep out of them ({@link KeepOut}; docs/design/ui.md,
 * "HUD slots"). Each piece claims its box as it draws, in its own pose's units, so a corner drawn bigger or smaller (HudCorners) claims
 * the box it really covers, with {@link #PAD} round its sides and bottom. A claim lasts {@link #FRESH_MS}: a piece that stops drawing
 * (hidden, empty, or a layer drawn later in the frame) lets go of its box within a few frames. Render thread only.
 */
public final class HudKeepOut {
    static final long FRESH_MS = 150;
    /** Half a mark's size: the marker shapes are 7 px across. */
    private static final int MARK = 4;
    private static final int LABEL_HEIGHT = 9;
    /** Room kept round each piece, so a label never butts against the meter's amounts and reads as part of them. */
    private static final int PAD = 3;
    private static final Map<String, Claim> CLAIMS = new HashMap<>();

    private record Claim(int[] rect, long at) {}

    private HudKeepOut() {}

    /** {@code id}'s box this frame, from {@code x1, y1} to {@code x2, y2} in {@code graphics}' current pose. */
    public static void claim(String id, GuiGraphics graphics, int x1, int y1, int x2, int y2) {
        Matrix4f pose = graphics.pose().last().pose();
        Vector3f a = pose.transformPosition(x1, y1, 0f, new Vector3f());
        Vector3f b = pose.transformPosition(x2, y2, 0f, new Vector3f());
        CLAIMS.put(id, new Claim(new int[] {Mth.floor(Math.min(a.x, b.x)) - PAD, Mth.floor(Math.min(a.y, b.y)), Mth.ceil(Math.max(a.x, b.x)) + PAD,
                Mth.ceil(Math.max(a.y, b.y)) + PAD}, Util.getMillis()));
    }

    static List<int[]> rects() {
        long now = Util.getMillis();
        List<int[]> out = new ArrayList<>(CLAIMS.size());
        for (Claim claim : CLAIMS.values()) {
            if (now - claim.at() <= FRESH_MS) {
                out.add(claim.rect());
            }
        }
        return out;
    }

    /** {@code point}, a mark's centre, moved straight down out of the top pieces: a mark at the screen's top edge slides down past them. */
    static ScreenProjection.Point clear(ScreenProjection.Point point) {
        int y = KeepOut.below(point.x() - MARK, point.y() - MARK, 2 * MARK + 1, 2 * MARK + 1, rects(), 1) + MARK;
        return y == point.y() ? point : new ScreenProjection.Point(point.x(), y, point.onScreen());
    }

    /** The top for a label {@code width} wide at {@code x, y}, moved straight down out of the top pieces. */
    static int labelY(int x, int y, int width) {
        return KeepOut.below(x, y, width, LABEL_HEIGHT, rects(), 1);
    }
}
