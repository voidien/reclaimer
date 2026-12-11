package com.voidreclaimer.client.hud;

import com.mojang.math.Axis;
import com.voidreclaimer.blackhole.Gravimeter;
import com.voidreclaimer.client.ClientResets;
import com.voidreclaimer.network.GravimeterPayload;
import com.voidreclaimer.network.KnownBlackHolesPayload;
import com.voidreclaimer.space.ModDimensions;
import java.util.Optional;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * A Gravimeter's reading ({@link GravimeterPayload}, black holes Phase 3): the nearest black hole's bearing as an arrow at the screen's
 * edge, and, near enough, a full mark with its kind and distance. A black hole the found marks show already ({@link BlackHoleMarkLayer})
 * gets only its kind beside that mark. Deep space only; an ion storm blinds it, as it does any sensor.
 */
public final class GravimeterLayer {
    private static final int MARGIN = 24;
    private static final int BOTTOM_MARGIN = 72;
    /** The arrow's length from its tip, in GUI pixels. */
    private static final int ARROW = 6;

    private static volatile GravimeterPayload reading = GravimeterPayload.NONE;

    static {
        ClientResets.register("gravimeter", () -> reading.reading().isPresent() ? 1 : 0, () -> reading = GravimeterPayload.NONE);
    }

    private GravimeterLayer() {}

    /** Installed as {@link GravimeterPayload#clientHandler}. */
    public static void onReading(GravimeterPayload payload) {
        reading = payload;
    }

    /** The orbit of the vessel the player rides, as the server last sent it ({@link GravimeterPayload#vessel}), or none. */
    public static Optional<GravimeterPayload.Vessel> vessel() {
        return reading.vessel();
    }

    /** A kind's name: its lang key {@code black_hole_kind.<namespace>.<path>}, else its path. */
    static Component kindName(ResourceLocation kind) {
        return Component.translatableWithFallback("black_hole_kind." + kind.getNamespace() + "." + kind.getPath(), kind.getPath());
    }

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        GravimeterPayload.Reading read = reading.reading().orElse(null);
        if (read == null || mc.options.hideGui || mc.level == null || !mc.level.dimension().equals(ModDimensions.DEEP_SPACE)
                || !(mc.getCameraEntity() instanceof Player player) || !Gravimeter.has(player) || WeatherScramble.of(mc.level) > 0f) {
            return;
        }
        Vec3 eyes = player.getEyePosition();
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        ScreenProjection.Point point = ScreenProjection.project(mc.gameRenderer.getMainCamera(), read.centre().subtract(eyes).normalize(), HudFov.current(),
                width, height, MARGIN, BOTTOM_MARGIN);
        int colour = BlackHoleMarkLayer.COLOUR;
        if (!read.full()) {
            EdgeBearing.Bearing bearing = EdgeBearing.of(point.x(), point.y(), width, height, MARGIN, BOTTOM_MARGIN);
            arrow(graphics, bearing, colour);
            return;
        }
        point = HudKeepOut.clear(point);
        Component label;
        if (markedAlready(read)) {
            label = Component.translatable("hud.void_reclaimer.gravimeter.kind", kindName(read.kind()));
        } else {
            // A mark of its own keeps off the marks drawn before it; a label for the hole's mark stays by that mark.
            point = HudKeepOut.apart(point);
            MarkerShape.BLACK_HOLE.draw(graphics, point.x(), point.y(), colour);
            label = Component.translatable("hud.void_reclaimer.gravimeter.mark", kindName(read.kind()), Math.round(read.centre().distanceTo(eyes)));
        }
        MarkLabels.add(point.x(), point.y(), label, colour);
    }

    /** Whether the found marks draw this black hole this frame. */
    private static boolean markedAlready(GravimeterPayload.Reading read) {
        KnownBlackHolesPayload known = BlackHoleMarkLayer.known();
        return known.here() && !BlackHoleMarkLayer.hidden() && known.holes().stream().anyMatch(hole -> hole.centre().equals(read.centre()));
    }

    /** An arrowhead at the bearing's point, its tip out toward the border. */
    private static void arrow(GuiGraphics graphics, EdgeBearing.Bearing bearing, int colour) {
        graphics.pose().pushPose();
        graphics.pose().translate(bearing.x(), bearing.y(), 0);
        // Drawn pointing down the screen (+y), its tip at the origin, then turned to the bearing: (0, 1) turned by angle - 90 degrees.
        graphics.pose().mulPose(Axis.ZP.rotation((float) (bearing.angle() - Math.PI / 2)));
        for (int i = 0; i < ARROW; i++) {
            graphics.fill(-i, -i - 1, i + 1, -i, colour);
        }
        graphics.pose().popPose();
    }
}
