package com.voidreclaimer.client.hud;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.client.input.ClientPilotController;
import com.voidreclaimer.client.screen.Kit;
import com.voidreclaimer.ship.DockingApproach;
import com.voidreclaimer.station.DockingClampBlockEntity;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/**
 * Docking mode (UI 5.3b), in the centre slot while piloting near a free Docking Clamp on another ship (the Helm's
 * {@link DockingApproach}, worked out on the server): a target on the cell in front of the clamp's face, and under the crosshair the way
 * in, top first: the station and how far the hull is from that cell, how fast it closes on the face, how fast it drifts across the way
 * in (right or left, up or down, in the Helm's frame), how far the vessel is turned and leaning against the clamp's tolerance, then
 * whether the clamp would take it on touching, or why not. Off the screen the target waits at
 * the edge in its direction, dim, like the prograde marker.
 */
public final class DockingLayer {
    public static final ResourceLocation ID = VoidReclaimer.id("docking");
    /** Four corners round a dot, 11 px square like the prograde marker, so the two read apart from each other and from the 5 px marks. */
    static final MarkerShape TARGET = MarkerShape.of("docking_target", MarkerShape.FLIGHT_SIZE,
            "###.....###",
            "#.........#",
            "#.........#",
            "...........",
            "...........",
            ".....#.....",
            "...........",
            "...........",
            "#.........#",
            "#.........#",
            "###.....###");
    /**
     * The block's first row, this far under the screen's middle: 4 px clear of the crosshair (its plate 2), and high enough that its five
     * rows end over vanilla's armour row at its highest (a huge health bar on a 240 px tall screen; HudSlotsTest).
     */
    static final int BELOW_CENTRE = 12;
    /** The block's rows: the station, the closing speed, the sideways drift, the alignment, the verdict. */
    static final int ROWS = 5;
    /**
     * The widest a row is drawn, 188 px: the hotbar and the gaps either side of it less 2 px each way, so the block never reaches the
     * pilot's tall stack right of the hotbar. A longer row (a station's long name) is cut. Every built-in row fits (DockingLayerTest).
     */
    static final int WIDEST = 2 * (HudSlots.HOTBAR_HALF + HudSlots.BESIDE_HOTBAR) - 4;
    /**
     * Under this, in blocks a second, the hull is holding still against the face rather than backing off, and holding still across the
     * way in rather than drifting.
     */
    static final double BACKING_OFF = 0.05;
    private static final int COLOR = Kit.TEXT;
    private static final int COLOR_DIM = Kit.DIM;
    private static final int MARGIN = 24;
    private static final int BOTTOM_MARGIN = 72;

    private DockingLayer() {}

    /** One row of the block: its text, a shorter form for a small screen (the same when it has none), and its colour. */
    record Row(Component text, Component shortText, int colour) {
        Row(Component text, int colour) {
            this(text, text, colour);
        }

