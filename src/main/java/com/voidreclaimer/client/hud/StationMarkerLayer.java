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
 * Edge-pinned markers for the nearest stations of this level, name and distance, like the death marker, drawn by {@link MarkLayer}. Stations within
 * {@value #ARRIVED} blocks are not marked (you are there), nor another player's stations ({@link StationList.Entry#shownTo}). Drawn through {@link GuiGraphics} only.
 */
public final class StationMarkerLayer implements MarkSource {
    static final double ARRIVED = 24.0;
    static final int MOST = 3;
    static final int COLOR = Kit.CYAN;
    private static final MarkLayer LAYER = new MarkLayer(new StationMarkerLayer());

    private StationMarkerLayer() {}

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        LAYER.render(graphics, deltaTracker);
    }

    @Override
    public List<Mark> marks(Minecraft mc, Player player, Vec3 eyes, Font font) {
        StationList stations = mc.level.getData(ModAttachments.STATIONS);
        return MarkLayer.nearestFirst(stations.farthestFirstNearest(eyes, ARRIVED, MOST, entry -> entry.shownTo(player.getUUID())), eyes, MOST, StationList.Entry::position,
                MarkerShape.STATION, station -> COLOR,
                (station, distance) -> Component.translatable("hud.void_reclaimer.station_marker", station.name(), distance), font::width);
    }
}
