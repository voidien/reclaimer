package com.voidreclaimer.client.hud;

import com.mojang.math.Axis;
import com.voidreclaimer.ClientConfig;
import com.voidreclaimer.client.screen.Kit;
import com.voidreclaimer.earth.RuinedEarth;
import com.voidreclaimer.client.input.ClientPilotController;
import java.util.ArrayList;
import com.voidreclaimer.flight.FlightSettings;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.ship.Attitude;
import com.voidreclaimer.ship.HelmBlockEntity;
import com.voidreclaimer.ship.Prograde;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Vector3d;

/**
 * The pilot's HUD while sitting at a Helm: speed, the two holds and the steering mode, the thrusters' reach each way in words, fuel
 * and energy across the ship's thrusters, and an attitude indicator. Everything but the player's own settings comes from the Helm's
 * readout, sent each tick.
 * The rows go in the stack right of the hotbar ({@link #pieces}, docs/design/ui.md, "HUD slots"); this layer draws the
 * attitude indicator left of the hotbar. Drawn only through {@link GuiGraphics}, so it survives the performance mods.
 */
public final class PilotHudLayer {
    private static final int COLOR_NORMAL = Kit.TEXT & 0xFFFFFF;
    private static final int COLOR_DIM = Kit.DIM & 0xFFFFFF;
    private static final int COLOR_PARTLY = 0x4FA0B8;
    private static final int COLOR_WARNING = Kit.CRITICAL & 0xFFFFFF;
    private static final int COLOR_CAUTION = Kit.CAUTION & 0xFFFFFF;
    private static final int COLOR_SKY = 0xA02C5A8C;
    private static final int COLOR_GROUND = 0xA06B4A2B;
    private static final int COLOR_LINE = Kit.TEXT;
    /** Height of a text row. */
    private static final int ROW = HudPiece.ROW;
    /** Between a group's word and its letters, and between two letters. */
    static final int LABEL_GAP = 3;
    /** Between two groups in an axis row, wider so the groups read apart. */
    static final int GROUP_GAP = 7;
    /** Half the attitude box, in pixels, and how many pixels a degree of pitch moves the horizon. */
    static final int ATTITUDE_HALF = HudSlots.ATTITUDE_HALF;
    static final double PIXELS_PER_DEGREE = 0.5;
    /** A thruster axis counts as covered from this fraction of a full push. */
    static final double COVERED = 0.5;
    /**
     * The ways the thrusters push, a word each, by their index in the readout's {@code move}: forward, back, right, left, up, down.
     */
    static final Group[] MOVE = {word("forward", 0), word("back", 1), word("left", 3), word("right", 2), word("up", 4), word("down", 5)};
    /**
     * The ways they turn, an axis word then its two ways, by their index in the readout's {@code turn}: roll right, roll left, nose up,
     * nose down, yaw left, yaw right.
     */
    static final Group[] TURN = {
            new Group("roll", new String[] {"turn_left", "turn_right"}, new int[] {1, 0}),
            new Group("pitch", new String[] {"nose_up", "nose_down"}, new int[] {2, 3}),
            new Group("yaw", new String[] {"turn_left", "turn_right"}, new int[] {4, 5})};
    /** The short forms where the words take more than {@link #AXIS_ROWS} rows: a code each way, in pairs ("F B", "RL RR"). */
    static final Group[] MOVE_SHORT = {codes(0, 1, "forward", "back"), codes(3, 2, "left", "right"), codes(4, 5, "up", "down")};
    static final Group[] TURN_SHORT = {codes(1, 0, "roll_left", "roll_right"), codes(2, 3, "pitch_up", "pitch_down"),
            codes(4, 5, "yaw_left", "yaw_right")};
    /** The most rows an axis row takes in words; past that it shows its short form. */
    static final int AXIS_ROWS = 2;

