package com.voidreclaimer.client.hud;

import com.mojang.math.Axis;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.client.screen.Kit;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.space.hold.Hold;
import com.voidreclaimer.space.hold.Holds;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Vector3d;
import org.joml.Vector3f;

/**
 * Which way is down while a frame holds the player, a ship's or the world's own (held bodies plan, steps 2.7 and 3.3): a box left of the hotbar with "DOWN" over it
 * ("BOOTS", bright, while its Mag Boots are what holds it) and
 * an arrow from the body's dot to a floor line, the frame's down as the screen shows it ({@link HeldDownMark}). Looking at the floor it
 * is a ring with a dot, looking away from it a ring crossed through, as the prograde marker's two. It takes the pilot's attitude slot,
 * which never shows at the same time: a seated player is never held. Drawn only through {@link GuiGraphics}, so it survives the
 * performance mods.
 */
public final class HeldDownLayer {
    public static final ResourceLocation ID = VoidReclaimer.id("held_down");
    /** Half the box inside its outline; the box sits in the bottom right of the attitude box's place, the label over it. */
    static final int HALF = 15;
    /** The longest arrow, to the floor line, from the box's centre. */
    static final int LONGEST = HALF - 3;
    private static final int BOX = 0xC0101820;
    /** A ring with a dot in it: down is ahead, the camera looks at the floor. */
    static final List<String> AHEAD = List.of(
            "...........",
            "...........",
            "....###....",
            "...#...#...",
            "..#.....#..",
            "..#..#..#..",
            "..#.....#..",
            "...#...#...",
            "....###....",
            "...........",
            "...........");

    private HeldDownLayer() {}

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.getDebugOverlay().showDebugScreen() || !(mc.player instanceof LocalPlayer player)) {
            return;
        }
        Vector3d down = down(player, deltaTracker.getGameTimeDeltaPartialTick(true));
        if (down == null) {
            return;
        }
        Camera camera = mc.gameRenderer.getMainCamera();
        HeldDownMark.Mark mark = HeldDownMark.of(down, of(camera.getLookVector()), of(camera.getUpVector()), of(camera.getLeftVector()));
        draw(graphics, mc.font, graphics.guiWidth(), graphics.guiHeight(), mark, HeldDownMark.label(boots(Holds.of(player))));
    }

    /** Whether the layer shows for {@code player}: held in a frame this client has (the world's own, or a ship that is here), riding nothing. */
    public static boolean shows(LocalPlayer player) {
        return frame(player, Holds.of(player), 1.0f) != null;
    }

    @Nullable
    private static dev.ryanhcode.sable.companion.math.Pose3dc frame(LocalPlayer player, @Nullable Hold hold, float partial) {
        if (hold == null || player.isPassenger()) {
            return null;
        }
        return com.voidreclaimer.client.hold.HeldClient.drawnPose(player.level(), hold, partial);
    }

    /** The frame's down in the world, by the frame as drawn at {@code partial}; null if {@link #shows} would say no. */
    @Nullable
    private static Vector3d down(LocalPlayer player, float partial) {
        Hold hold = Holds.of(player);
        var frame = frame(player, hold, partial);
        if (frame == null) {
            return null;
        }
        return frame.orientation().transform(Ships.unit(hold.up)).negate().normalize();
    }

    /** Whether the body's Mag Boots are what holds it: the server's mark. */
    private static boolean boots(@Nullable Hold hold) {
        return hold != null && hold.boots;
    }

    private static Vector3d of(Vector3f v) {
        return new Vector3d(v.x(), v.y(), v.z());
    }

    /** The box's centre, x: in the bottom right of the attitude box's place. */
    static int centreX(int guiWidth) {
        return HudSlots.attitudeX(guiWidth) + HudSlots.ATTITUDE_HALF - HALF;
    }

    /** The box's centre, y. */
    static int centreY(int guiHeight) {
        return HudSlots.attitudeY(guiHeight) + HudSlots.ATTITUDE_HALF - HALF;
    }

    /** The top of the label over the box. */
    static int labelTop(int guiHeight) {
        return centreY(guiHeight) - HALF - 2 - HudPiece.ROW;
    }

    /** The widest the label may be: the attitude box's place, outline and all. */
    static int labelRoom() {
        return 2 * HudSlots.ATTITUDE_HALF + 2;
    }

    static void draw(GuiGraphics graphics, Font font, int width, int height, HeldDownMark.Mark mark, HeldDownMark.Label over) {
        int cx = centreX(width);
        int cy = centreY(height);
        graphics.fill(cx - HALF - 1, cy - HALF - 1, cx + HALF + 1, cy + HALF + 1, BOX);
        FormattedCharSequence label = HudPiece.cut(font, Component.translatable(over.key()), labelRoom());
        graphics.drawString(font, label, cx + HALF + 1 - font.width(label), labelTop(height), over.colour());
        switch (mark.kind()) {
            case AHEAD -> ProgradeLayer.draw(graphics, cx, cy, AHEAD, Kit.ACCENT);
            case BEHIND -> ProgradeLayer.draw(graphics, cx, cy, ProgradeLayer.RETROGRADE, Kit.ACCENT);
            case ARROW -> arrow(graphics, cx, cy, mark);
        }
    }

    /** The body's dot, and an arrow from it along the mark's way, as long as down lies across the screen, ending at a floor line. */
    private static void arrow(GuiGraphics graphics, int cx, int cy, HeldDownMark.Mark mark) {
        int length = HeldDownMark.length(mark.across(), LONGEST);
        graphics.pose().pushPose();
        graphics.pose().translate(cx, cy, 0);
        // The arrow is drawn pointing down the screen (+y), then turned to the mark's way: (0, 1) turned by the angle is (x, y).
        graphics.pose().mulPose(Axis.ZP.rotation((float) Math.atan2(-mark.x(), mark.y())));
        graphics.fill(-1, -1, 1, 1, Kit.ACCENT);
        if (length - 3 > 2) {
            graphics.fill(-1, 2, 1, length - 3, Kit.ACCENT);
        }
        for (int i = 0; i < 4; i++) {
            graphics.fill(-1 - i, length - 1 - i, 1 + i, length - i, Kit.ACCENT);
        }
        graphics.fill(-6, length + 1, 6, length + 2, Kit.ACCENT);
        graphics.pose().popPose();
    }
}
