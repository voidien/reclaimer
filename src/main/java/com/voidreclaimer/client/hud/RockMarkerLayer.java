package com.voidreclaimer.client.hud;

import com.voidreclaimer.helper.WatchMarks;
import com.voidreclaimer.weather.DebrisRock;
import com.voidreclaimer.weather.StormScanner;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * A small mark towards a debris rock, on the screen's edge when it is out of view: with a Storm Scanner, each rock in the air nearby; and,
 * scanner or not, each rock on course for a pad one of the player's own watch drones watches from (the watch drone, PR 4, 2026-11-19), as
 * far as the client sees the drone.
 */
public final class RockMarkerLayer {
    static final int COLOR = 0xFFFFC080;
    /** A rock starts this far off, so nothing is further when it matters. */
    private static final double REACH = 48.0;
    private static final int MARGIN = 24;
    private static final int BOTTOM_MARGIN = 72;
    /** Where the rocks near the body are, looked for once a tick: they only move on a tick. */
    private static final PerTick<List<Vec3>> ROCKS = new PerTick<>();

    private RockMarkerLayer() {}

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.level == null || !(mc.getCameraEntity() instanceof Player player) || WeatherScramble.of(mc.level) > 0f) {
            return;
        }
        Vec3 eyes = player.getEyePosition();
        List<Vec3> rocks = ROCKS.get(player, () -> marked(mc.level, player, StormScanner.has(player)));
        for (Vec3 rock : rocks) {
            ScreenProjection.Point point = ScreenProjection.project(mc.gameRenderer.getMainCamera(), rock.subtract(eyes).normalize(),
                    HudFov.current(), graphics.guiWidth(), graphics.guiHeight(), MARGIN, BOTTOM_MARGIN);
            point = HudKeepOut.clear(point);
            MarkerShape.ROCK.drawOutlined(graphics, point.x(), point.y(), COLOR, MarkerShape.OUTLINE);
            MarkLabels.add(point.x(), point.y(), null, COLOR);
        }
    }

    /** Where the rocks to mark are: near the body with a Storm Scanner, and on course for the pads the player's watch drones watch from. */
    static List<Vec3> marked(Level level, Player player, boolean scanner) {
        Set<DebrisRock> rocks = new LinkedHashSet<>();
        if (scanner) {
            rocks.addAll(level.getEntitiesOfClass(DebrisRock.class, player.getBoundingBox().inflate(REACH)));
        }
        rocks.addAll(WatchMarks.onCourse(level, player));
        return rocks.stream().map(Entity::position).toList();
    }
}
