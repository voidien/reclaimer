package com.voidreclaimer.client.hud;

import com.voidreclaimer.link.WreckFinder;
import com.voidreclaimer.network.WreckFinderPayload;
import java.util.Comparator;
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
        List<WreckFinder.Mark> nearest = marks.stream().sorted(Comparator.comparingDouble(mark -> mark.at().distanceToSqr(eyes))).toList();
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        List<int[]> labels = new java.util.ArrayList<>();
        for (int i = 0; i < nearest.size(); i++) {
            WreckFinder.Mark mark = nearest.get(i);
            int colour = mark.home() ? HOME : mark.wreck() ? WRECK : SHELL;
            ScreenProjection.Point point = ScreenProjection.project(mc.gameRenderer.getMainCamera(), mark.at().subtract(eyes).normalize(), mc.options.fov().get(), width, height, MARGIN, BOTTOM_MARGIN);
            graphics.fill(point.x() - 2, point.y() - 2, point.x() + 2, point.y() + 2, colour);
            if (i < LABELLED) {
                Component label = Component.translatable(mark.home() ? "hud.void_reclaimer.wreck_finder.home" : mark.wreck() ? "hud.void_reclaimer.wreck_finder.wreck" : "hud.void_reclaimer.wreck_finder.shell", Math.round(mark.at().distanceTo(eyes)));
                int textWidth = mc.font.width(label);
                int x = Mth.clamp(point.x() - textWidth / 2, 2, width - textWidth - 2);
                int step = point.y() > height / 2 ? -LINE : LINE;
                int y = point.y() + (step < 0 ? -12 : 5);
                // Marks that way all land on the same edge: each label goes clear of those drawn already.
                for (int[] taken : labels) {
                    if (x < taken[0] + taken[2] && taken[0] < x + textWidth && Math.abs(y - taken[1]) < LINE) {
                        y = taken[1] + step;
                    }
                }
                labels.add(new int[] {x, y, textWidth});
                graphics.drawString(mc.font, label, x, y, colour);
            }
        }
    }
}
