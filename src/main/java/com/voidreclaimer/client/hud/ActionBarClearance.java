package com.voidreclaimer.client.hud;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.client.input.ClientPilotController;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.mixin.GuiOverlayAccessor;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FastColor;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/**
 * Keeps vanilla's action bar line (the overlay message) off the HUD beside the hotbar (docs/design/ui.md, "HUD slots"). Vanilla centres
 * it 68 px over the bottom, and NeoForge lifts it over the stacks over the hotbar, but a long line still ran across the pilot's attitude
 * rows on the left and the stack right of the hotbar, and one wider than the screen was cut at both edges. When the line is wider than the
 * room between what stands beside it, or {@link #MARGIN} in from the screen's edges where nothing does, this draws it instead, wrapped into that room, its last row where vanilla puts the line and the others over it, up to
 * {@link HudSlots#ACTION_BAR_ROWS} rows and no higher than the docking block's bottom; past that it is cut on one row. A line that fits is
 * left to vanilla.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class ActionBarClearance {
    private ActionBarClearance() {}

    /**
     * The line as drawn this frame, its backdrop included, or null while none shows: the hint card, drawn later in the frame, keeps off it
     * ({@link HintCardLayout#place}). Cleared as each frame's HUD starts, so a frame the layer is hidden or another mod draws the line
     * leaves none.
     */
    @Nullable
    private static HintCardLayout.Line drawn;

    @SubscribeEvent
    static void onFrame(RenderGuiEvent.Pre event) {
        long started = FrameCost.start();
        drawn = null;
        FrameCost.end(FrameCost.ACTION_BAR_HUD_START, started);
    }

    /** The action bar line as drawn this frame, or null while none shows. */
    @Nullable
    public static HintCardLayout.Line drawn() {
        return drawn;
    }

    /** Low priority, so a mod that hides or draws the action bar itself goes first. */
    @SubscribeEvent(priority = EventPriority.LOW)
    static void onLayer(RenderGuiLayerEvent.Pre event) {
        long started = FrameCost.start();
        layer(event);
        FrameCost.end(FrameCost.ACTION_BAR_BEFORE_LAYER, started);
    }

    private static void layer(RenderGuiLayerEvent.Pre event) {
        if (!event.getName().equals(VanillaGuiLayers.OVERLAY_MESSAGE)) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        Gui gui = mc.gui;
        GuiOverlayAccessor bar = (GuiOverlayAccessor) gui;
        Component message = bar.void_reclaimer$overlayMessage();
        if (message == null || bar.void_reclaimer$overlayTime() <= 0) {
            return;
        }
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        if (alpha(bar, partialTick) <= 8) {
            // Faded out: vanilla draws nothing, and nor would we.
            return;
        }
        GuiGraphics graphics = event.getGuiGraphics();
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        int centreY = HudSlots.actionBarCentreY(height, gui.leftHeight, gui.rightHeight);
        // On a short screen vanilla's place is under the docking block's last rows: the line goes over the crosshair instead.
        boolean docking = DockingLayer.shows(mc);
        boolean over = docking && meetsDocking(centreY, height);
        int lastY = over ? overCentreLastY(height) : centreY - HudSlots.ACTION_BAR_TEXT_UP;
        int bottom = over ? lastY + TEXT + HudSlots.ACTION_BAR_PAD : HudSlots.actionBarBottom(centreY);
        int clearLeft = Integer.MIN_VALUE / 2;
        LocalPlayer player = mc.player;
        boolean piloting = player != null && ClientPilotController.isPiloting(player);
        boolean onShip = piloting && ClientPilotController.readout().onShip();
        // The attitude indicator, or the held down mark in its place; its rows end at the box's right edge unless the screen is too narrow.
        if ((piloting || player != null && HeldDownLayer.shows(player)) && HudSlots.attitudeTop(height, onShip) < bottom) {
            clearLeft = PilotHudLayer.attitudeRight(mc.font, width, onShip);
        }
        // The body's cluster at the bottom left (the UI redo), drawn earlier this frame or the last: the action bar keeps right of it.
        if (BodyClusterLayer.top() < bottom) {
            clearLeft = Math.max(clearLeft, BodyClusterLayer.right());
        }
        // The vessel's cluster at the bottom right, drawn earlier this frame or the last: the action bar keeps left of its plate.
        int clearRight = RightOfHotbarLayer.top() < bottom ? RightOfHotbarLayer.left() : Integer.MAX_VALUE / 2;
        Font font = mc.font;
        if (over) {
            // Drawn by us, short or long, its last row's backdrop as far over the middle as the block's first row is under it, between
            // what stands beside it at that height (a tall stack right of the hotbar) or else the screen's edges, rows going up.
            int room = room(width, clearLeft, clearRight);
            if (room <= 0) {
                drawn = rows(width / 2, centreY - HudSlots.ACTION_BAR_TEXT_UP, font.width(message));
                return;
            }
            event.setCanceled(true);
            draw(graphics, font, message, room, HudSlots.ACTION_BAR_ROWS, width / 2, lastY, bar, partialTick);
            return;
        }
        int room = room(width, clearLeft, clearRight);
        if (font.width(message) <= room || room <= 0) {
            // Left to vanilla, one row where it centres it.
            drawn = rows(width / 2, lastY, font.width(message));
            return;
        }
        event.setCanceled(true);
        // The wrapped rows rise no higher than the docking block's bottom while it shows under the crosshair.
        int ceiling = docking ? DockingLayer.bottom(height) : Integer.MIN_VALUE / 2;
        int most = HudSlots.actionBarRows(centreY, ceiling);
        draw(graphics, font, message, room, most, width / 2, lastY, bar, partialTick);
    }

    /** The line's alpha as vanilla works it out from its time left: nothing is drawn at 8 or under. */
    private static int alpha(GuiOverlayAccessor bar, float partialTick) {
        float time = bar.void_reclaimer$overlayTime() - partialTick;
        return Math.min(255, (int) (time * 255.0F / 20.0F));
    }

    /**
     * The box of rows {@code rowWidths} wide, top to bottom, each centred on {@code centreX}, the last row's text at {@code lastY}, their
     * backdrops included, as {@link #draw} and vanilla lay them out.
     */
    static HintCardLayout.Line rows(int centreX, int lastY, int... rowWidths) {
        int pad = HudSlots.ACTION_BAR_PAD;
        int left = Integer.MAX_VALUE;
        int right = Integer.MIN_VALUE;
        for (int rowWidth : rowWidths) {
            int x = centreX - rowWidth / 2;
            left = Math.min(left, x - pad);
            right = Math.max(right, x + rowWidth + pad);
        }
        int top = lastY - (rowWidths.length - 1) * HudSlots.ACTION_BAR_PITCH - pad;
        return new HintCardLayout.Line(left, top, right, lastY + TEXT + pad);
    }

    /**
     * The room for the line, over the crosshair or in vanilla's place: between {@code clearLeft} and {@code clearRight}, and {@link #MARGIN}
     * in from the screen's edges, so a line wider than the screen wraps rather than being cut at both.
     */
    static int room(int width, int clearLeft, int clearRight) {
        return HudSlots.actionBarRoom(width, Math.max(clearLeft, MARGIN), Math.min(clearRight, width - MARGIN));
    }

    /** How far the line keeps from the screen's sides. */
    static final int MARGIN = 4;
    /** The height of a row's text, vanilla font's line less its gap. */
    static final int TEXT = 9;

    /**
     * Whether the line's one row in vanilla's place, centred on {@code centreY}, meets docking mode's block on a screen {@code height}
     * GUI px tall: under 272 px it does, and on taller ones over a tall stack over the hotbar (known issue L190 until 2026-11-28).
     */
    static boolean meetsDocking(int centreY, int height) {
        return centreY - HudSlots.ACTION_BAR_TEXT_UP - HudSlots.ACTION_BAR_PAD < DockingLayer.bottom(height);
    }

    /**
     * The line's last row's text over the crosshair, where it goes while it would meet the docking block: its backdrop ends
     * {@link DockingLayer#BELOW_CENTRE} px over the screen's middle, as the block starts that far under it, and wrapped rows go up.
     */
    static int overCentreLastY(int height) {
        return height / 2 - DockingLayer.BELOW_CENTRE - HudSlots.ACTION_BAR_PAD - TEXT;
    }

    /**
     * As vanilla draws the line (its fade, its colour or a record's rainbow, its backdrop), in up to {@code most} rows of at most
     * {@code room}, the last at {@code lastY}.
     */
    private static void draw(GuiGraphics graphics, Font font, Component message, int room, int most, int centreX, int lastY, GuiOverlayAccessor bar,
            float partialTick) {
        float time = bar.void_reclaimer$overlayTime() - partialTick;
        int alpha = alpha(bar, partialTick);
        int colour = bar.void_reclaimer$overlayAnimated() ? Mth.hsvToArgb(time / 50.0F, 0.7F, 0.6F, alpha) : FastColor.ARGB32.color(alpha, -1);
        List<FormattedCharSequence> rows = font.split(message, room);
        if (!HudPiece.wraps(rows.size(), most)) {
            rows = List.of(HudPiece.cut(font, message, room));
        }
        int[] widths = new int[rows.size()];
        for (int i = 0; i < widths.length; i++) {
            widths[i] = font.width(rows.get(i));
        }
        drawn = rows(centreX, lastY, widths);
        int backdrop = Minecraft.getInstance().options.getBackgroundColor(0.0F);
        for (int i = 0; i < rows.size(); i++) {
            FormattedCharSequence row = rows.get(i);
            int rowWidth = font.width(row);
            int x = centreX - rowWidth / 2;
            int y = lastY - (rows.size() - 1 - i) * HudSlots.ACTION_BAR_PITCH;
            if (backdrop != 0) {
                int pad = HudSlots.ACTION_BAR_PAD;
                // Each row's backdrop meets the next one's, so a wrapped line reads as one block.
                int top = i == 0 ? y - pad : y - (HudSlots.ACTION_BAR_PITCH - font.lineHeight) / 2;
                int end = i == rows.size() - 1 ? y + font.lineHeight + pad : y + font.lineHeight + (HudSlots.ACTION_BAR_PITCH - font.lineHeight + 1) / 2;
                graphics.fill(x - pad, top, x + rowWidth + pad, end, FastColor.ARGB32.multiply(backdrop, colour));
            }
            graphics.drawString(font, row, x, y, colour, true);
        }
    }
}
