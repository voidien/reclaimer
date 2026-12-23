package com.voidreclaimer.client.hud;

import com.voidreclaimer.VoidReclaimer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

/**
 * The vessel's cluster at the bottom right (the UI redo, row n1202k-ui-hud-layout: SE's clusters, the vessel bottom-right; docs/design/ui.md,
 * "HUD slots"), still the layer {@code right_of_hotbar}, lowest first: the pilot's rows while at a Helm (the vessel's black hole row among
 * them), the gravity felt, the ring-stop warning, and "ORBIT" while the orbit camera is on, and
 * the HUD Link Mk II's radar disc ({@link RadarDisc}). The flight readout, the active tool
 * module, the G-force meter, a flying body's black hole row and the tether (in its warning band) moved to the body's cluster at the bottom left ({@link BodyClusterLayer}). Each sits on the one below
 * whatever shows, so none overlap, on one dim plate ({@link HudPlate}) as wide as its widest piece and against the screen's right edge
 * ({@link HudSlots#vesselClusterX}); a line longer than the room right of the hotbar is cut. The chat rises over it ({@link ChatClearance}),
 * the action bar keeps left of it ({@link ActionBarClearance}) and the marks keep off it ({@link HudKeepOut}). Drawn at its own size when
 * {@code hud.clusterScales} sets {@code bottom_right} ({@link HudScale#bottomRight}).
 */
public final class RightOfHotbarLayer {
    public static final ResourceLocation ID = VoidReclaimer.id("right_of_hotbar");
    /** The stack's top this frame, its plate's pad included, the screen's height when nothing shows: the chat rises over it ({@link ChatClearance}). */
    private static int top = Integer.MAX_VALUE;
    /** The stack's left edge this frame, plate and all, or far right when nothing shows: the chat and the action bar keep off it. */
    private static int left = Integer.MAX_VALUE / 2;
    /** The stack's pieces, gathered once a tick for the room there: their lines are made and measured then. */
    private static final PerTick<List<HudPiece>> PIECES = new PerTick<>();

    private RightOfHotbarLayer() {}

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        clear(graphics.guiHeight());
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || !(mc.getCameraEntity() instanceof Player player)) {
            return;
        }
        int guiWidth = graphics.guiWidth();
        int guiHeight = graphics.guiHeight();
        // At its own size (hud.clusterScales): it lays out in its frame, measured from the GUI's width and height, and the pose scales it
        // about the screen's bottom right; what it tells the chat and the action bar is in GUI pixels.
        HudScale scale = HudCorners.bottomRightScale();
        int room = scale.clusterRoom(HudScale.rightGap(guiWidth));
        List<HudPiece> pieces = PIECES.get(player, room, () -> {
            List<HudPiece> out = new ArrayList<>(16);
            // The pilot's rows and the gravity felt wait for the HUD Link (HudGate); the ring-stop warning and the orbit camera's line do not.
            if (HudGate.shows(HudGate.PILOT_ROWS)) {
                PilotHudLayer.pieces(mc, room, out);
            }
            if (HudGate.shows(HudGate.GRAVITY_ROW)) {
                GravityHudLine.piece(player, room, out);
            }
            RingStopHudLine.piece(player, room, out);
            OrbitHudLine.piece(room, out);
            HudPiece radar = RadarDisc.piece(mc, player);
            if (radar != null && RadarDisc.fits(out.stream().mapToInt(HudPiece::height).sum(), Math.round(guiHeight / scale.factor()))) {
                out.add(radar);
            }
            return out;
        });
        if (pieces.isEmpty()) {
            return;
        }
        int[] tops = HudSlots.up(guiHeight, pieces.stream().mapToInt(HudPiece::height).toArray());
        // Against the screen's right edge, as wide as its widest piece: rows made for the whole room keep their form and only move right.
        int widest = Math.min(room, pieces.stream().mapToInt(HudPiece::width).max().orElse(0));
        int x = HudSlots.vesselClusterX(guiWidth, widest, room);
        int last = pieces.size() - 1;
        int bottomEdge = tops[0] + pieces.get(0).height() - 1;
        graphics.pose().pushPose();
        try {
            if (!scale.none()) {
                graphics.pose().translate(scale.rightShift(guiWidth), scale.rightShift(guiHeight), 0f);
                graphics.pose().scale(scale.factor(), scale.factor(), 1f);
            }
            HudPlate.draw(graphics, x, tops[last], x + widest, bottomEdge);
            HudKeepOut.claim("right_of_hotbar", graphics, x - HudPlate.PAD, tops[last] - HudPlate.PAD, guiWidth, bottomEdge + HudPlate.PAD);
            for (int i = 0; i < pieces.size(); i++) {
                pieces.get(i).drawer().draw(graphics, x, tops[i], widest);
            }
        } finally {
            graphics.pose().popPose();
        }
        top = scale.guiTop(guiHeight, tops[last] - HudPlate.PAD);
        left = scale.guiLeft(guiWidth, x - HudPlate.PAD);
    }

    /** A frame it is hidden in ({@link HiddenLayers}): it shows nothing, so the chat and the action bar make no room for it. */
    static void clear(int guiHeight) {
        top = guiHeight;
        left = Integer.MAX_VALUE / 2;
    }

    /** The stack's top this frame: the screen's height when nothing shows. */
    public static int top() {
        return top;
    }

    /** The stack's left edge this frame, its plate included, or far right when nothing shows. */
    public static int left() {
        return left;
    }
}
