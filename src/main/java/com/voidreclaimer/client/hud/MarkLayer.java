package com.voidreclaimer.client.hud;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.ToIntFunction;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * The one drawer of the HUD's marker layers (docs/design/ui.md, "Marker layers"): each layer is a {@link MarkSource} drawn by one of these,
 * registered under the layer's own id, and shown only while its source says so ({@link MarkSource#shown}). Its marks are found once a tick ({@link PerTick}); each frame they are projected with the camera as
 * it turns (as the source has them look this frame, {@link MarkSource#frame}), kept out of the HUD's pieces, drawn as their shape (in a ring
 * of its outline colour, for a mark that has one; dimmed at the screen's edge, for a mark that dims) and their labels handed to
 * {@link MarkLabels}, which places all the layers' labels together, but for an unlabelled mark that stands where it points ({@link MarkSource#apart}). Drawn through {@link GuiGraphics} only.
 */
final class MarkLayer {
    /** How far from the screen's sides and top, and from its bottom, a mark off the screen is pinned. */
    static final int MARGIN = 24;
    static final int BOTTOM_MARGIN = 72;

    private final MarkSource source;
    private final PerTick<List<MarkSource.Mark>> shown = new PerTick<>();

    MarkLayer(MarkSource source) {
        this.source = source;
    }

    void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.level == null || !(mc.getCameraEntity() instanceof Player player)
                || !source.shown(mc, player)) {
            return;
        }
        Vec3 eyes = player.getEyePosition();
        List<MarkSource.Mark> marks = shown.get(player, () -> source.marks(mc, player, eyes, mc.font));
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        boolean apart = source.apart();
        for (MarkSource.Mark tick : marks) {
            MarkSource.Mark mark = source.frame(tick, eyes, deltaTracker);
            ScreenProjection.Point point = ScreenProjection.project(mc.gameRenderer.getMainCamera(),
                    source.at(mark, deltaTracker).subtract(eyes).normalize(), HudFov.current(), width, height, MARGIN, BOTTOM_MARGIN);
            point = apart ? HudKeepOut.mark(point) : HudKeepOut.clear(point);
            int colour = mark.colour(point.onScreen());
            if (mark.outlined()) {
                mark.shape().drawOutlined(graphics, point.x(), point.y(), colour, mark.outline());
            } else {
                mark.shape().draw(graphics, point.x(), point.y(), colour);
            }
            if (apart || mark.label() != null) {
                MarkLabels.add(point.x(), point.y(), mark.label(), mark.labelWidth(), mark.colour());
            }
        }
    }

    /**
     * {@code things} as marks of {@code shape}, nearest {@code eyes} first, each where {@code at} puts it, the nearest {@code labelled} with
     * a label from {@code label} given the thing and how far off it is in whole blocks, measured by {@code width}.
     */
    static <T> List<MarkSource.Mark> nearestFirst(List<T> things, Vec3 eyes, int labelled, Function<T, Vec3> at, MarkerShape shape,
                                                  ToIntFunction<T> colour, BiFunction<T, Long, Component> label, ToIntFunction<Component> width) {
        List<EdgeMark> sorted = EdgeMark.nearestFirst(things, eyes, labelled, at, colour, label, width);
        List<MarkSource.Mark> out = new ArrayList<>(sorted.size());
        for (EdgeMark mark : sorted) {
            out.add(new MarkSource.Mark(mark.at(), shape, mark.colour(), mark.label(), mark.labelWidth()));
        }
        return out;
    }
}
