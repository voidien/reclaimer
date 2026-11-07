package com.voidreclaimer.client.hud;

import com.voidreclaimer.ClientConfig;
import com.voidreclaimer.client.screen.ClientObjectives;
import com.voidreclaimer.client.screen.Kit;
import com.voidreclaimer.network.ObjectivesPayload;
import java.util.List;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.player.Player;

/**
 * The first objective, pinned at the top left under the dust meter (docs/design/ui.md, "Objectives"): its title, how far the player has
 * come, and a thin bar. The Codex's Journal lists the next three. On by default; the client config's {@code hud.pinnedObjective} turns it off.
 * Hidden with F1, F3 and while a screen is open. Layout in {@link PinnedObjectiveLayout}.
 */
public final class PinnedObjectiveLayer {
    private static final int TEXT = 0xFFDDE6EE;
    private static final int BAR_BACK = 0x90202028;
    /** The objective's two lines, cut to the width once a tick. */
    private static final PerTick<String[]> LINES = new PerTick<>();

    private PinnedObjectiveLayer() {}

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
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
        // Drawn at the HUD corners' size (HudCorners): the dust meter shares its frame, the top centre doesn't.
        HudScale scale = HudCorners.topLeftScale();
        int y = PinnedObjectiveLayout.y(DustMeterLayer.bottom(player), scale.frameFar(TopCentreLayer.bottom()), scale.frameNear(TopCentreLayer.left()));
        String[] lines = LINES.get(objective, () -> new String[] {cut(font, objective.title().getString()), cut(font, objective.line().getString())});
        graphics.drawString(font, lines[0], x, y, Kit.CYAN);
        graphics.drawString(font, lines[1], x, y + PinnedObjectiveLayout.LINE, TEXT);
        int barY = y + 2 * PinnedObjectiveLayout.LINE;
        graphics.fill(x, barY, x + PinnedObjectiveLayout.WIDTH, barY + 2, HudBackground.of(BAR_BACK));
        int filled = PinnedObjectiveLayout.filled(objective.share());
        if (filled > 0) {
            graphics.fill(x, barY, x + filled, barY + 2, Kit.CYAN);
        }
        HudKeepOut.claim("pinned_objective", graphics, 0, y, x + PinnedObjectiveLayout.WIDTH, barY + 2);
    }

    private static String cut(Font font, String text) {
        int width = PinnedObjectiveLayout.WIDTH;
        return font.width(text) <= width ? text : font.plainSubstrByWidth(text, width - font.width("...")) + "...";
    }
}
