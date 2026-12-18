package com.voidreclaimer.client.hud;

import com.voidreclaimer.client.render.camera.CameraFeeds;
import com.voidreclaimer.client.render.camera.FeedPanel;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.HudLinks;
import com.voidreclaimer.client.ClientResets;
import com.voidreclaimer.client.screen.Kit;
import com.voidreclaimer.marks.ProgramPanel;
import com.voidreclaimer.network.HudPanelsPayload;
import java.util.List;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * The program area (docs/design/ui.md, "HUD Link"; the {@code hud-link-cc} PR): what the player's computers draw on the {@code "hud"}
 * display (the {@code display} API), a panel each ({@link HudPanelsPayload}), in one column against the screen's right edge ({@link ProgramPanelsLayout}). It starts under
 * the top pieces that reach its column (the signal bars, the map, the swarm's lines, the top centre's; {@link HudKeepOut#topPiecesBottom})
 * and ends over the vessel's cluster and vanilla's stacks over the hotbar's right half, where nothing else of the HUD stands; each panel is
 * a dim plate with the computer's label in cyan over its lines and gauges, and the camera feed it shows under them ({@code cam-display-feed}:
 * the live picture, else SENSOR, else "CAMERA n", as a Video Screen). It claims its box, so the marks and their labels keep out of it.
 * Shown only while the body's core carries a HUD Link (the server sends nothing without one, and clears what it sent when the Link comes
 * out); {@code program_panels} in {@code hud.hiddenLayers} hides it.
 */
public final class ProgramPanelsLayer {
    public static final ResourceLocation ID = VoidReclaimer.id("program_panels");
    /** From the screen's right edge, as the top right corner's pieces. */
    private static final int MARGIN = 6;
    /** Below the top pieces and over the clusters at the foot. */
    private static final int GAP = 4;
    /** The column's room at most: a third of a 420 px GUI. */
    private static final int WIDEST = 140;

    private static volatile List<ProgramPanel> panels = List.of();

    static {
        ClientResets.register("program panels", () -> panels.size(), () -> panels = List.of());
    }

    private ProgramPanelsLayer() {}

    /** Installed as {@link HudPanelsPayload#clientHandler}. */
    public static void onPanels(HudPanelsPayload payload) {
        panels = payload.panels();
    }

    /** The panels this client holds now: for {@code /vrclient} and a test. */
    public static List<ProgramPanel> panels() {
        return panels;
    }

    /** A panel's title: the computer's label, or "Computer #12". */
    static String title(ProgramPanel panel) {
        return panel.title().isEmpty() ? Component.translatable("hud.void_reclaimer.program_panels.computer", panel.computer()).getString() : panel.title();
    }

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        List<ProgramPanel> now = panels;
        if (now.isEmpty() || mc.options.hideGui || !(mc.getCameraEntity() instanceof Player player) || !HudLinks.fitted(player)) {
            return;
        }
        int guiWidth = graphics.guiWidth();
        int guiHeight = graphics.guiHeight();
        int right = guiWidth - MARGIN;
        int room = Math.min(WIDEST, guiWidth / 3);
        int top = Math.max(MARGIN, HudKeepOut.topPiecesBottom(right - room) + GAP);
        int bottom = Math.min(RightOfHotbarLayer.top(), guiHeight - mc.gui.rightHeight) - GAP;
        ProgramPanelsLayout.Placed placed = ProgramPanelsLayout.place(now, ProgramPanelsLayer::title, mc.font::width, top, bottom, room);
        if (placed.rows().isEmpty()) {
            return;
        }
        int left = right - placed.width();
        Vec3 eye = player.getEyePosition(deltaTracker.getGameTimeDeltaPartialTick(true));
        for (ProgramPanelsLayout.Plate plate : placed.plates()) {
            HudPlate.draw(graphics, left, plate.top(), right, plate.bottom());
        }
        for (ProgramPanelsLayout.Row row : placed.rows()) {
            int y = row.y() + 1;
            switch (row.kind()) {
                case TITLE -> graphics.drawString(mc.font, row.text(), left, y, Kit.CYAN, false);
                case LINE -> graphics.drawString(mc.font, row.text(), left, y, colour(row.colour(), Kit.TEXT), false);
                case GAUGE -> {
                    int colour = colour(row.colour(), Kit.CYAN);
                    String percent = ProgramPanelsLayout.percent(row.value());
                    graphics.drawString(mc.font, row.text(), left, y, Kit.TEXT, false);
                    graphics.drawString(mc.font, percent, right - mc.font.width(percent), y, Kit.DIM, false);
                    int barTop = row.y() + ProgramPanelsLayout.ROW;
                    graphics.fill(left, barTop, right, barTop + ProgramPanelsLayout.BAR, Kit.INSET);
                    int filled = Math.round(placed.width() * row.value());
                    if (filled > 0) {
                        graphics.fill(left, barTop, left + filled, barTop + ProgramPanelsLayout.BAR, colour);
                    }
                }
                case FEED -> {
                    // Watched on the HUD wherever its camera is: told each frame it is drawn, so it counts toward the cap.
                    long key = CameraFeeds.watched(new HudFeed(row.camera()), row.camera(), eye.x, eye.y, eye.z, null);
                    FeedPanel.drawGui(graphics, key, row.camera(), left, row.y() + ProgramPanelsLayout.FEED_GAP, right, row.y() + row.height());
                }
            }
        }
        int first = placed.plates().getFirst().top();
        int last = placed.rows().getLast().y() + Math.max(ProgramPanelsLayout.GAUGE_ROW, placed.rows().getLast().height());
        HudKeepOut.claim("program_panels", graphics, left - HudPlate.PAD, first - HudPlate.PAD, guiWidth, last + HudPlate.PAD);
    }

    /**
     * Whose a feed on the HUD is ({@link CameraFeeds#watched}): one key a camera, so two panels showing one camera share its picture
     * as two screens do.
     */
    private record HudFeed(int camera) {}

    /** A program's colour made solid, or {@code otherwise} for none. */
    private static int colour(int programs, int otherwise) {
        return programs == ProgramPanel.NO_COLOUR ? otherwise : 0xFF000000 | programs;
    }
}
