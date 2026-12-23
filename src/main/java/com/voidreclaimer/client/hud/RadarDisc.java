package com.voidreclaimer.client.hud;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.client.ClientResets;
import com.voidreclaimer.client.screen.Kit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * The HUD Link Mk II's radar disc (docs/design/ui.md, "HUD Link Mk II: navigation"): a plane seen from behind and above, turned with the
 * view, you in its middle and what is ahead towards its top. Each contact ({@link ContactLayer#seen}) is a blip of its kind's shape in the
 * colour of its time to impact, on a stalk up or down from the plane to its height. How far the disc reaches grows with your speed
 * ({@link #range}); a contact beyond it stands dim on the rim. The top piece of the vessel's cluster ({@link RightOfHotbarLayer}), hidden
 * alone by its own id, and there only while there is a contact and room for it ({@link #fits}).
 */
public final class RadarDisc {
    public static final ResourceLocation ID = VoidReclaimer.id("radar");
    /** The plane's half width and half height as drawn, in GUI pixels. */
    static final int HALF_WIDTH = 28;
    static final int HALF_HEIGHT = 12;
    /** The longest stalk: a contact the whole range over or under the plane. */
    static final int STALK = 14;
    static final int WIDTH = 2 * HALF_WIDTH + 1;
    /** The rings, a stalk and half a blip at each end, and the range's line. */
    static final int HEIGHT = 2 * (HALF_HEIGHT + STALK + MarkerShape.HALF) + 1 + HudPiece.ROW;
    /** The ranges the disc steps through, in blocks, the last as far as the Mk II alone sees. */
    static final int[] RANGES = {64, 128, (int) ContactLayer.RANGE};
    /** The disc reaches as far as you go in this many seconds. */
    static final double AHEAD_SECONDS = 10.0;
    /** A shorter range is taken only once it holds this much more than needed, so a speed near a step does not flicker. */
    static final double SHRINK = 1.25;
    /** The most blips drawn, those that will hit and the nearest first. */
    static final int MOST = 24;
    private static final int RING = 0xFF2F7F88;

    /** How the eyes themselves move against the world, as a contact that stands still would. */
    private static final Contact OWN = new Contact();
    private static int range = RANGES[0];

    static {
        ClientResets.register("radar disc", () -> range == RANGES[0] ? 0 : 1, () -> range = RANGES[0]);
    }

    private RadarDisc() {}

    /** A blip on the disc, against its middle, x right and y down: where it stands on the plane, its stalk's length (up over 0), and whether it is out of range. */
    record Blip(int x, int y, int up, boolean far) {}

    private record Drawn(Blip blip, MarkerShape shape, int colour, int outline) {}

    /** The piece this tick, or null with no Mk II, no contact, or hidden. */
    @Nullable
    static HudPiece piece(Minecraft mc, Player player) {
        if (player != mc.player || !HudGate.drawsAr() || HiddenLayers.hides(ID)) {
            return null;
        }
        Vec3 eyes = player.getEyePosition();
        OWN.see(eyes);
        List<ContactLayer.Seen> all = ContactLayer.seen(mc, player, eyes);
        List<ContactLayer.Seen> seen = ContactTarget.withTarget(ContactLayer.nearest(all, eyes, MOST), ContactTarget.in(all));
        if (seen.isEmpty()) {
            return null;
        }
        range = range(range, OWN.velocity().length());
        int reach = range;
        Font font = mc.font;
        Component label = Component.translatable("hud.void_reclaimer.radar.range", reach);
        return new HudPiece(WIDTH, HEIGHT, (graphics, x, y, room) -> draw(graphics, font, x + room - WIDTH + HALF_WIDTH,
                y + STALK + MarkerShape.HALF + HALF_HEIGHT, blips(mc.gameRenderer.getMainCamera(), eyes, seen, reach), label));
    }

    private static List<Drawn> blips(Camera camera, Vec3 eyes, List<ContactLayer.Seen> seen, int reach) {
        List<Drawn> out = new ArrayList<>(seen.size());
        Vector3f left = camera.getLeftVector();
        for (ContactLayer.Seen one : seen) {
            Vec3 way = one.at().subtract(eyes);
            Blip blip = blip(-dot(way, left), dot(way, camera.getUpVector()), dot(way, camera.getLookVector()), reach);
            out.add(new Drawn(blip, one.kind().shape, colour(one.seconds(), blip.far()),
                    ContactTarget.is(one.id()) ? ContactLayer.TARGET_OUTLINE : MarkerShape.OUTLINE));
        }
        // The farthest up the disc first, so a nearer blip lies over a farther one.
        out.sort(Comparator.comparingInt(one -> one.blip().y()));
        return out;
    }

    private static double dot(Vec3 way, Vector3f axis) {
        return way.x * axis.x() + way.y * axis.y() + way.z * axis.z();
    }

    private static void draw(GuiGraphics graphics, Font font, int cx, int cy, List<Drawn> blips, Component label) {
        for (int[] run : RINGS) {
            graphics.fill(cx + run[0], cy + run[2], cx + run[1], cy + run[2] + 1, RING);
        }
        MarkerShape.DOT.draw(graphics, cx, cy, Kit.TEXT);
        for (Drawn one : blips) {
            Blip blip = one.blip();
            int foot = cy + blip.y();
            int head = foot - blip.up();
            if (blip.up() != 0) {
                graphics.fill(cx + blip.x(), Math.min(foot, head), cx + blip.x() + 1, Math.max(foot, head) + 1, one.colour() & 0xFFFFFF | 0x90000000);
            }
            one.shape().drawOutlined(graphics, cx + blip.x(), head, one.colour(), one.outline());
        }
        graphics.drawCenteredString(font, label, cx, cy + HALF_HEIGHT + STALK + MarkerShape.HALF + 2, Kit.DIM);
    }

    /** The plane's rim and the ring at half its range, as rows {x0, x1, y} against the middle, x1 not included. */
    private static final List<int[]> RINGS = rings();

    private static List<int[]> rings() {
        List<int[]> out = new ArrayList<>(ring(HALF_WIDTH, HALF_HEIGHT));
        out.addAll(ring(HALF_WIDTH / 2, HALF_HEIGHT / 2));
        return List.copyOf(out);
    }

    // ---- pure ------------------------------------------------------------------------------------------------

    /** An ellipse's outline as rows {x0, x1, y}, x1 not included: closed, one pixel thick, the same on every side. */
    static List<int[]> ring(int a, int b) {
        List<int[]> out = new ArrayList<>();
        for (int y = 0; y <= b; y++) {
            int outer = (int) Math.round(a * Math.sqrt(1.0 - (double) (y * y) / (b * b)));
            int next = y == b ? -1 : (int) Math.round(a * Math.sqrt(1.0 - (double) ((y + 1) * (y + 1)) / (b * b)));
            // From just past the next row's end, so the rows meet corner to corner.
            int inner = Math.min(outer, next + 1);
            for (int side : y == 0 ? new int[] {0} : new int[] {-y, y}) {
                if (inner == 0) {
                    out.add(new int[] {-outer, outer + 1, side});
                } else {
                    out.add(new int[] {inner, outer + 1, side});
                    out.add(new int[] {-outer, -inner + 1, side});
                }
            }
        }
        return out;
    }

    /** Where something {@code right}, {@code over} and {@code ahead} of you, in blocks along the view's axes, stands on a disc reaching {@code reach}. */
    static Blip blip(double right, double over, double ahead, double reach) {
        double flat = Math.sqrt(right * right + ahead * ahead);
        boolean far = Math.sqrt(flat * flat + over * over) > reach;
        double scale = 1.0 / Math.max(reach, flat);
        int up = (int) Math.round(Math.clamp(over / reach, -1.0, 1.0) * STALK);
        return new Blip((int) Math.round(right * scale * HALF_WIDTH), (int) Math.round(-ahead * scale * HALF_HEIGHT), up, far);
    }

    /** How far the disc reaches at {@code speed} blocks a second, it reaching {@code now}: the shortest step that holds {@link #AHEAD_SECONDS} of it. */
    static int range(int now, double speed) {
        double needs = speed * AHEAD_SECONDS;
        for (int step : RANGES) {
            if (step >= now ? step >= needs : step >= needs * SHRINK) {
                return step;
            }
        }
        return RANGES[RANGES.length - 1];
    }

    /** The colour of the time to impact; half as strong for one out of range, unless it is about to hit. */
    static int colour(double seconds, boolean far) {
        int colour = Contact.colour(seconds);
        return far && seconds >= Contact.CAUTION_SECONDS ? colour & 0xFFFFFF | 0x80000000 : 0xFF000000 | colour;
    }

    /** Whether the disc goes on a stack {@code stack} px tall on a screen {@code height} px tall: while the two keep to its lower half. */
    static boolean fits(int stack, int height) {
        return stack + HEIGHT <= height / 2;
    }
}
