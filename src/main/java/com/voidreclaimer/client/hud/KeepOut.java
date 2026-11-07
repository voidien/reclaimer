package com.voidreclaimer.client.hud;

import java.util.List;

/**
 * Keeps a box out of the HUD's top pieces (docs/design/ui.md, "HUD slots"): the dust meter, the pinned objective, the top centre's lines
 * and the signal corner. They all hang from the top of the screen, so a box that touches one moves straight down, past it. Pure; the
 * pieces' boxes this frame are {@link HudKeepOut}'s.
 */
final class KeepOut {
    private KeepOut() {}

    /**
     * The top for a box {@code w} by {@code h} at {@code x, y} so that it touches none of {@code rects} (each {@code {x1, y1, x2, y2}}, the
     * far edges outside): {@code y} if it touches none, else {@code gap} under the lowest one it was moved past.
     */
    static int below(int x, int y, int w, int h, List<int[]> rects, int gap) {
        // Moving past one box can land on another under it: go round until nothing moves, at most once per box.
        for (int round = 0; round <= rects.size(); round++) {
            boolean moved = false;
            for (int[] rect : rects) {
                if (x < rect[2] && rect[0] < x + w && y < rect[3] && rect[1] < y + h) {
                    y = rect[3] + gap;
                    moved = true;
                }
            }
            if (!moved) {
                break;
            }
        }
        return y;
    }
}
