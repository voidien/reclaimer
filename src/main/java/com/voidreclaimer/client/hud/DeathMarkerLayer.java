package com.voidreclaimer.client.hud;

import com.voidreclaimer.core.DeathMarker;
import com.voidreclaimer.registry.ModAttachments;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Screen-edge marker pointing to where the AI last died, and to the wreck it left there. */
public final class DeathMarkerLayer {
    private static final int COLOR = 0xFFFF8A80;
    private static final int MARGIN = 24;
    private static final int BOTTOM_MARGIN = 72;
    /** Where the body was lost and the label, or nothing while it is in another level or close: worked out once a tick. */
    private static final PerTick<List<EdgeMark>> SHOWN = new PerTick<>();

    private DeathMarkerLayer() {}

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || !(mc.getCameraEntity() instanceof Player player)) {
            return;
        }
        Vec3 eyes = player.getEyePosition();
        Font font = mc.font;
        List<EdgeMark> shown = SHOWN.get(player, () -> {
            Optional<GlobalPos> pos = player.getData(ModAttachments.DEATH_MARKER).pos();
            if (pos.isEmpty() || pos.get().dimension() != player.level().dimension()
                    || eyes.distanceTo(Vec3.atCenterOf(pos.get().pos())) <= DeathMarker.ARRIVE_DISTANCE) {
                return List.of();
            }
            return EdgeMark.nearestFirst(List.of(Vec3.atCenterOf(pos.get().pos())), eyes, 1, at -> at, at -> COLOR,
                    (at, distance) -> Component.translatable("hud.void_reclaimer.death_marker", distance), font::width);
        });
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        for (EdgeMark mark : shown) {
            ScreenProjection.Point point = ScreenProjection.project(mc.gameRenderer.getMainCamera(), mark.at().subtract(eyes).normalize(),
                    mc.options.fov().get(), width, height, MARGIN, BOTTOM_MARGIN);
            point = HudKeepOut.clear(point);
            MarkerShape.DEATH.draw(graphics, point.x(), point.y(), COLOR);
            int textWidth = mark.labelWidth();
            int textX = Mth.clamp(point.x() - textWidth / 2, 2, width - textWidth - 2);
            boolean up = point.y() > height / 2;
            int textY = HudKeepOut.label(textX, point.y() + (up ? -12 : 5), textWidth, up);
            graphics.drawString(font, mark.label(), textX, textY, COLOR);
        }
    }
}
