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
 * The stack right of the hotbar (docs/design/ui.md, "HUD slots"), lowest first: the pilot's rows while at a Helm, the flight readout
 * (dampener or warning, then speed, then the afterburner while it is warm), a flying body's black hole row, the gravity felt, the G-force meter from 5 g, the tether, the active tool module, and "ORBIT" while the orbit camera is on. Each sits on the one
 * below whatever shows, so none overlap, and a line longer than the room left on the screen is cut.
 */
public final class RightOfHotbarLayer {
    public static final ResourceLocation ID = VoidReclaimer.id("right_of_hotbar");
    /** The stack's top this frame, the screen's height when nothing shows: the chat rises over it ({@link ChatClearance}). */
    private static int top = Integer.MAX_VALUE;
    /** The stack's pieces, gathered once a tick for the room there: their lines are made and measured then. */
    private static final PerTick<List<HudPiece>> PIECES = new PerTick<>();

    private RightOfHotbarLayer() {}

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        top = graphics.guiHeight();
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || !(mc.getCameraEntity() instanceof Player player)) {
            return;
        }
        int room = HudSlots.rightOfHotbarRoom(graphics.guiWidth());
        List<HudPiece> pieces = PIECES.get(player, room, () -> {
            List<HudPiece> out = new ArrayList<>(16);
            PilotHudLayer.pieces(mc, room, out);
            FlightHudLayer.pieces(player, room, out);
            BlackHoleHudLine.piece(player, room, out);
            GravityHudLine.piece(player, room, out);
            GForceHudLine.piece(room, out);
            TetherHudLayer.piece(player, out);
            ModuleHudLayer.piece(player, room, out);
            OrbitHudLine.piece(room, out);
            return out;
        });
        if (pieces.isEmpty()) {
            return;
        }
        int[] tops = HudSlots.up(graphics.guiHeight(), pieces.stream().mapToInt(HudPiece::height).toArray());
        int x = HudSlots.rightOfHotbarX(graphics.guiWidth());
        // A dim plate behind the whole stack, the slot's width (some rows sit against its right edge): the UI redo's HUD plates.
        int lastIndex = pieces.size() - 1;
        HudPlate.draw(graphics, x, tops[lastIndex], x + room, tops[0] + pieces.get(0).height() - 1);
        for (int i = 0; i < pieces.size(); i++) {
            pieces.get(i).drawer().draw(graphics, x, tops[i], room);
        }
        top = tops[tops.length - 1];
    }

    /** A frame it is hidden in ({@link HiddenLayers}): it shows nothing, so the chat makes no room for it. */
    static void clear(int guiHeight) {
        top = guiHeight;
    }

    public static int top() {
        return top;
    }
}
