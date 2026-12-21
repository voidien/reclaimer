package com.voidreclaimer.client.hud;

import com.voidreclaimer.ClientConfig;
import com.voidreclaimer.client.screen.ClientObjectives;
import com.voidreclaimer.client.screen.CutLines;
import com.voidreclaimer.client.screen.Kit;
import com.voidreclaimer.network.ObjectivesPayload;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.player.Player;

/**
 * The first objective, pinned at the top left under the dust meter (docs/design/ui.md, "Objectives"): its title, how far the player has
 * come, and a 3 px bar, on a dim plate ({@link HudPlate}) the bar's width. The Codex's Journal lists the next three. On by default; the client config's {@code hud.pinnedObjective} turns it off.
 * Hidden with F1, F3 and while a screen is open. Under it, one dim line: the title of a hint card that folded with its {@code until} still
 * to meet ({@link HintCardLayer#foldedLine}). Layout in {@link PinnedObjectiveLayout}.
 */
public final class PinnedObjectiveLayer {
    private static final int TEXT = Kit.TEXT;
    private static final int BAR_BACK = 0x90202028;
    /** The objective's title, cut to the width, and the line with the numbers on up to two lines, worked out once a tick. */
    private static final PerTick<List<String>> LINES = new PerTick<>();
    /** The folded hint's line, cut to the width, or null for none ({@link HintCardLayer#foldedLine}), worked out once a tick. */
    private static final PerTick<String> FOLD = new PerTick<>();
    public static final net.minecraft.resources.ResourceLocation ID = com.voidreclaimer.VoidReclaimer.id("pinned_objective");
    /**
     * The objective's foot as last drawn (the bar's, which is its plate's), in GUI px, or 0 when it showed nothing: the body's cluster grows up no higher
     * ({@link BodyClusterLayer}). The cluster is drawn first in a frame, so it reads the frame before.
     */
    private static int bottom;

    private PinnedObjectiveLayer() {}

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        bottom = 0;
        Minecraft mc = Minecraft.getInstance();
        if (!ClientConfig.PINNED_OBJECTIVE.get() || mc.options.hideGui || mc.getDebugOverlay().showDebugScreen() || mc.screen != null
                || !(mc.getCameraEntity() instanceof Player player)) {
            return;
        }
        List<ObjectivesPayload.Entry> objectives = ClientObjectives.current();
        if (objectives.isEmpty()) {
            return;
        }
        ObjectivesPayload.Entry objective = objectives.get(0);
        Font font = mc.font;
        int x = PinnedObjectiveLayout.X;
        // Drawn at the HUD corners' size (HudCorners): the top centre isn't.
        HudScale scale = HudCorners.topLeftScale();
        int y = PinnedObjectiveLayout.y(scale.frameFar(TopCentreLayer.bottom()), scale.frameNear(TopCentreLayer.left()));
        List<String> lines = LINES.get(objective, () -> {
            List<String> all = new ArrayList<>();
            all.add(CutLines.fit(font::width, objective.title().getString(), PinnedObjectiveLayout.WIDTH));
            all.addAll(PinnedObjectiveLayout.lines(font::width, objective.line().getString()));
            return all;
        });
        int barY = y + lines.size() * PinnedObjectiveLayout.LINE;
        int foot = barY + PinnedObjectiveLayout.BAR;
        // The plate's foot is the bar's (HudPlate pads every side; this one stops at the bar, PinnedObjectiveLayout.HEIGHT).
        HudPlate.draw(graphics, x, y, x + PinnedObjectiveLayout.WIDTH, foot - HudPlate.PAD);
        graphics.drawString(font, lines.get(0), x, y, Kit.CYAN);
        for (int i = 1; i < lines.size(); i++) {
            graphics.drawString(font, lines.get(i), x, y + i * PinnedObjectiveLayout.LINE, TEXT);
        }
        graphics.fill(x, barY, x + PinnedObjectiveLayout.WIDTH, foot, BAR_BACK);
        int filled = PinnedObjectiveLayout.filled(objective.share());
        if (filled > 0) {
            graphics.fill(x, barY, x + filled, foot, Kit.CYAN);
        }
        // A hint card whose time ran out before its until was met, folded to its title, dim, on a plate of its own under the bar
        // (sat-card-fold, the owner's answer of 2026-12-20), where it keeps over what the bottom left must show (drawn first this frame).
        String fold = FOLD.get(PinnedObjectiveLayer.class, () -> {
            net.minecraft.network.chat.Component line = HintCardLayer.foldedLine();
            return line == null ? null : CutLines.fit(font::width, line.getString(), PinnedObjectiveLayout.WIDTH);
        });
        if (fold != null && HudSlots.foldFits(scale.guiFar(foot + PinnedObjectiveLayout.FOLD), BodyClusterLayer.leastTop())) {
            int foldY = foot + PinnedObjectiveLayout.FOLD_GAP;
            HudPlate.draw(graphics, x, foldY, x + font.width(fold), foldY + PinnedObjectiveLayout.FOLD_TEXT);
            graphics.drawString(font, fold, x, foldY, Kit.DIM);
            foot += PinnedObjectiveLayout.FOLD;
        }
        HudKeepOut.claim("pinned_objective", graphics, 0, y - HudPlate.PAD, x + PinnedObjectiveLayout.WIDTH + HudPlate.PAD, foot);
        bottom = scale.guiFar(foot);
    }

    /** The objective's foot as last drawn, in GUI px, or 0 when it showed nothing. */
    public static int bottom() {
        return bottom;
    }

    /** A frame it is hidden in ({@link HiddenLayers}): the body's cluster makes no room for it. */
    static void clear() {
        bottom = 0;
    }
}
