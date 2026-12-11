package com.voidreclaimer.client.hud;

import com.voidreclaimer.client.screen.Kit;
import com.voidreclaimer.earth.PlanetMarks;
import com.voidreclaimer.earth.PlanetaryGridItem;
import com.voidreclaimer.earth.RuinedEarth;
import com.voidreclaimer.earth.SectorMap;
import com.voidreclaimer.earth.Sectors;
import com.voidreclaimer.registry.ModDataComponents;
import java.util.List;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * The Planetary Grid's map, shown while one is in either hand: restored sectors green, the rest ash, a sector whose tower is
 * charging or pulsing marked with an amber plus (UI 6.4a; amber, the owner's answer of 2026-11-07), a needle at the lower
 * right of a sector with a Spire tower and a pillar at the lower left of one with a raised Data Monolith, both in the accent
 * colour (UI 6.4b), and on Earth the player's own sector outlined. Under it, how many are restored and, while any is, how
 * many are in progress, the lines kept on screen by aligning them to the map's right edge. Anything carrying the
 * {@code planet_sectors} component shows it.
 */
public final class PlanetaryGridLayer {
    private static final int BACKDROP = 0xB0101418;
    private static final int RUINED = 0xFF5A4A3A;
    private static final int RESTORED = 0xFF4FA34A;
    private static final int HERE = 0xFFFFFFFF;
    private static final int TEXT = Kit.TEXT;
    private static final int IN_PROGRESS = Kit.CAUTION;
    private static final int PADDING = 3;
    /** Tower and Monolith glyphs (UI 6.4b): the accent colour (the owner's answer of 2026-11-07), in a cell's lower corners. */
    private static final int GLYPH = Kit.ACCENT;

    private PlanetaryGridLayer() {}

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (mc.options.hideGui || player == null) {
            return;
        }
        ItemStack held = gridIn(player.getMainHandItem(), player.getOffhandItem());
        if (held == null) {
            return;
        }
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        int left = PlanetaryGridLayout.left(width);
        int top = PlanetaryGridLayout.top(height);
        int size = PlanetaryGridLayout.SIZE;
        int textY = top + size + PADDING + 2;
        SectorMap map = PlanetaryGridItem.map(held);
        PlanetMarks marks = PlanetaryGridItem.marks(held);
        Component count = Component.translatable("hud.void_reclaimer.planetary_grid", map.count());
        Component progress = marks.inProgress() > 0
                ? Component.translatable("hud.void_reclaimer.planetary_grid.in_progress", marks.inProgress()) : null;
        int textWidth = Math.max(mc.font.width(count), progress == null ? 0 : mc.font.width(progress));
        int right = left + size + PADDING;
        int lines = progress == null ? 1 : 2;
        int line = mc.font.lineHeight + 1;
        int bottom = textY + lines * line;
        boolean legend = PlanetaryGridLayout.legendShown(HudModes.current() == HudMode.FULL, bottom, line, height);
        if (legend) {
            textWidth = Math.max(textWidth, legendWidth(mc));
            bottom += PlanetaryGridLayout.LEGEND_LINES * line;
        }
        graphics.fill(Math.min(left - PADDING, right - textWidth - PADDING), top - PADDING, right, bottom, HudBackground.of(BACKDROP));
        int cell = PlanetaryGridLayout.CELL;
        for (int sector = 0; sector < Sectors.COUNT; sector++) {
            int x = PlanetaryGridLayout.cellX(sector, width);
            int y = PlanetaryGridLayout.cellY(sector, height);
            graphics.fill(x, y, x + cell, y + cell, map.isRestored(sector) ? RESTORED : RUINED);
            if (marks.isWorking(sector)) {
                fill(graphics, x, y, PlanetaryGridLayout.PLUS, IN_PROGRESS);
            }
            if (marks.hasMonolith(sector)) {
                fill(graphics, x, y, PlanetaryGridLayout.MONOLITH, GLYPH);
            }
            if (marks.hasTower(sector)) {
                fill(graphics, x, y, PlanetaryGridLayout.TOWER, GLYPH);
            }
        }
        int here = RuinedEarth.is(player.level()) ? Sectors.at(player.getBlockX(), player.getBlockZ()) : Sectors.NONE;
        if (here != Sectors.NONE) {
            graphics.renderOutline(PlanetaryGridLayout.cellX(here, width), PlanetaryGridLayout.cellY(here, height), cell, cell, HERE);
        }
        int textRight = left + size;
        graphics.drawString(mc.font, count, textRight - mc.font.width(count), textY, TEXT);
        if (progress != null) {
            graphics.drawString(mc.font, progress, textRight - mc.font.width(progress), textY + mc.font.lineHeight + 1, IN_PROGRESS);
        }
        if (legend) {
            drawLegend(graphics, mc, textRight, textY + lines * line, line);
        }
    }

    private static final Component RESTORED_WORD = Component.translatable("hud.void_reclaimer.planetary_grid.legend.restored");
    private static final Component RUINED_WORD = Component.translatable("hud.void_reclaimer.planetary_grid.legend.ruined");
    private static final Component AT_WORK_WORD = Component.translatable("hud.void_reclaimer.planetary_grid.legend.at_work");
    private static final Component MONOLITH_WORD = Component.translatable("hud.void_reclaimer.planetary_grid.legend.monolith");
    private static final Component SPIRE_WORD = Component.translatable("hud.void_reclaimer.planetary_grid.legend.spire");
    /** A legend entry's mark and the room after it, before its word. */
    private static final int MARK = PlanetaryGridLayout.LEGEND_GLYPH;
    private static final int MARK_GAP = 2;
    private static final int ENTRY_GAP = 6;

    /** The widest of the legend's three lines. */
    private static int legendWidth(Minecraft mc) {
        int entry = MARK + MARK_GAP;
        int first = 2 * entry + mc.font.width(RESTORED_WORD) + ENTRY_GAP + mc.font.width(RUINED_WORD);
        int second = entry + mc.font.width(AT_WORK_WORD);
        int third = 2 * entry + mc.font.width(MONOLITH_WORD) + ENTRY_GAP + mc.font.width(SPIRE_WORD);
        return Math.max(first, Math.max(second, third));
    }

    /**
     * The legend, right-aligned under the counts: a restored and a ruined swatch, the at-work plus, and the Monolith and Spire glyphs, each
     * in the map's own colour before its word.
     */
    private static void drawLegend(GuiGraphics graphics, Minecraft mc, int right, int top, int line) {
        int entry = MARK + MARK_GAP;
        int y = top;
        int x = right - (2 * entry + mc.font.width(RESTORED_WORD) + ENTRY_GAP + mc.font.width(RUINED_WORD));
        x = swatch(graphics, mc, x, y, RESTORED, RESTORED_WORD) + ENTRY_GAP;
        swatch(graphics, mc, x, y, RUINED, RUINED_WORD);
        y += line;
        glyph(graphics, mc, right - entry - mc.font.width(AT_WORK_WORD), y, PlanetaryGridLayout.PLUS, IN_PROGRESS, AT_WORK_WORD);
        y += line;
        x = right - (2 * entry + mc.font.width(MONOLITH_WORD) + ENTRY_GAP + mc.font.width(SPIRE_WORD));
        x = glyph(graphics, mc, x, y, PlanetaryGridLayout.MONOLITH, GLYPH, MONOLITH_WORD) + ENTRY_GAP;
        glyph(graphics, mc, x, y, PlanetaryGridLayout.TOWER, GLYPH, SPIRE_WORD);
    }

    /** A square of a cell's colour, then its word; returns where the word ends. */
    private static int swatch(GuiGraphics graphics, Minecraft mc, int x, int y, int colour, Component word) {
        graphics.fill(x, y, x + MARK, y + MARK, colour);
        graphics.drawString(mc.font, word, x + MARK + MARK_GAP, y, TEXT);
        return x + MARK + MARK_GAP + mc.font.width(word);
    }

    /** A cell's glyph, cropped to its own box and made smaller to fit the line if it must, then its word; returns where the word ends. */
    private static int glyph(GuiGraphics graphics, Minecraft mc, int x, int y, List<int[]> rects, int colour, Component word) {
        int[] box = PlanetaryGridLayout.bounds(rects);
        float scale = PlanetaryGridLayout.legendScale(rects);
        graphics.pose().pushPose();
        graphics.pose().translate(x + (MARK - (box[2] - box[0]) * scale) / 2f, y + (MARK - (box[3] - box[1]) * scale), 0f);
        graphics.pose().scale(scale, scale, 1f);
        for (int[] r : rects) {
            graphics.fill(r[0] - box[0], r[1] - box[1], r[2] - box[0], r[3] - box[1], colour);
        }
        graphics.pose().popPose();
        graphics.drawString(mc.font, word, x + MARK + MARK_GAP, y, TEXT);
        return x + MARK + MARK_GAP + mc.font.width(word);
    }

    /** Fills a cell's glyph, given as rectangles relative to the cell at {@code x}, {@code y}. */
    private static void fill(GuiGraphics graphics, int x, int y, List<int[]> rects, int color) {
        for (int[] r : rects) {
            graphics.fill(x + r[0], y + r[1], x + r[2], y + r[3], color);
        }
    }

    private static ItemStack gridIn(ItemStack main, ItemStack off) {
        if (main.has(ModDataComponents.PLANET_SECTORS.get())) {
            return main;
        }
        return off.has(ModDataComponents.PLANET_SECTORS.get()) ? off : null;
    }
}
