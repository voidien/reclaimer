package com.voidreclaimer.client.hud;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.client.ClientResets;
import com.voidreclaimer.client.screen.Kit;
import com.voidreclaimer.dyson.SwarmUplink;
import com.voidreclaimer.network.SwarmStatusPayload;
import java.util.List;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

/**
 * A Swarm Uplink's reading ({@link SwarmStatusPayload}, the Dyson plan's {@code swarm-hud-module}): two short lines in the top right
 * corner, right-aligned under the signal bars and the map, "SWARM 51, TIER 2" and the next flare ("FLARE IN 45 s", "FLARE: 30 s LEFT" or
 * "NO FLARE SEEN"). Drawn at the corner's size ({@link HudCorners#topRight}), and the stack at the top centre keeps left of it as of the
 * bars and map ({@link #width}). An ion storm blinds it, as it does any sensor.
 */
public final class SwarmStatusLayer {
    public static final ResourceLocation ID = VoidReclaimer.id("swarm_status");
    /** From the screen's right edge, as the signal bars and the map. */
    private static final int MARGIN = 6;
    /** Below what stands over it in the corner. */
    private static final int GAP = 4;

    private static volatile SwarmStatusPayload reading = SwarmStatusPayload.NONE;

    static {
        ClientResets.register("swarm uplink", () -> reading.status().isPresent() ? 1 : 0, () -> reading = SwarmStatusPayload.NONE);
    }

    private SwarmStatusLayer() {}

    /** Installed as {@link SwarmStatusPayload#clientHandler}. */
    public static void onStatus(SwarmStatusPayload payload) {
        reading = payload;
    }

    /** One line: its words and colour. */
    public record Line(Component text, int colour) {}

    /** The lines for one reading: the swarm and its tier, then the flare coming, here or none. */
    public static List<Line> lines(SwarmStatusPayload.Status status) {
        Line swarm = new Line(Component.translatable("hud.void_reclaimer.swarm_uplink.swarm", status.live(), status.tier()), Kit.TEXT);
        Line flare;
        if (status.flareLeft() > 0) {
            flare = new Line(Component.translatable("hud.void_reclaimer.swarm_uplink.flare_here", status.flareLeft()), Kit.CRITICAL);
        } else if (status.flareIn() > 0) {
            flare = new Line(Component.translatable("hud.void_reclaimer.swarm_uplink.flare_in", status.flareIn()), Kit.CAUTION);
        } else {
            flare = new Line(Component.translatable("hud.void_reclaimer.swarm_uplink.no_flare"), Kit.DIM);
        }
        return List.of(swarm, flare);
    }

    private static boolean shown(Minecraft mc) {
        return reading.status().isPresent() && !mc.options.hideGui && mc.level != null && mc.getCameraEntity() instanceof Player player
                && SwarmUplink.has(player) && WeatherScramble.of(mc.level) <= 0f;
    }

    /** How far the lines reach in from the screen's right edge, in the corner's frame; 0 while they don't show. */
    static int width(Minecraft mc) {
        if (!shown(mc)) {
            return 0;
        }
        int widest = 0;
        for (Line line : lines(reading.status().get())) {
            widest = Math.max(widest, mc.font.width(line.text()));
        }
        return MARGIN + widest + HudPlate.PAD;
    }

    /** Where the lines start: under the map, or else under the signal bars, or at the corner's margin. */
    static int top(int barsBottom, int mapBottom) {
        int over = Math.max(barsBottom, mapBottom);
        return over > 0 ? over + GAP : MARGIN;
    }

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        if (!shown(mc)) {
            return;
        }
        List<Line> lines = lines(reading.status().get());
        int right = graphics.guiWidth() - MARGIN;
        int widest = lines.stream().mapToInt(line -> mc.font.width(line.text())).max().orElse(0);
        int top = top(SignalBarsLayer.bottom(mc), SignalMapperLayer.bottom(mc));
        int bottom = top + lines.size() * HudPiece.ROW - 1;
        HudPlate.draw(graphics, right - widest, top, right, bottom);
        for (int i = 0; i < lines.size(); i++) {
            Line line = lines.get(i);
            graphics.drawString(mc.font, line.text(), right - mc.font.width(line.text()), top + i * HudPiece.ROW + 1, line.colour());
        }
        HudKeepOut.claim("swarm_status", graphics, right - widest - HudPlate.PAD, top - HudPlate.PAD, graphics.guiWidth(), bottom + HudPlate.PAD);
    }
}
