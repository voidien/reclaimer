package com.voidreclaimer.client.hud;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.FrameCost;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.CustomizeGuiOverlayEvent;

/**
 * The stack at the top centre (docs/design/ui.md, "HUD slots"), top first: the alert that the main body in the link can't be read
 * ({@link HomeUnreadableLine}, one row, in the ore line's place), the Dust Sensor's lines, the ore the Ore Prospector follows,
 * then the weather. It starts under any boss bars, each piece sits under the one before whatever shows, and it moves right of the dust
 * meter at the top left, and left of the signal bars and the map at the top right, where its widest line would reach them
 * ({@link HudSlots#topCentreBand}); a text line wider than its band wraps onto up to three rows, and past that is cut. It notes
 * where it ended and started this frame for the pinned objective at the top left, which goes under it when the two would meet on a narrow
 * screen; so it is registered to draw before that layer (VoidReclaimerClient).
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class TopCentreLayer {
    public static final ResourceLocation ID = VoidReclaimer.id("top_centre");
    /** Where the boss bars drawn this frame end, 0 for none: noted as vanilla draws them, just before this layer. */
    private static int bossBottom;
    /** The widest boss bar or name drawn this frame. */
    private static int bossWidest;
    private static int bottom;
    private static int left;
    /** The stack's pieces, gathered once a tick: their lines are made and measured then. */
    private static final PerTick<List<HudPiece>> PIECES = new PerTick<>();

    private TopCentreLayer() {}

    /** Notes each boss bar drawn. Lowest priority and not when cancelled, so a bar another mod hides doesn't push the stack down. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onBossBar(CustomizeGuiOverlayEvent.BossEventProgress event) {
        long started = FrameCost.start();
        bossBar(event);
        FrameCost.end(FrameCost.TOP_CENTRE_BOSS_BAR, started);
    }

    private static void bossBar(CustomizeGuiOverlayEvent.BossEventProgress event) {
        bossBottom = Math.max(bossBottom, event.getY() + HudSlots.BOSS_BAR);
        bossWidest = Math.max(bossWidest, Math.max(HudSlots.BOSS_WIDTH, Minecraft.getInstance().font.width(event.getBossEvent().getName())));
    }

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        int boss = start(graphics.guiWidth());
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.level == null) {
            return;
        }
        Entity camera = mc.getCameraEntity();
        // Nothing stands at the top left beside it since the dust meter joined the body's cluster (the UI redo); the pinned objective
        // goes under it. The signal bars and the map at the top right are drawn at the HUD corners' size (HudCorners) and step down under
        // our toasts, so while one shows the stack keeps left of the toast too (ToastClearance). A Swarm Uplink's lines stand under them.
        int meterRight = 0;
        int cornerLeft = Math.min(HudCorners.toastLeft(),
            graphics.guiWidth() - HudCorners.topRightScale().guiFar(Math.max(Math.max(SignalBarsLayer.width(mc), SignalMapperLayer.width(mc)), SwarmStatusLayer.width(mc))));
        // The most room a line can have: one wider wraps to it (HudPiece.centredIn).
        int most = HudSlots.topCentreBand(graphics.guiWidth(), graphics.guiWidth(), meterRight, cornerLeft).room();
        List<HudPiece> pieces = PIECES.get(camera, most, () -> {
            List<HudPiece> out = new ArrayList<>(6);
            // Alerts first: a main body in the link that can't be read. It takes the ore line's place: the stack at its tallest has no
            // room for another row on a small screen (HudSlotsTest).
            boolean alert = HomeUnreadableLine.shown(mc);
            HomeUnreadableLine.piece(mc, most, out);
            // The Helm's full camera view (cam-helm-view) names its camera; it too takes the ore line's place, so the stack grows no taller.
            boolean watching = com.voidreclaimer.client.camera.HelmView.watching();
            com.voidreclaimer.client.camera.HelmView.piece(mc, most, out);
            if (camera instanceof Player player) {
                DustSensorLayer.pieces(mc, player, out);
            }
            if (!alert && !watching) {
                OreProspectorLayer.piece(mc, most, out);
            }
            int beforeWeather = out.size();
            WeatherLayer.piece(mc, most, out);
            // A discovery's line shares the weather's row, taking turns while both have one (DiscoveryLayer).
            DiscoveryLayer.piece(mc, most, out, out.size() > beforeWeather ? beforeWeather : -1);
            return out;
        });
        if (pieces.isEmpty()) {
            return;
        }
        int[] heights = pieces.stream().mapToInt(HudPiece::height).toArray();
        int[] tops = HudSlots.down(HudSlots.topCentreTop(boss), heights);
        HudSlots.Band band = HudSlots.topCentreBand(graphics.guiWidth(), pieces.stream().mapToInt(HudPiece::width).max().orElse(0), meterRight, cornerLeft);
        // A dim plate behind the lines, the widest line's width, centred as they are: the UI redo's HUD plates.
        int widest = Math.min(band.room(), pieces.stream().mapToInt(HudPiece::width).max().orElse(0));
        int plateLeft = band.centre() - (widest + 1) / 2;
        HudPlate.draw(graphics, plateLeft, tops[0], plateLeft + widest, tops[pieces.size() - 1] + heights[pieces.size() - 1] - 1);
        for (int i = 0; i < pieces.size(); i++) {
            HudPiece piece = pieces.get(i);
            piece.drawer().draw(graphics, band.left(), tops[i], band.room());
            left = Math.min(left, band.centre() - (Math.min(band.room(), piece.width()) + 1) / 2);
        }
        bottom = tops[pieces.size() - 1] + heights[pieces.size() - 1];
        HudKeepOut.claim("top_centre", graphics, band.left(), tops[0], band.left() + band.room(), bottom);
    }

    /**
     * Starts a frame: the stack's ends are the boss bars' until a piece shows, and the bars are noted afresh. Also a frame it is hidden in
     * ({@link HiddenLayers}), so the pinned objective still goes under the boss bars. Gives where the boss bars end.
     */
    static int start(int guiWidth) {
        int boss = bossBottom;
        bottom = boss;
        left = bossWidest > 0 ? guiWidth / 2 - (bossWidest + 1) / 2 : guiWidth;
        bossBottom = 0;
        bossWidest = 0;
        return boss;
    }

    /** Where the stack, or the boss bars over it, ended this frame: 0 when nothing showed. */
    public static int bottom() {
        return bottom;
    }

    /**
     * The top for a box {@code w} by {@code h} at {@code x, y} that another mod draws at the top centre (Jade's), moved under the stack
     * (or the boss bars over it) when it would cover it: the stack stays where it is and the other box moves.
     */
    public static int below(int x, int y, int w, int h, int guiWidth) {
        if (bottom <= 0 || left >= guiWidth) {
            return y;
        }
        return KeepOut.below(x, y, w, h, List.of(new int[] {left, 0, guiWidth - left, bottom}), 2);
    }

    /** Where the stack, or the boss bars over it, started on the left this frame: the screen's width when nothing showed. */
    public static int left() {
        return left;
    }
}