    /**
     * One group of an axis row: a word ({@code hud.void_reclaimer.pilot.<word>}, or none when empty), then a letter for each way, each
     * lit by the thrusters' reach that way ({@code axes}, indices into the readout). A group with no letters is one way, and its word is
     * lit by it.
     */
    record Group(String word, String[] letters, int[] axes) {
        /** The group's texts in reading order, the word first: the lang keys under {@code hud.void_reclaimer.pilot.}. */
        List<String> texts() {
            List<String> texts = new ArrayList<>();
            if (!word.isEmpty()) {
                texts.add(word);
            }
            texts.addAll(List.of(letters));
            return texts;
        }
    }

    private static Group word(String word, int axis) {
        return new Group(word, new String[0], new int[] {axis});
    }

    private static Group codes(int firstAxis, int secondAxis, String first, String second) {
        return new Group("", new String[] {first + ".short", second + ".short"}, new int[] {firstAxis, secondAxis});
    }

    private PilotHudLayer() {}

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (mc.options.hideGui || player == null || !ClientPilotController.isPiloting(player)) {
            return;
        }
        HelmBlockEntity.Readout readout = ClientPilotController.readout();
        attitude(graphics, mc.font, HudSlots.attitudeX(graphics.guiWidth()), HudSlots.attitudeY(graphics.guiHeight()), readout);
    }

    /**
     * The pilot's rows for the stack right of the hotbar, lowest first, each against the screen's right edge: which ways the thrusters
     * can turn, which ways they can push, how many there are, the ship's supplies, the two holds, the steering mode, the speed or why
     * there is none, on Earth the vertical speed, then the hull row while the vessel's load nears its limit, or else the key that gets up
     * from the seat (not while the gravity felt shows, which takes its place).
     * An axis row wider than {@code room} breaks between its groups.
     */
    static void pieces(Minecraft mc, int room, List<HudPiece> out) {
        LocalPlayer player = mc.player;
        if (player == null || !ClientPilotController.isPiloting(player)) {
            return;
        }
        HelmBlockEntity.Readout readout = ClientPilotController.readout();
        FlightSettings settings = player.getData(ModAttachments.FLIGHT_SETTINGS);
        Font font = mc.font;
        axes(font, TURN, TURN_SHORT, readout.turn(), room, out);
        axes(font, MOVE, MOVE_SHORT, readout.move(), room, out);
        out.add(HudPiece.right(Component.translatable("hud.void_reclaimer.pilot.thrusters", readout.thrusters()), COLOR_NORMAL));
        // Supplies: only the kinds the ship carries.
        if (readout.energyCapacity() > 0) {
            out.add(supply(room, "hud.void_reclaimer.pilot.energy", readout.energy(), readout.energyCapacity()));
        }
        if (readout.fuelCapacity() > 0) {
            out.add(supply(room, "hud.void_reclaimer.pilot.fuel", readout.fuel(), readout.fuelCapacity()));
        }
        holds(font, room, settings.rcsLock(), settings.dampener(), out);
        // How the ship steers: with the mouse's movement, or to where the pilot looks.
        String steering = settings.aimSteering() ? "hud.void_reclaimer.pilot.steer_aim" : "hud.void_reclaimer.pilot.steer_mouse";
        out.add(HudPiece.fitted(room, COLOR_NORMAL, true, Component.translatable(steering), Component.translatable(steering + ".short")));
        // Speed, or why there is none.
        if (!readout.onShip()) {
            out.add(HudPiece.fitted(room, COLOR_WARNING, true, Component.translatable("hud.void_reclaimer.pilot.no_ship"),
                    Component.translatable("hud.void_reclaimer.pilot.no_ship.short")));
        } else if (readout.thrusters() == 0) {
            out.add(HudPiece.fitted(room, COLOR_WARNING, true, Component.translatable("hud.void_reclaimer.pilot.no_thrusters"),
                    Component.translatable("hud.void_reclaimer.pilot.no_thrusters.short")));
        } else {
            // At the Helm's cap the keys add no speed, so the row says the cap holds it, not the thrusters.
            out.add(HudPiece.fitted(room, readout.atCap() ? COLOR_CAUTION : COLOR_NORMAL, true, speedForms(readout).toArray(Component[]::new)));
        }
        // One row for two things that never matter together. On Earth, how fast the ship climbs or sinks: there is a ground to meet
        // there. Elsewhere, far from the world's centre, that a vessel's place is kept in coarser and coarser steps: a note first, then
        // a warning (the owner's answer of 2026-11-11). Earth's sectors lie near its centre, and a row of its own for each would not fit
        // the smallest screen (HudSlotsTest).
        if (readout.onShip() && player.level().dimension() == RuinedEarth.DIMENSION) {
            Vector3d way = ProgradeLayer.way(mc, player, readout, 1.0f);
            if (way != null) {
                String vertical = Prograde.vertical(way.y);
                out.add(HudPiece.fitted(room, COLOR_NORMAL, true, Component.translatable("hud.void_reclaimer.pilot.vertical", vertical),
                        Component.translatable("hud.void_reclaimer.pilot.vertical.short", vertical)));
            }
        } else if (readout.onShip()) {
            // In a black hole's reach its row takes the far-out row's place: its pull is the danger there (black holes Phase 2), and one
            // more row would not fit the smallest screen.
            com.voidreclaimer.network.BlackHoleNearPayload hole = ClientBlackHole.get();
            double distance = Math.sqrt(player.distanceToSqr(hole.x(), hole.y(), hole.z()));
            int near = blackHole(distance, hole.edge(), hole.reach(),
                    BlackHoleHudLine.noReturn(hole.strength(), readout.acceleration(), hole.edge(), hole.reach()));
            int farOut = farOut(player.getX(), player.getY(), player.getZ(), ClientConfig.HELM_FAR_OUT_NOTE.get(), ClientConfig.HELM_FAR_OUT_WARNING.get());
            if (near > 0) {
                // With the vessel's standing: in orbit, held, or falling into the inner band (bh5-pilot-hud-orbit); red too while the
                // pilot's own body lies in the band, measured from its box's middle as the server's wear measures it (BlackHoleBodyTides).
                double body = player.getBoundingBox().getCenter().distanceTo(new net.minecraft.world.phys.Vec3(hole.x(), hole.y(), hole.z()));
                boolean bodyWears = BlackHoleHudLine.inBand(body, BlackHoleHudLine.band(hole.band(), BlackHoleHudLine.leftAlone(player)));
                BlackHoleHudLine.PilotRow row = BlackHoleHudLine.pilotRow(readout.orbit(), near, compact(Math.max(0.0, distance - hole.edge())),
                        bodyWears);
                out.add(HudPiece.fitted(room, row.warns() ? COLOR_WARNING : COLOR_CAUTION, true, Component.translatable(row.key(), row.args()),
                        Component.translatable(row.key() + ".short", row.args())));
            } else if (farOut > 0) {
                String key = farOut > 1 ? "hud.void_reclaimer.pilot.too_far_out" : "hud.void_reclaimer.pilot.far_out";
                out.add(HudPiece.fitted(room, farOut > 1 ? COLOR_WARNING : COLOR_CAUTION, true, Component.translatable(key),
                        Component.translatable(key + ".short")));
            }
        }
        // How to get up, dim, on top: Shift is heave-down here. The key as bound, in capitals like the rows under it. While the hull row
        // warns, or the gravity felt shows, that takes this line's place: the smallest screen has room for one (HudSlots.leaveLineShows),
        // and the reminder can wait. The G-force meter stands in the warning band at the bottom left, so it never does.
        int hull = hullLevel(readout);
        if (hull != GForceWarning.NONE) {
            String load = String.format(Locale.ROOT, "%.1f", readout.hullLoad());
            String limit = String.format(Locale.ROOT, "%.1f", readout.hullLimit());
            out.add(HudPiece.fitted(room, hull == GForceWarning.CRITICAL ? COLOR_WARNING : COLOR_CAUTION, true,
                    GForceHudLine.marked(hull, Component.translatable("hud.void_reclaimer.pilot.hull_load", load, limit)),
                    GForceHudLine.marked(hull, Component.translatable("hud.void_reclaimer.pilot.hull_load.short", load))));
        } else if (HudSlots.leaveLineShows(false, GravityHudLine.shows(player))) {
            String leave = ClientPilotController.leaveKey().getTranslatedKeyMessage().getString().toUpperCase(Locale.ROOT);
            out.add(HudPiece.fitted(room, COLOR_DIM, true, leaveForms(leave, readout.parked()).toArray(Component[]::new)));
        }
    }

    /**
     * How near the vessel's blocks are to the load that wears them (n1118c-hud-ship-g): {@link GForceWarning#CAUTION} from 70% of the
     * hull's limit, {@link GForceWarning#CRITICAL} at it, as the body's meter warns; {@link GForceWarning#NONE} off a ship, before the
     * vessel is read, or while G-force wear is off (a limit of 0).
     */
    static int hullLevel(HelmBlockEntity.Readout readout) {
        return readout.onShip() ? GForceWarning.level(GForceWarning.share(readout.hullLoad(), readout.hullLimit(), 0.0, 0.0)) : GForceWarning.NONE;
    }

    /** Whether {@code player} sits at a Helm whose hull row warns, taking the stack's top line from the gravity felt. */
    static boolean hullWarns(net.minecraft.world.entity.player.Player player) {
        return player instanceof LocalPlayer local && ClientPilotController.isPiloting(local) && hullLevel(ClientPilotController.readout()) != GForceWarning.NONE;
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
    /**
     * How far out a place is, for the pilot's far-out row: 0 near enough, 1 past {@code note}, 2 past {@code warning}. The distance is the
     * place's largest coordinate, since each is rounded alone; a limit of 0 is switched off.
     */
    static int farOut(double x, double y, double z, double note, double warning) {
        double reach = Math.max(Math.abs(x), Math.max(Math.abs(y), Math.abs(z)));
        if (warning > 0.0 && reach >= warning) {
            return 2;
        }
        return note > 0.0 && reach >= note ? 1 : 0;
    }

    /**
     * The black hole row for a vessel {@code distance} blocks from a black hole's middle (black holes Phase 2): 0 out of its {@code reach}
     * (or none near, an edge of 0), 1 in it, 2 at or inside the vessel's own point of no return {@code noReturn}, where the pull beats
     * the most its thrusters can push one way (the readout's {@code acceleration}, through {@link BlackHoleHudLine#noReturn}: a vessel
     * with no working thrust is past it anywhere in the reach).
     */
    static int blackHole(double distance, double edge, double reach, double noReturn) {
        return BlackHoleHudLine.state(distance, edge, reach, noReturn);
    }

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

    /**
     * An axis row's pieces, lowest first: its groups in words on as few rows as fit in {@code room}, in reading order from the top, or
     * where the words take more than {@link #AXIS_ROWS} rows, its short form.
     */
    private static void axes(Font font, Group[] groups, Group[] shortForm, double[] coverage, int room, List<HudPiece> out) {
        int[] widths = widths(font, groups);
        if (!inWords(widths, room)) {
            groups = shortForm;
            widths = widths(font, groups);
        }
        List<int[]> rows = rows(widths, GROUP_GAP, room);
        for (int r = rows.size() - 1; r >= 0; r--) {
            out.add(axisPiece(font, groups, widths, coverage, rows.get(r)[0], rows.get(r)[1]));
        }
    }

    /** Whether an axis row's words, groups {@code widths} wide, fit on {@link #AXIS_ROWS} rows in {@code room}. */
    static boolean inWords(int[] widths, int room) {
        return rows(widths, GROUP_GAP, room).size() <= AXIS_ROWS;
    }

    private static int[] widths(Font font, Group[] groups) {
        int[] widths = new int[groups.length];
        for (int i = 0; i < groups.length; i++) {
            for (String text : groups[i].texts()) {
                widths[i] += (widths[i] > 0 ? LABEL_GAP : 0) + font.width(text(text));
            }
        }
        return widths;
    }

    /**
     * Groups {@code widths} wide broken into rows of at most {@code room}, {@code gap} between two on a row: each row as {from, to},
     * top first, each as full as it can be. A group wider than the room has a row of its own.
     */
    static List<int[]> rows(int[] widths, int gap, int room) {
        List<int[]> rows = new ArrayList<>();
        int from = 0;
        int width = 0;
        for (int i = 0; i < widths.length; i++) {
            if (i > from && width + gap + widths[i] > room) {
                rows.add(new int[] {from, i});
                from = i;
                width = 0;
            }
            width += (i > from ? gap : 0) + widths[i];
        }
        if (widths.length > 0) {
            rows.add(new int[] {from, widths.length});
        }
        return rows;
    }

    private static Component text(String key) {
        return Component.translatable("hud.void_reclaimer.pilot." + key);
    }

    /**
     * Groups {@code from} to {@code to} against the slot's right edge. A one-way group's word is lit by the ship's reach that way; an
     * axis word is lit when both its ways are covered, partly lit when either has any, and its letters are lit each by their own.
     */
    private static HudPiece axisPiece(Font font, Group[] groups, int[] widths, double[] coverage, int from, int to) {
        int rowWidth = 0;
        for (int i = from; i < to; i++) {
            rowWidth += (i > from ? GROUP_GAP : 0) + widths[i];
        }
        int width = rowWidth;
        return new HudPiece(width, ROW, (graphics, x, y, room) -> {
            int left = x + room - width;
            for (int i = from; i < to; i++) {
                Group group = groups[i];
                List<String> texts = group.texts();
                // The texts before the letters (the word, if any) take the colour of all the group's ways.
                int words = texts.size() - group.letters().length;
                int at = left;
                for (int t = 0; t < texts.size(); t++) {
                    Component text = text(texts.get(t));
                    int colour = t < words ? reachColour(coverage, group.axes()) : reachColour(coverage, group.axes()[t - words]);
                    graphics.drawString(font, text, at, y, colour);
                    at += font.width(text) + LABEL_GAP;
                }
                left += widths[i] + GROUP_GAP;
            }
        });
    }

    private static int reachColour(double[] coverage, int... axes) {
        double least = Double.MAX_VALUE;
        double most = 0;
        for (int axis : axes) {
            least = Math.min(least, coverage[axis]);
            most = Math.max(most, coverage[axis]);
        }
        return colour(least, most);
    }

    /** Lit when the least reach of a group's ways is a cover, partly lit when the most is any, dim when none. */
    static int colour(double least, double most) {
        return least >= COVERED ? COLOR_NORMAL : most > 0 ? COLOR_PARTLY : COLOR_DIM;
    }

    /** An artificial horizon in a box centred on ({@code cx}, {@code cy}): the sky and ground roll and slide with the ship. */
    static void attitude(GuiGraphics graphics, Font font, int cx, int cy, HelmBlockEntity.Readout readout) {
        Attitude attitude = readout.attitude();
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
        if (readout.onShip()) {
            // Three short rows above the box, right-aligned to it: the vessel's name or where it is docked, the heading, then pitch and
            // roll. The name takes no more room than the widest of the other two, and is cut to it.
            int room = rowRoom(cx, widestRow(font));
            List<Component> forms = vesselForms(readout);
            int[] widths = forms.stream().mapToInt(font::width).toArray();
            FormattedCharSequence name = HudPiece.cut(font, forms.get(HudPiece.firstFitting(room, widths)), room);
            Component heading = Component.translatable("hud.void_reclaimer.pilot.heading", String.format("%03d", (int) Math.round(attitude.heading()) % 360));
            Component tilt = Component.translatable("hud.void_reclaimer.pilot.tilt",
                    String.format("%+d", (int) Math.round(attitude.pitch())), String.format("%+d", (int) Math.round(attitude.roll())));
            int top = cy - half - 2 - HudSlots.ATTITUDE_ROWS * ROW;
            graphics.drawString(font, name, rowX(cx, font.width(name)), top, COLOR_NORMAL);
            graphics.drawString(font, heading, rowX(cx, font.width(heading)), top + ROW, COLOR_NORMAL);
            graphics.drawString(font, tilt, rowX(cx, font.width(tilt)), top + 2 * ROW, COLOR_NORMAL);
        }
    }

    /**
     * The speed row, its forms longest first: the speed, and at the Helm's cap "100.0 b/s AT CAP" then "100.0 CAP", so a pilot whose
     * ship stops speeding up knows the cap holds it rather than the thrusters.
     */
    static List<Component> speedForms(HelmBlockEntity.Readout readout) {
        String speed = String.format(Locale.ROOT, "%.1f", readout.speed());
        if (!readout.atCap()) {
            // Matched with another vessel, the row says so and names it, then shortens to the word, then to the speed alone (L88).
            if (readout.matched() != null) {
                Component plain = Component.translatable("hud.void_reclaimer.speed", speed);
                Component matched = Component.translatable("hud.void_reclaimer.pilot.matched.short", speed);
                return readout.matched().isBlank() ? List.of(matched, plain)
                        : List.of(Component.translatable("hud.void_reclaimer.pilot.matched", speed, readout.matched()), matched, plain);
            }
            return List.of(Component.translatable("hud.void_reclaimer.speed", speed));
        }
        return List.of(Component.translatable("hud.void_reclaimer.pilot.at_cap", speed), Component.translatable("hud.void_reclaimer.pilot.at_cap.short", speed));
    }

    /**
     * The key that gets up from the seat, its forms longest first: with the parking hold on, it says the vessel will hold still once left
     * (L88), then "EXIT", then the plain "EXIT" where even that is too wide.
     */
    static List<Component> leaveForms(String key, boolean parked) {
        Component plain = Component.translatable("hud.void_reclaimer.pilot.leave", key);
        Component exit = Component.translatable("hud.void_reclaimer.pilot.leave.short", key);
        return parked ? List.of(Component.translatable("hud.void_reclaimer.pilot.leave_parked", key),
                Component.translatable("hud.void_reclaimer.pilot.leave_parked.short", key), exit) : List.of(plain, exit);
    }

    /**
     * The row naming the vessel, its forms longest first: while a Docking Clamp holds it, "Docked: <station>", then "Docked"; otherwise
     * the vessel's name, or "Vessel" when it has none.
     */
    static List<Component> vesselForms(HelmBlockEntity.Readout readout) {
        if (readout.docked()) {
            Component docked = Component.translatable("hud.void_reclaimer.pilot.docked.short");
            return readout.dockedTo().isBlank() ? List.of(docked)
                    : List.of(Component.translatable("hud.void_reclaimer.pilot.docked", readout.dockedTo()), docked);
        }
        return List.of(readout.vessel().isBlank() ? Component.translatable("hud.void_reclaimer.pilot.vessel_unnamed") : Component.literal(readout.vessel()));
    }

    /** The widest of the rows over the attitude box that show numbers: the heading, or pitch and roll at their widest. */
    static int widestRow(Font font) {
        return Math.max(font.width(Component.translatable("hud.void_reclaimer.pilot.heading", "000")),
                font.width(Component.translatable("hud.void_reclaimer.pilot.tilt", "+90", "-180")));
    }

    /** How wide a row over the box centred on {@code cx} may be, when the widest is {@code widest}: from that row's left edge to the box's right. */
    static int rowRoom(int cx, int widest) {
        return cx + ATTITUDE_HALF + 1 - rowX(cx, widest);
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
            left = Math.min(left, rowX(cx, widestRow(font)));
        }
        return left;
    }

    /**
     * The attitude indicator's right edge: its box's, or past it while on a ship when the screen is so narrow that the widest row,
     * kept on the screen, ends right of the box. The action bar wraps short of it ({@link ActionBarClearance}).
     */
    static int attitudeRight(Font font, int guiWidth, boolean onShip) {
        return attitudeRight(HudSlots.attitudeX(guiWidth), onShip ? widestRow(font) : 0);
    }

    /** {@link #attitudeRight(Font, int, boolean)} for the box centred on {@code cx}, its widest row {@code widest} wide (0 off a ship). */
    static int attitudeRight(int cx, int widest) {
        int right = cx + ATTITUDE_HALF + 1;
        return widest > 0 ? Math.max(right, rowX(cx, widest) + widest) : right;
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
