package com.voidreclaimer.client.hud;

import com.voidreclaimer.link.WreckFinder;
import com.voidreclaimer.network.WreckFinderPayload;
import java.util.List;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** A Wreck Finder's marks: a dot on or at the edge of the screen for each wreck, shell and the home body, with how far off the nearest few are. An ion storm blinds it, as it does any sensor. */
public final class WreckFinderLayer {
    private static final int WRECK = 0xFFFFB74D;
    private static final int SHELL = 0xFF80DEEA;
    private static final int HOME = 0xFFC5E1A5;
    private static final int MARGIN = 24;
    private static final int BOTTOM_MARGIN = 72;
    private static final int LABELLED = 4;
    private static final int LINE = 10;
    /** Marks arrive once a second: after this the body has lost its Finder, or left the level. */
    private static final int STALE_TICKS = 60;

    private static List<WreckFinder.Mark> marks = List.of();
    private static long heardAt;
    /** The marks nearest first, the nearest few labelled: sorted and measured once a tick. */
    private static final PerTick<List<EdgeMark>> SHOWN = new PerTick<>();

    private WreckFinderLayer() {}

    /** Installed as {@link WreckFinderPayload#clientHandler}. */
    public static void onMarks(WreckFinderPayload payload) {
        marks = payload.marks();
        Minecraft mc = Minecraft.getInstance();
        heardAt = mc.level == null ? 0 : mc.level.getGameTime();
    }

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.level == null || !(mc.getCameraEntity() instanceof Player player)
                || !WreckFinder.has(player) || mc.level.getGameTime() - heardAt > STALE_TICKS || WeatherScramble.of(mc.level) > 0f) {
            return;
        }
        Vec3 eyes = player.getEyePosition();
        List<EdgeMark> shown = SHOWN.get(player, () -> EdgeMark.nearestFirst(marks, eyes, LABELLED, WreckFinder.Mark::at,
                mark -> mark.home() ? HOME : mark.wreck() ? WRECK : SHELL,
                (mark, distance) -> Component.translatable(mark.home() ? "hud.void_reclaimer.wreck_finder.home" : mark.wreck() ? "hud.void_reclaimer.wreck_finder.wreck" : "hud.void_reclaimer.wreck_finder.shell", distance),
                mc.font::width));
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        List<int[]> labels = new java.util.ArrayList<>();
        for (EdgeMark mark : shown) {
            ScreenProjection.Point point = ScreenProjection.project(mc.gameRenderer.getMainCamera(), mark.at().subtract(eyes).normalize(), mc.options.fov().get(), width, height, MARGIN, BOTTOM_MARGIN);
            point = HudKeepOut.clear(point);
            MarkerShape.WRECK.draw(graphics, point.x(), point.y(), mark.colour());
            if (mark.label() != null) {
                int textWidth = mark.labelWidth();
                int x = Mth.clamp(point.x() - textWidth / 2, 2, width - textWidth - 2);
                int step = point.y() > height / 2 ? -LINE : LINE;
                int y = point.y() + (step < 0 ? -12 : 5);
                // Marks that way all land on the same edge: each label goes clear of those drawn already.
                for (int[] taken : labels) {
                    if (x < taken[0] + taken[2] && taken[0] < x + textWidth && Math.abs(y - taken[1]) < LINE) {
                        y = taken[1] + step;
                    }
                }
                y = HudKeepOut.labelY(x, y, textWidth);
                labels.add(new int[] {x, y, textWidth});
                graphics.drawString(mc.font, mark.label(), x, y, mark.colour());
            }
        }
    }
}
