package com.voidreclaimer.client.hud;

import com.voidreclaimer.weather.DebrisRock;
import com.voidreclaimer.weather.StormScanner;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** With a Storm Scanner: a small mark towards each debris rock in the air nearby, on the screen's edge when it is out of view. */
public final class RockMarkerLayer {
    private static final int COLOR = 0xFFFFC080;
    /** A rock starts this far off, so nothing is further when it matters. */
    private static final double REACH = 48.0;
    private static final int MARGIN = 24;
    private static final int BOTTOM_MARGIN = 72;
    private static final int HALF_SIZE = 1;

    private RockMarkerLayer() {}

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.level == null || !(mc.getCameraEntity() instanceof Player player) || !StormScanner.has(player) || WeatherScramble.of(mc.level) > 0f) {
            return;
        }
        Vec3 eyes = player.getEyePosition();
        for (DebrisRock rock : mc.level.getEntitiesOfClass(DebrisRock.class, player.getBoundingBox().inflate(REACH))) {
            ScreenProjection.Point point = ScreenProjection.project(mc.gameRenderer.getMainCamera(), rock.position().subtract(eyes).normalize(),
                    mc.options.fov().get(), graphics.guiWidth(), graphics.guiHeight(), MARGIN, BOTTOM_MARGIN);
            graphics.fill(point.x() - HALF_SIZE, point.y() - HALF_SIZE, point.x() + HALF_SIZE + 1, point.y() + HALF_SIZE + 1, COLOR);
        }
    }
}
