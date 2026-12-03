package com.voidreclaimer.client.hud;

import com.voidreclaimer.client.screen.Kit;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.station.StationList;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import java.util.List;

/**
 * Edge-pinned markers for the nearest stations of this level, name and distance, like the death marker. Stations within
 * {@value #ARRIVED} blocks are not marked (you are there). Drawn through {@link GuiGraphics} only.
 */
public final class StationMarkerLayer {
    static final double ARRIVED = 24.0;
    static final int MOST = 3;
    static final int COLOR = Kit.CYAN;
    private static final int MARGIN = 24;
    private static final int BOTTOM_MARGIN = 72;
    /** The nearest few stations and their labels, found and measured once a tick. */
    private static final PerTick<List<EdgeMark>> SHOWN = new PerTick<>();

    private StationMarkerLayer() {}

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.level == null || !(mc.getCameraEntity() instanceof Player player)) {
            return;
        }
        StationList stations = mc.level.getData(ModAttachments.STATIONS);
        Vec3 eyes = player.getEyePosition();
        Font font = mc.font;
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        List<EdgeMark> shown = SHOWN.get(player, () -> EdgeMark.nearestFirst(stations.farthestFirstNearest(eyes, ARRIVED, MOST), eyes, MOST,
                StationList.Entry::position, station -> COLOR,
                (station, distance) -> Component.translatable("hud.void_reclaimer.station_marker", station.name(), distance), font::width));
        for (EdgeMark station : shown) {
            ScreenProjection.Point point = ScreenProjection.project(mc.gameRenderer.getMainCamera(), station.at().subtract(eyes).normalize(),
                    HudFov.current(), width, height, MARGIN, BOTTOM_MARGIN);
            point = HudKeepOut.mark(point);
            MarkerShape.STATION.draw(graphics, point.x(), point.y(), COLOR);
            MarkLabels.add(point.x(), point.y(), station.label(), station.labelWidth(), COLOR);
        }
    }
}
