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
 * objective's foot ({@link HudSlots#fitting}), leaving out its top pieces, the toggles and then the dust meter, on a short screen. Hidden by its id {@code bottom_left}
 * ({@link HiddenLayers}).
 */
public final class BodyClusterLayer {
    public static final ResourceLocation ID = VoidReclaimer.id("bottom_left");
    /** The stack's top this frame, its plate's pad included, the screen's height when nothing shows: the chat rises over it. */
    private static int top = Integer.MAX_VALUE;
    /** The stack's right edge this frame, plate and all, or far left when nothing shows: the action bar keeps right of it. */
    private static int right = Integer.MIN_VALUE / 2;
    /** The stack's pieces, gathered once a tick for the room there: their lines are made and measured then. */
    private static final PerTick<List<HudPiece>> PIECES = new PerTick<>();

    private BodyClusterLayer() {}

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        clear(graphics.guiHeight());
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || !(mc.getCameraEntity() instanceof Player player)) {
            return;
        }
        int room = HudSlots.leftOfHotbarRoom(graphics.guiWidth());
        List<HudPiece> pieces = PIECES.get(player, room, () -> {
            List<HudPiece> out = new ArrayList<>(8);
            FlightHudLayer.pieces(player, room, out);
            ModuleHudLayer.piece(player, room, out);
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
        if (pieces.isEmpty()) {
            return;
        }
        // Over the attitude indicator while it shows (at a Helm, or the held down mark in its place): it stands bottom left of the hotbar.
        net.minecraft.client.player.LocalPlayer self = mc.player;
        boolean piloting = self != null && com.voidreclaimer.client.input.ClientPilotController.isPiloting(self);
        boolean attitude = piloting || self != null && HeldDownLayer.shows(self);
        boolean onShip = piloting && com.voidreclaimer.client.input.ClientPilotController.readout().onShip();
        int bottom = HudSlots.bodyClusterBottom(graphics.guiHeight(), attitude, onShip);
        int[] heights = pieces.stream().mapToInt(HudPiece::height).toArray();
        // No higher than the pinned objective's foot, its plate and a pixel: on a short screen the top pieces (the toggles, the dust meter) wait.
        int kept = HudSlots.fitting(bottom, PinnedObjectiveLayer.bottom() + HudPlate.PAD + 1, heights);
        if (kept < pieces.size()) {
            pieces = pieces.subList(0, kept);
        }
        int[] tops = HudSlots.up(bottom, heights);
        int x = HudSlots.EDGE;
        int widest = Math.min(room, pieces.stream().mapToInt(HudPiece::width).max().orElse(0));
        int last = pieces.size() - 1;
        int bottomEdge = tops[0] + pieces.get(0).height() - 1;
        HudPlate.draw(graphics, x, tops[last], x + widest, bottomEdge);
        HudKeepOut.claim("bottom_left", graphics, 0, tops[last] - HudPlate.PAD, x + widest + HudPlate.PAD, bottomEdge + HudPlate.PAD);
        for (int i = 0; i < pieces.size(); i++) {
            pieces.get(i).drawer().draw(graphics, x, tops[i], room);
        }
        top = tops[last] - HudPlate.PAD;
        right = x + widest + HudPlate.PAD;
    }

    /** A frame it is hidden in or draws nothing ({@link HiddenLayers}): the chat and the action bar make no room for it. */
    static void clear(int guiHeight) {
        top = guiHeight;
        right = Integer.MIN_VALUE / 2;
    }

    /** The stack's top this frame: the screen's height when nothing shows. */
    public static int top() {
        return top;
    }

    /** The stack's right edge this frame, or far left when nothing shows. */
    public static int right() {
        return right;
    }
}
