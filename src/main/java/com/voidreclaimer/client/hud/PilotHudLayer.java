package com.voidreclaimer.client.hud;

import com.mojang.math.Axis;
import com.voidreclaimer.ClientConfig;
import com.voidreclaimer.client.input.ClientPilotController;
import com.voidreclaimer.flight.FlightSettings;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.ship.Attitude;
import com.voidreclaimer.ship.HelmBlockEntity;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;

/**
 * The pilot's HUD while sitting at a Helm: speed and the two holds, the thrusters' reach on each axis, fuel and energy
 * across the ship's thrusters, and an attitude indicator. Everything comes from the Helm's readout, sent each tick.
 * The rows go in the stack right of the hotbar ({@link #pieces}, docs/design/ui.md, "HUD slots"); this layer draws the
 * attitude indicator left of the hotbar. Drawn only through {@link GuiGraphics}, so it survives the performance mods.
 */
public final class PilotHudLayer {
    private static final int COLOR_NORMAL = 0x9FE8FF;
    private static final int COLOR_DIM = 0x6F8A99;
    private static final int COLOR_PARTLY = 0x4FA0B8;
    private static final int COLOR_WARNING = 0xFF5050;
    private static final int COLOR_CAUTION = 0xFFB040;
    private static final int COLOR_SKY = 0xA02C5A8C;
    private static final int COLOR_GROUND = 0xA06B4A2B;
    private static final int COLOR_LINE = 0xFFE8F4FF;
    /** Height of a text row. */
    private static final int ROW = HudPiece.ROW;
    /** Between two labels in an axis row. */
    static final int LABEL_GAP = 3;
    /** Half the attitude box, in pixels, and how many pixels a degree of pitch moves the horizon. */
    static final int ATTITUDE_HALF = HudSlots.ATTITUDE_HALF;
    static final double PIXELS_PER_DEGREE = 0.5;
    /** A thruster axis counts as covered from this fraction of a full push. */
    static final double COVERED = 0.5;
    private static final String[] MOVE_LABELS = {"F", "B", "R", "L", "U", "D"};
    private static final String[] TURN_LABELS = {"RR", "RL", "NU", "ND", "YL", "YR"};

