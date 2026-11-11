package com.voidreclaimer.client.hud;

import com.voidreclaimer.client.screen.Kit;
import com.voidreclaimer.earth.PortalLinks;
import com.voidreclaimer.earth.RuinedEarth;
import com.voidreclaimer.registry.ModAttachments;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * The way home on ruined Earth (UI 6.4c): an edge-pinned marker, the gate's two posts, pointing at the return gate to deep space,
 * with its distance, like the death marker. Shown on the planet once the gate stands, and not within {@value #ARRIVED} blocks of it.
 * The gate comes from the synced {@code portal_links} attachment of the Earth level.
 */
public final class WayHomeLayer {
    static final double ARRIVED = 16.0;
    /** The accent colour, as the Planetary Grid's Earth marks (the owner's answer of 2026-11-07). */
    private static final int COLOR = Kit.ACCENT;
    private static final int MARGIN = 24;
    private static final int BOTTOM_MARGIN = 72;
    /** The gate and its label, or nothing off the planet, before the gate stands or close to it: worked out once a tick. */
    private static final PerTick<List<EdgeMark>> SHOWN = new PerTick<>();

    private WayHomeLayer() {}

    /** The middle of the return gate's opening, or nothing before it stands. */
    static Optional<Vec3> gateMiddle(PortalLinks links) {
        return links.gate().map(gate -> gate.rect().centerBottom().add(0, gate.height() / 2.0, 0));
    }

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.level == null || !RuinedEarth.is(mc.level) || !(mc.getCameraEntity() instanceof Player player)) {
            return;
        }
        Vec3 eyes = player.getEyePosition();
        Font font = mc.font;
        List<EdgeMark> shown = SHOWN.get(player, () -> {
            Optional<Vec3> gate = gateMiddle(mc.level.getData(ModAttachments.PORTAL_LINKS));
            if (gate.isEmpty() || eyes.distanceTo(gate.get()) <= ARRIVED) {
                return List.of();
            }
            return EdgeMark.nearestFirst(List.of(gate.get()), eyes, 1, at -> at, at -> COLOR,
                    (at, distance) -> Component.translatable("hud.void_reclaimer.way_home", distance), font::width);
        });
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        for (EdgeMark mark : shown) {
            ScreenProjection.Point point = ScreenProjection.project(mc.gameRenderer.getMainCamera(), mark.at().subtract(eyes).normalize(),
                    mc.options.fov().get(), width, height, MARGIN, BOTTOM_MARGIN);
            point = HudKeepOut.clear(point);
            MarkerShape.GATE.draw(graphics, point.x(), point.y(), COLOR);
            int textWidth = mark.labelWidth();
            int textX = Mth.clamp(point.x() - textWidth / 2, 2, width - textWidth - 2);
            boolean up = point.y() > height / 2;
            int textY = HudKeepOut.label(textX, point.y() + (up ? -12 : 5), textWidth, up);
            graphics.drawString(font, mark.label(), textX, textY, COLOR);
        }
    }
}
