package com.voidreclaimer.client.screen;

import com.voidreclaimer.client.hud.BlackHoleMarkLayer;
import com.voidreclaimer.client.hud.MarkerShape;
import com.voidreclaimer.network.KnownBlackHolesPayload;
import com.voidreclaimer.network.ProbeChartPayload;
import com.voidreclaimer.probe.ProbeChart;
import com.voidreclaimer.probe.ProbeMath;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/**
 * A top-down map over a Probe Launcher's screen, north up: its reach as a ring and what the player knows of, found black holes included
 * (black holes Phase 3 PR 1b), so a shot can be aimed clear of them. A click inside the ring picks a spot.
 */
final class ProbeChartView {
    private static final int MARGIN = 24;
    private static final int LARGEST = 320;
    private static final int ABOVE_SLOTS = 400;
    private static final int SHADE = 0xC0000000;
    private static final int BACK = 0xFF101820;
    private static final int GRID = 0x30FFFFFF;
    private static final int HERE = 0xFFFFFFFF;
    private static final int SHELL = 0xFF62C8FF;
    private static final int WRECK = 0xFFFFA04A;
    private static final int RING_STEPS = 720;
    private static final int MARK = 2;
    private static final int HOVER = 5;
    private static final int LINE = 10;

    private final ProbeChartPayload chart;
    private final List<ProbeChart.Point> points;
    /** The found black holes, when the launcher is in deep space with the player; none elsewhere. */
    private final List<KnownBlackHolesPayload.Known> holes;
    private final double range;
    private final int left;
    private final int top;
    private final int size;

    ProbeChartView(ProbeChartPayload chart, double range, int width, int height) {
        this.chart = chart;
        this.points = chart.marks();
        KnownBlackHolesPayload known = BlackHoleMarkLayer.known();
        this.holes = known.here() ? known.holes() : List.of();
        this.range = range;
        this.size = Math.min(LARGEST, Math.min(width, height) - 2 * MARGIN);
        this.left = (width - size) / 2;
        this.top = (height - size) / 2;
    }

    private double radius() {
        return range * ProbeChart.VIEW;
    }

    private int pixelX(double x) {
        return left + ProbeMath.chartPixel(x - chart.x(), radius(), size);
    }

    private int pixelY(double z) {
        return top + ProbeMath.chartPixel(z - chart.z(), radius(), size);
    }

    /** What is under a click, or null outside the ring. */
    @Nullable
    BlockPos pick(double mouseX, double mouseY) {
        double east = ProbeMath.chartWorld(mouseX - left, radius(), size);
        double south = ProbeMath.chartWorld(mouseY - top, radius(), size);
        return Math.sqrt(east * east + south * south) > range ? null : new BlockPos(chart.x() + (int) Math.round(east), chart.y(), chart.z() + (int) Math.round(south));
    }

    void render(GuiGraphics graphics, Font font, int mouseX, int mouseY) {
        graphics.pose().pushPose();
        graphics.pose().translate(0.0f, 0.0f, ABOVE_SLOTS);
        graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), SHADE);
        // The kit's frame round the chart: drawn first, so the chart covers the frame's inner band and only its rim and circuits show.
        Kit.frame(graphics, left, top, size, size, Math.min(Kit.MARGIN, MARGIN - 2));
        graphics.fill(left, top, left + size, top + size, BACK);
        drawGrid(graphics);
        for (int step = 0; step < RING_STEPS; step++) {
            double angle = 2.0 * Math.PI * step / RING_STEPS;
            int x = pixelX(chart.x() + Math.cos(angle) * range);
            int y = pixelY(chart.z() + Math.sin(angle) * range);
            graphics.fill(x, y, x + 1, y + 1, Kit.CYAN);
        }
        graphics.fill(pixelX(chart.x()) - MARK, pixelY(chart.z()) - MARK, pixelX(chart.x()) + MARK + 1, pixelY(chart.z()) + MARK + 1, HERE);
        ProbeChart.Point hovered = null;
        for (ProbeChart.Point point : points) {
            int x = pixelX(point.x());
            int y = pixelY(point.z());
            graphics.fill(x - MARK, y - MARK, x + MARK + 1, y + MARK + 1, colour(point.kind()));
            if (Math.abs(mouseX - x) <= HOVER && Math.abs(mouseY - y) <= HOVER) {
                hovered = point;
            }
        }
        KnownBlackHolesPayload.Known hoveredHole = null;
        for (KnownBlackHolesPayload.Known hole : holes) {
            int x = pixelX(hole.centre().x);
            int y = pixelY(hole.centre().z);
            // Only what lies on the chart: a shot's line is never longer than the reach, so one farther off cannot take it.
            if (x - MarkerShape.SIZE / 2 >= left && y - MarkerShape.SIZE / 2 >= top && x + MarkerShape.SIZE / 2 < left + size && y + MarkerShape.SIZE / 2 < top + size) {
                MarkerShape.BLACK_HOLE.draw(graphics, x, y, BlackHoleMarkLayer.COLOUR);
                if (Math.abs(mouseX - x) <= HOVER && Math.abs(mouseY - y) <= HOVER) {
                    hoveredHole = hole;
                }
            }
        }
        BlockPos spot = pick(mouseX, mouseY);
        if (hoveredHole != null) {
            graphics.drawString(font, Component.translatable("screen.void_reclaimer.probe.map.black_hole", Math.round(hoveredHole.centre().x), Math.round(hoveredHole.centre().z)),
                    left + 4, top + size - LINE, Kit.TEXT, false);
        } else if (hovered != null) {
            graphics.drawString(font, Component.translatable("screen.void_reclaimer.probe.map." + hovered.kind(), hovered.x(), hovered.z()), left + 4, top + size - LINE, Kit.TEXT, false);
        } else if (spot != null) {
            graphics.drawString(font, Component.translatable("screen.void_reclaimer.probe.map.spot", spot.getX(), spot.getZ()), left + 4, top + size - LINE, Kit.TEXT, false);
        }
        graphics.drawString(font, Component.translatable("screen.void_reclaimer.probe.map.north"), left + size / 2 - 2, top + 3, Kit.TEXT, false);
        graphics.pose().popPose();
    }

    /** Lines a thousand blocks apart, or a hundred on a short launcher's map. */
    private void drawGrid(GuiGraphics graphics) {
        int step = range >= 1_000.0 ? 1_000 : 100;
        int lines = (int) (radius() / step);
        for (int line = -lines; line <= lines; line++) {
            int x = pixelX(chart.x() + (double) line * step);
            int y = pixelY(chart.z() + (double) line * step);
            graphics.fill(x, top + 1, x + 1, top + size - 1, GRID);
            graphics.fill(left + 1, y, left + size - 1, y + 1, GRID);
        }
    }

    private static int colour(int kind) {
        return switch (kind) {
            case ProbeChart.RELAY_LIT -> Kit.OK;
            case ProbeChart.RELAY_DARK -> Kit.DIM;
            case ProbeChart.SHELL -> SHELL;
            default -> WRECK;
        };
    }
}