    private PilotHudLayer() {}

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (mc.options.hideGui || player == null || !ClientPilotController.isPiloting(player)) {
            return;
        }
        HelmBlockEntity.Readout readout = ClientPilotController.readout();
        attitude(graphics, mc.font, HudSlots.attitudeX(graphics.guiWidth()), HudSlots.attitudeY(graphics.guiHeight()), readout.attitude(), readout.onShip());
    }

    /**
     * The pilot's rows for the stack right of the hotbar, lowest first, each against the screen's right edge: which ways the thrusters
     * can turn, which ways they can push, how many there are, the ship's supplies, the two holds, the speed or why there is none, then
     * the key that gets up from the seat.
     * An axis row wider than {@code room} wraps into two.
     */
    static void pieces(Minecraft mc, int room, List<HudPiece> out) {
        LocalPlayer player = mc.player;
        if (player == null || !ClientPilotController.isPiloting(player)) {
            return;
        }
        HelmBlockEntity.Readout readout = ClientPilotController.readout();
        FlightSettings settings = player.getData(ModAttachments.FLIGHT_SETTINGS);
        Font font = mc.font;
        axes(font, TURN_LABELS, readout.turn(), room, out);
        axes(font, MOVE_LABELS, readout.move(), room, out);
        out.add(HudPiece.right(Component.translatable("hud.void_reclaimer.pilot.thrusters", readout.thrusters()), COLOR_NORMAL));
        // Supplies: only the kinds the ship carries.
        if (readout.energyCapacity() > 0) {
            out.add(supply(room, "hud.void_reclaimer.pilot.energy", readout.energy(), readout.energyCapacity()));
        }
        if (readout.fuelCapacity() > 0) {
            out.add(supply(room, "hud.void_reclaimer.pilot.fuel", readout.fuel(), readout.fuelCapacity()));
        }
        holds(font, room, settings.rcsLock(), settings.dampener(), out);
        // Speed, or why there is none.
        if (!readout.onShip()) {
            out.add(HudPiece.fitted(room, COLOR_WARNING, true, Component.translatable("hud.void_reclaimer.pilot.no_ship"),
                    Component.translatable("hud.void_reclaimer.pilot.no_ship.short")));
        } else if (readout.thrusters() == 0) {
            out.add(HudPiece.fitted(room, COLOR_WARNING, true, Component.translatable("hud.void_reclaimer.pilot.no_thrusters"),
                    Component.translatable("hud.void_reclaimer.pilot.no_thrusters.short")));
        } else {
            out.add(HudPiece.right(Component.translatable("hud.void_reclaimer.speed", String.format("%.1f", readout.speed())), COLOR_NORMAL));
        }
        // How to get up, dim, on top: Shift is heave-down here. The key as bound, in capitals like the rows under it.
        String leave = ClientPilotController.leaveKey().getTranslatedKeyMessage().getString().toUpperCase(Locale.ROOT);
        out.add(HudPiece.fitted(room, COLOR_DIM, true, Component.translatable("hud.void_reclaimer.pilot.leave", leave),
                Component.translatable("hud.void_reclaimer.pilot.leave.short", leave)));
    }

    /**
     * The two holds: the RCS lock's row and the dampener's, each lit while on, or where the two don't both fit in {@code room}, one row
     * "RCS DMP" with each word lit while its hold is on.
     */
    private static void holds(Font font, int room, boolean rcs, boolean dampener, List<HudPiece> out) {
        Component rcsRow = Component.translatable(rcs ? "hud.void_reclaimer.pilot.rcs_on" : "hud.void_reclaimer.pilot.rcs_off");
        Component dampenerRow = Component.translatable(dampener ? "hud.void_reclaimer.dampener_on" : "hud.void_reclaimer.dampener_off");
        if (Math.max(font.width(rcsRow), font.width(dampenerRow)) <= room) {
            out.add(HudPiece.right(rcsRow, rcs ? COLOR_NORMAL : COLOR_DIM));
            out.add(HudPiece.right(dampenerRow, dampener ? COLOR_NORMAL : COLOR_DIM));
            return;
        }
        Component joined = Component.translatable("hud.void_reclaimer.pilot.holds",
                Component.translatable("hud.void_reclaimer.pilot.rcs").withStyle(style -> style.withColor(rcs ? COLOR_NORMAL : COLOR_DIM)),
                Component.translatable("hud.void_reclaimer.pilot.dampener").withStyle(style -> style.withColor(dampener ? COLOR_NORMAL : COLOR_DIM)));
        out.add(HudPiece.right(joined, COLOR_DIM));
    }

    /**
     * A tank's row: amber and marked LOW before it runs dry, so a pilot has time to do something about it, and red once it has. Where
     * the amounts don't fit in {@code room} it shows the share left ("ENERGY 19%"), and drops the LOW mark before the share.
     */
    private static HudPiece supply(int room, String key, double now, double full) {
        Component line = Component.translatable(key, compact(now), compact(full));
        Component share = Component.translatable(key + ".short", percent(now, full));
        if (now <= 0) {
            return HudPiece.fitted(room, COLOR_WARNING, true, line, share);
        }
        if (runningLow(now, full, ClientConfig.HELM_LOW_SUPPLY.get())) {
            return HudPiece.fitted(room, COLOR_CAUTION, true, Component.translatable("hud.void_reclaimer.pilot.low", line),
                    Component.translatable("hud.void_reclaimer.pilot.low", share), share);
        }
        return HudPiece.fitted(room, COLOR_NORMAL, true, line, share);
    }

    /** The whole percent of {@code full} that {@code now} is, rounded down: 1 while any is left, and 100 only when full. */
    static int percent(double now, double full) {
        if (now <= 0 || full <= 0) {
            return 0;
        }
        if (now >= full) {
            return 100;
        }
        return Math.max(1, Math.min(99, (int) Math.floor(now * 100.0 / full)));
    }

    /** Whether {@code now} of {@code full} is under the share {@code low} and not yet gone. */
    static boolean runningLow(double now, double full, double low) {
        return now > 0 && now < full * low;
    }

    /** An axis row's pieces, lowest first: the whole row, or when wider than {@code room} its second half under its first. */
    private static void axes(Font font, String[] labels, double[] coverage, int room, List<HudPiece> out) {
        int upper = upperLabels(labelsWidth(font, labels, 0, labels.length), labels.length, room);
        if (upper == 0) {
            out.add(axisPiece(font, labels, coverage, 0, labels.length));
            return;
        }
        out.add(axisPiece(font, labels, coverage, upper, labels.length));
        out.add(axisPiece(font, labels, coverage, 0, upper));
    }

    /** How many of a row's {@code labels} go on a row over it: none when the row fits in {@code room}, otherwise the first half. */
    static int upperLabels(int rowWidth, int labels, int room) {
        return rowWidth <= room ? 0 : labels / 2;
    }

    private static int labelsWidth(Font font, String[] labels, int from, int to) {
        int width = 0;
        for (int i = from; i < to; i++) {
            width += font.width(labels[i]) + (i > from ? LABEL_GAP : 0);
        }
        return width;
    }

    /** Labels {@code from} to {@code to} against the slot's right edge, lit where the ship has a thruster for them. */
    private static HudPiece axisPiece(Font font, String[] labels, double[] coverage, int from, int to) {
        return new HudPiece(labelsWidth(font, labels, from, to), ROW, (graphics, x, y, room) -> {
            int right = x + room;
            for (int i = to - 1; i >= from; i--) {
                right -= font.width(labels[i]);
                int color = coverage[i] >= COVERED ? COLOR_NORMAL : coverage[i] > 0 ? COLOR_PARTLY : COLOR_DIM;
                graphics.drawString(font, labels[i], right, y, color);
                right -= LABEL_GAP;
            }
        });
    }

    /** An artificial horizon in a box centred on ({@code cx}, {@code cy}): the sky and ground roll and slide with the ship. */
    static void attitude(GuiGraphics graphics, Font font, int cx, int cy, Attitude attitude, boolean onShip) {
        int half = ATTITUDE_HALF;
        graphics.fill(cx - half - 1, cy - half - 1, cx + half + 1, cy + half + 1, 0xC0101820);
        graphics.enableScissor(cx - half, cy - half, cx + half, cy + half);
        graphics.pose().pushPose();
        graphics.pose().translate(cx, cy, 0);
        // The world turns the other way from the ship: the view rolls right, the horizon rolls left on screen.
        graphics.pose().mulPose(Axis.ZP.rotationDegrees((float) -attitude.roll()));
        int horizon = (int) Math.round(attitude.pitch() * PIXELS_PER_DEGREE);
        int reach = half * 2;
        graphics.fill(-reach, -reach + horizon, reach, horizon, COLOR_SKY);
        graphics.fill(-reach, horizon, reach, reach + horizon, COLOR_GROUND);
        graphics.fill(-reach, horizon, reach, horizon + 1, COLOR_LINE);
        graphics.pose().popPose();
        graphics.disableScissor();
        // The ship's own symbol stays put: a wing each side and a dot in the middle.
        graphics.fill(cx - half + 3, cy, cx - 4, cy + 1, COLOR_LINE);
        graphics.fill(cx + 4, cy, cx + half - 3, cy + 1, COLOR_LINE);
        graphics.fill(cx - 1, cy - 1, cx + 1, cy + 1, COLOR_LINE);
        if (onShip) {
            // Two short rows above the box, right-aligned to it: the heading, then pitch and roll.
            Component heading = Component.translatable("hud.void_reclaimer.pilot.heading", String.format("%03d", (int) Math.round(attitude.heading()) % 360));
            Component tilt = Component.translatable("hud.void_reclaimer.pilot.tilt",
                    String.format("%+d", (int) Math.round(attitude.pitch())), String.format("%+d", (int) Math.round(attitude.roll())));
            int top = cy - half - 2 - HudSlots.ATTITUDE_ROWS * ROW;
            graphics.drawString(font, heading, rowX(cx, font.width(heading)), top, COLOR_NORMAL);
            graphics.drawString(font, tilt, rowX(cx, font.width(tilt)), top + ROW, COLOR_NORMAL);
        }
    }

    /** Where a row over the attitude box starts: right-aligned to the box centred on {@code cx}, kept on the screen. */
    static int rowX(int cx, int width) {
        return Math.max(HudSlots.EDGE, cx + ATTITUDE_HALF + 1 - width);
    }

    /** The attitude indicator's left edge: its box's, or its widest row's while on a ship. The chat rises over it ({@link ChatClearance}). */
    static int attitudeLeft(Font font, int guiWidth, boolean onShip) {
        int cx = HudSlots.attitudeX(guiWidth);
        int left = cx - ATTITUDE_HALF - 1;
        if (onShip) {
            int widest = Math.max(font.width(Component.translatable("hud.void_reclaimer.pilot.heading", "000")),
                    font.width(Component.translatable("hud.void_reclaimer.pilot.tilt", "+90", "-180")));
            left = Math.min(left, rowX(cx, widest));
        }
        return left;
    }

    /** 1234 -> "1.2k", 1234567 -> "1.2M"; small numbers stay whole. */
    static String compact(double value) {
        if (value >= 1_000_000) {
            return String.format("%.1fM", value / 1_000_000);
        }
        if (value >= 10_000) {
            return String.format("%.0fk", value / 1_000);
        }
        if (value >= 1_000) {
            return String.format("%.1fk", value / 1_000);
        }
        return String.format("%.0f", value);
    }
}
