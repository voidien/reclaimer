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
 * The body's cluster at the bottom left (the UI redo, row n1202k-ui-hud-layout: SE's three clusters, the body bottom-left; docs/design/ui.md,
 * "Redo (2026-12)"), lowest first: the flight readout (dampener or warning, then speed, then the afterburner while it is warm), the
 * active tool module, the dust meter ({@link DustMeterLayer}, hidden alone by its own id {@code dust_meter}) and the row of the body's
 * toggles ({@link ToggleIcons}, hidden alone by {@code toggle_icons}; not while seated), on a dim plate
 * ({@link HudPlate}), from the screen's left edge towards the hotbar. The chat rises over it ({@link ChatClearance}), the action bar keeps
 * right of it ({@link ActionBarClearance}) and the marks keep off it ({@link HudKeepOut}); it grows up no higher than the pinned
 * objective's foot ({@link HudSlots#fitting}), leaving out its top pieces, the toggles and then the dust meter, on a short screen. Over it,
 * on a plate of its own, stands the warning band (the UI redo, 2026-12-11; {@link HudSlots#warningBandBottom}), lowest first: the flight's
 * "LOW POWER" or "THRUSTERS OFF" ({@link FlightHudLayer#bandPieces}), the tether ({@link TetherHudLayer}), a flying body's black hole row (not at a Helm, where the vessel's cluster says it for the vessel), then the G-force meter, flying or seated, in rows of a fixed order that never take each other's place; the cluster leaves its top pieces out before the band.
 * Drawn at its own size when {@code hud.clusterScales} sets {@code bottom_left} ({@link HudScale#bottomLeft}). Hidden by its id
 * {@code bottom_left} ({@link HiddenLayers}).
 */
public final class BodyClusterLayer {
    public static final ResourceLocation ID = VoidReclaimer.id("bottom_left");
    /** The stack's top this frame, its plate's pad included, the screen's height when nothing shows: the chat rises over it. */
    private static int top = Integer.MAX_VALUE;
    /** The least the stack takes however short the room ({@link HudSlots#leastStackTop}), in GUI px: the screen's height when nothing shows. */
    private static int leastTop = Integer.MAX_VALUE;
    /** The stack's right edge this frame, plate and all, or far left when nothing shows: the action bar keeps right of it. */
    private static int right = Integer.MIN_VALUE / 2;
    /** The stack's pieces, gathered once a tick for the room there: their lines are made and measured then. */
    private static final PerTick<List<HudPiece>> PIECES = new PerTick<>();
    /** The warning band's rows, gathered the same way. */
    private static final PerTick<List<HudPiece>> BAND = new PerTick<>();

    private BodyClusterLayer() {}

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        clear(graphics.guiHeight());
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || !(mc.getCameraEntity() instanceof Player player)) {
            return;
        }
        int guiHeight = graphics.guiHeight();
        // At its own size (hud.clusterScales): it lays out in its frame, measured from the GUI's height, and the pose scales it about the
        // screen's bottom left; what it tells the chat and the action bar is in GUI pixels.
        HudScale scale = HudCorners.bottomLeftScale();
        int room = scale.clusterRoom(HudScale.leftGap(graphics.guiWidth()));
        List<HudPiece> pieces = PIECES.get(player, room, () -> {
            List<HudPiece> out = new ArrayList<>(8);
            FlightHudLayer.pieces(player, room, out);
            if (HudGate.shows(HudGate.TOOL_LINE)) {
                ModuleHudLayer.piece(player, room, out);
            }
            HudPiece meter = HiddenLayers.hides(DustMeterLayer.ID) ? null : DustMeterLayer.piece(mc, player, room);
            if (meter != null) {
                out.add(meter);
            }
            HudPiece toggles = HiddenLayers.hides(ToggleIcons.ID) ? null : ToggleIcons.piece(player);
            if (toggles != null) {
                out.add(toggles);
            }
            return out;
        });
        // The warning band's rows, lowest first, in a fixed order: each warning keeps its row, never taking another's place.
        List<HudPiece> band = BAND.get(player, room, () -> {
            List<HudPiece> out = new ArrayList<>(10);
            // The lasting warnings lowest, so a G-force spike that comes and goes never shifts them: the flight's word (LOW POWER or
            // THRUSTERS OFF) lowest of all, since it stays until the body acts.
            FlightHudLayer.bandPieces(player, room, out);
            TetherHudLayer.piece(player, room, out);
            BlackHoleHudLine.piece(player, room, out);
            // The Orbital Computer's panel right over the black hole row it reads beside.
            OrbitalComputerHudLine.pieces(player, room, out);
            // The collision warning just under the G-force meter: the transient warnings stand high, the lasting ones low.
            ClosingHudLine.piece(room, out);
            GForceHudLine.piece(room, out);
            return out;
        });
        if (pieces.isEmpty() && band.isEmpty()) {
            return;
        }
        // Over the attitude indicator while it shows (at a Helm): it stands bottom left of the hotbar.
        net.minecraft.client.player.LocalPlayer self = mc.player;
        boolean piloting = self != null && com.voidreclaimer.client.input.ClientPilotController.isPiloting(self);
        boolean attitude = piloting;
        boolean onShip = piloting && com.voidreclaimer.client.input.ClientPilotController.readout().onShip();
        int bottom = scale.frameAbove(guiHeight, HudSlots.bodyClusterBottom(guiHeight, attitude, onShip));
        int bandHeight = band.stream().mapToInt(HudPiece::height).sum();
        leastTop = scale.guiTop(guiHeight, HudSlots.leastStackTop(bottom, pieces.isEmpty() ? 0 : pieces.get(0).height(), bandHeight));
        if (!pieces.isEmpty()) {
            int[] heights = pieces.stream().mapToInt(HudPiece::height).toArray();
            // No higher than the pinned objective's foot, its plate and a pixel, with the warning band's room over it: on a short screen
            // the top pieces (the toggles, the dust meter) wait, even the lowest while a warning needs its room, and a warning never does.
            int ceiling = HudSlots.bodyClusterCeiling(scale.frameBelow(guiHeight, PinnedObjectiveLayer.bottom()), bandHeight);
            int kept = HudSlots.bodyClusterKept(bottom, ceiling, !band.isEmpty(), heights);
            if (kept < pieces.size()) {
                pieces = pieces.subList(0, kept);
            }
        }
        graphics.pose().pushPose();
        try {
            if (!scale.none()) {
                graphics.pose().translate(0f, scale.rightShift(guiHeight), 0f);
                graphics.pose().scale(scale.factor(), scale.factor(), 1f);
            }
            draw(graphics, scale, guiHeight, room, bottom, pieces, band);
        } finally {
            graphics.pose().popPose();
        }
    }

    /** Draws the cluster and its band in the cluster's frame, and keeps where they reach in GUI pixels. */
    private static void draw(GuiGraphics graphics, HudScale scale, int guiHeight, int room, int bottom, List<HudPiece> pieces, List<HudPiece> band) {
        int x = HudSlots.EDGE;
        int stackTop = Integer.MAX_VALUE;
        int stackRight = Integer.MIN_VALUE / 2;
        Integer clusterTop = null;
        if (!pieces.isEmpty()) {
            int[] tops = HudSlots.up(bottom, pieces.stream().mapToInt(HudPiece::height).toArray());
            int widest = Math.min(room, pieces.stream().mapToInt(HudPiece::width).max().orElse(0));
            int last = pieces.size() - 1;
            int bottomEdge = tops[0] + pieces.get(0).height() - 1;
            HudPlate.draw(graphics, x, tops[last], x + widest, bottomEdge);
            HudKeepOut.claim("bottom_left", graphics, 0, tops[last] - HudPlate.PAD, x + widest + HudPlate.PAD, bottomEdge + HudPlate.PAD);
            for (int i = 0; i < pieces.size(); i++) {
                pieces.get(i).drawer().draw(graphics, x, tops[i], room);
            }
            clusterTop = tops[last] - HudPlate.PAD;
            stackTop = clusterTop;
            stackRight = x + widest + HudPlate.PAD;
        }
        if (!band.isEmpty()) {
            int bandBottom = HudSlots.warningBandBottom(bottom, clusterTop);
            int[] tops = HudSlots.up(bandBottom, band.stream().mapToInt(HudPiece::height).toArray());
            int widest = Math.min(room, band.stream().mapToInt(HudPiece::width).max().orElse(0));
            int last = band.size() - 1;
            int bottomEdge = tops[0] + band.get(0).height() - 1;
            HudPlate.draw(graphics, x, tops[last], x + widest, bottomEdge);
            HudKeepOut.claim("warning_band", graphics, 0, tops[last] - HudPlate.PAD, x + widest + HudPlate.PAD, bottomEdge + HudPlate.PAD);
            for (int i = 0; i < band.size(); i++) {
                band.get(i).drawer().draw(graphics, x, tops[i], room);
            }
            stackTop = tops[last] - HudPlate.PAD;
            stackRight = Math.max(stackRight, x + widest + HudPlate.PAD);
        }
        if (stackTop != Integer.MAX_VALUE) {
            top = scale.guiTop(guiHeight, stackTop);
            right = scale.guiFar(stackRight);
        }
    }

    /** A frame it is hidden in or draws nothing ({@link HiddenLayers}): the chat and the action bar make no room for it. */
    static void clear(int guiHeight) {
        top = guiHeight;
        leastTop = guiHeight;
        right = Integer.MIN_VALUE / 2;
    }

    /** The stack's top this frame: the screen's height when nothing shows. */
    public static int top() {
        return top;
    }

    /** The least the stack takes this frame however short the room, in GUI px ({@link HudSlots#leastStackTop}). */
    public static int leastTop() {
        return leastTop;
    }

    /** The stack's right edge this frame, or far left when nothing shows. */
    public static int right() {
        return right;
    }
}