        /** The form drawn in {@code room} px: the full one when it fits, else the short one (cut, if even that is too wide). */
        Component in(Font font, int room) {
            return font.width(text) <= room ? text : shortText;
        }
    }

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        if (!shows(mc)) {
            return;
        }
        DockingApproach approach = ClientPilotController.readout().approach();
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        Font font = mc.font;
        int room = room(width, height, PilotHudLayer.widestRow(font));
        List<Row> rows = rows(approach);
        List<net.minecraft.util.FormattedCharSequence> shown = new java.util.ArrayList<>();
        int widest = 0;
        for (Row row : rows) {
            var line = HudPiece.cut(font, row.in(font, room), room);
            shown.add(line);
            widest = Math.max(widest, font.width(line));
        }
        // The kit 3 plate behind the rows, so they read over a bright clamp or a sun (the UI redo); its alpha in its own colour.
        int[] plate = plate(width, height, widest);
        HudPlate.draw(graphics, plate[0] + HudPlate.PAD, plate[1] + HudPlate.PAD, plate[2] - HudPlate.PAD, plate[3] - HudPlate.PAD);
        // The marks' labels keep off the block (a station's name would land on its first row); the marks themselves stay on their
        // targets, as for Jade's box: the clamp's front is often just under the crosshair.
        HudKeepOut.claimForLabels("docking", graphics, plate[0], plate[1], plate[2], plate[3]);
        int y = top(height);
        for (int i = 0; i < rows.size(); i++) {
            graphics.drawString(font, shown.get(i), width / 2 - font.width(shown.get(i)) / 2, y, rows.get(i).colour());
            y += HudPiece.ROW;
        }
        // The target last, over the rows: close in, the clamp's front cell is often just under the crosshair, where the block is. Text is
        // batched and drawn after fills, so the rows go out first.
        graphics.flush();
        Camera camera = mc.gameRenderer.getMainCamera();
        Vec3 toward = approach.point().subtract(camera.getPosition());
        if (toward.lengthSqr() > 1.0e-6) {
            ScreenProjection.Point point = ScreenProjection.project(camera, toward.normalize(), HudFov.current(), width, height, MARGIN,
                    BOTTOM_MARGIN);
            point = HudKeepOut.clear(point);
            TARGET.draw(graphics, point.x(), point.y(), point.onScreen() ? targetColour(approach) : COLOR_DIM);
        }
    }

    /**
     * How wide the block's rows may be: {@link #WIDEST}, but on a small screen (under 382 x 304 GUI px), where the pilot's rows over the
     * attitude box are pushed right by the screen's edge and stand beside the block, only the room between them and the middle, both
     * sides alike. {@code widestAttitudeRow} is the widest of those rows ({@link PilotHudLayer#widestRow}).
     */
    static int room(int width, int height, int widestAttitudeRow) {
        int room = Math.min(WIDEST, width - 2 * MARGIN);
        if (top(height) + ROWS * HudPiece.ROW > HudSlots.attitudeTop(height, true)) {
            int rowsRight = Math.max(HudSlots.attitudeX(width) + HudSlots.ATTITUDE_HALF + 1, HudSlots.EDGE + widestAttitudeRow);
            room = Math.min(room, 2 * (width / 2 - rowsRight) - 4);
        }
        return Math.max(0, room);
    }

    /**
     * The block's plate as {x0, y0, x1, y1} (x1 and y1 not included), its {@link HudPlate#PAD} taken in: round rows at most
     * {@code widest} px wide, centred, from {@link HudPlate#PAD} over the first row to {@link #bottom}, so the block keeps the place the
     * action bar and the hint card make room for and stays clear of the crosshair.
     */
    static int[] plate(int width, int height, int widest) {
        int x0 = width / 2 - widest / 2;
        // A pixel more on the right for the text's shadow.
        return new int[] {x0 - HudPlate.PAD, top(height) - HudPlate.PAD, x0 + widest + 1 + HudPlate.PAD, bottom(height)};
    }

    /** Whether the block is drawn this frame: at a Helm, with a clamp's way in ahead, the GUI and the debug screen not over it. */
    static boolean shows(Minecraft mc) {
        return !mc.options.hideGui && !mc.getDebugOverlay().showDebugScreen() && mc.player instanceof LocalPlayer player
                && ClientPilotController.isPiloting(player) && ClientPilotController.readout().approach() != null;
    }

    /** Where the block's first row goes on a screen {@code height} GUI px tall. */
    static int top(int height) {
        return height / 2 + BELOW_CENTRE;
    }

    /** The bottom edge of the block's last row. */
    static int bottom(int height) {
        return top(height) + ROWS * HudPiece.ROW;
    }

    /** The block's rows, top first. */
    static List<Row> rows(DockingApproach a) {
        String distance = one(a.distance());
        Component station = a.station().isBlank() ? Component.translatable("hud.void_reclaimer.docking.clamp", distance)
                : Component.translatable("hud.void_reclaimer.docking.station", a.station(), distance);
        Component closing = a.closing() < -BACKING_OFF
                ? Component.translatable("hud.void_reclaimer.docking.backing_off", one(-a.closing()))
                : Component.translatable("hud.void_reclaimer.docking.closing", one(Math.max(0.0, a.closing())));
        Component align = Component.translatable("hud.void_reclaimer.docking.align", whole(a.yaw()), whole(a.level()), whole(a.tolerance()));
        boolean aligned = aligned(a);
        return List.of(new Row(station, COLOR), new Row(closing, COLOR), drift(a), new Row(align, aligned ? COLOR : Kit.CAUTION),
                new Row(Component.translatable(verdict(a)), verdictColour(a)));
    }

    /**
     * The sideways drift row: the vessel's speed across the way in, from the approach's {@code drift} (right, then up, in the Helm's
     * frame, as CC's {@code getApproach()} gives them; forward is the closing row's). Each axis says which way it goes and how fast; the
     * short form names the ways by a letter, as the pilot's axis rows do. "NO SIDEWAYS DRIFT" while both are under {@link #BACKING_OFF}.
     */
    static Row drift(DockingApproach a) {
        double right = a.drift().length > 1 ? a.drift()[1] : 0.0;
        double up = a.drift().length > 2 ? a.drift()[2] : 0.0;
        if (Math.abs(right) < BACKING_OFF && Math.abs(up) < BACKING_OFF) {
            return new Row(Component.translatable("hud.void_reclaimer.docking.drift_none"), COLOR);
        }
        // A way under the dead band reads as right or up at 0.0, never as a sign flickering on noise.
        String side = right <= -BACKING_OFF ? "hud.void_reclaimer.pilot.left" : "hud.void_reclaimer.pilot.right";
        String rise = up <= -BACKING_OFF ? "hud.void_reclaimer.pilot.down" : "hud.void_reclaimer.pilot.up";
        double across = Math.abs(right) < BACKING_OFF ? 0.0 : Math.abs(right);
        double rising = Math.abs(up) < BACKING_OFF ? 0.0 : Math.abs(up);
        return new Row(driftText(side, across, rise, rising, ""), driftText(side, across, rise, rising, ".short"), COLOR);
    }

    private static Component driftText(String side, double right, String rise, double up, String form) {
        return Component.translatable("hud.void_reclaimer.docking.drift", Component.translatable(side + form), one(right),
                Component.translatable(rise + form), one(up));
    }

    /** Whether the vessel is turned and leaning within the clamp's tolerance. */
    static boolean aligned(DockingApproach a) {
        return a.yaw() <= a.tolerance() && a.level() <= a.tolerance();
    }

    /**
     * The block's last row, a lang key: why the clamp turned the vessel away in the last two seconds, else what it still needs (power,
     * then the end of a hold from a release by hand, then a clear face, then lining up), else ready.
     */
    static String verdict(DockingApproach a) {
        return switch (a.refused()) {
            case MISALIGNED -> "hud.void_reclaimer.docking.refused_misaligned";
            case BLOCKED -> "hud.void_reclaimer.docking.refused_blocked";
            default -> !a.powered() ? "hud.void_reclaimer.docking.unpowered"
                    : a.heldOff() ? "hud.void_reclaimer.docking.held_off"
                    : !a.faceClear() ? "hud.void_reclaimer.docking.face_blocked"
                    : !a.ready() ? "hud.void_reclaimer.docking.line_up"
                    : "hud.void_reclaimer.docking.ready";
        };
    }

    /** The verdict's colour: red for a refusal, green when ready, amber for what is still needed. */
    static int verdictColour(DockingApproach a) {
        if (refused(a)) {
            return Kit.CRITICAL;
        }
        return a.ready() ? Kit.OK : Kit.CAUTION;
    }

    /** Whether the clamp turned the vessel away in the last two seconds. */
    static boolean refused(DockingApproach a) {
        return a.refused() == DockingClampBlockEntity.Status.MISALIGNED || a.refused() == DockingClampBlockEntity.Status.BLOCKED;
    }

    /** The target's colour on the screen: as the verdict's, but cyan while something is still needed, like the pilot's other marks. */
    static int targetColour(DockingApproach a) {
        int verdict = verdictColour(a);
        return verdict == Kit.CAUTION ? COLOR : verdict;
    }

    private static String one(double value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }

    private static String whole(double degrees) {
        return Long.toString(Math.round(degrees));
    }
}
