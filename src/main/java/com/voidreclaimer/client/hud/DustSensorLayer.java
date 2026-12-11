package com.voidreclaimer.client.hud;

import com.voidreclaimer.client.input.ClientSensorController;
import com.voidreclaimer.client.screen.Kit;
import com.voidreclaimer.dust.DustCloud;
import com.voidreclaimer.dust.DustField;
import com.voidreclaimer.dust.DustKinds;
import com.voidreclaimer.dust.DustSensor;
import com.voidreclaimer.dust.SensorPulse;
import com.voidreclaimer.network.SensorEchoPayload;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import java.util.List;
import javax.annotation.Nullable;

/**
 * Dust Sensor HUD (only with a sensor):
 * <ul>
 *   <li>inside a cloud: kind, local density, and screen-edge markers for the core and the nearest edge;</li>
 *   <li>outside: the hum's signal bar;</li>
 *   <li>after a pulse: the fuzzy echo marker, kept until the next pulse is ready ({@code EchoTiming}).</li>
 * </ul>
 * The lines are pieces of the stack at the top centre ({@link TopCentreLayer}); the markers are drawn here. Nothing is drawn in the world;
 * clouds stay invisible.
 */
public final class DustSensorLayer {
    /** A line of the sensor's, with the 2 px under it. */
    static final int LINE = 11;
    /** A bar and the 2 px under it. */
    static final int BAR_PIECE = 5;
    private static final int BAR_WIDTH = 100;
    private static final int BAR_HEIGHT = 3;
    /** Between the dust icon and the title. */
    private static final int ICON_GAP = 3;
    /**
     * The colour of the words by a pulse's echo, without its fade, and of the mark of an echo that names no kind. The mark of one that
     * does is in the colour of its cloud's dust (the owner's answer of 2026-11-24, row {@code n1123p-pulse-same-kind}); the words are
     * not, since a dark dust (Carbon) would not read as text on black.
     */
    static final int ECHO_COLOUR = 0xFFE08A;
    private static final int MARKER_MARGIN = 24;
    /** Keeps pinned markers above the hotbar, health/energy bars and the flight readout. */
    private static final int MARKER_BOTTOM_MARGIN = 72;
    private static final int TEXT = Kit.TEXT & 0xFFFFFF;

    /** What the sensor reads at the eyes, sampled once a tick for the markers and the lines both. */
    private static final PerTick<DustField.Sample> SAMPLE = new PerTick<>();

    private DustSensorLayer() {}

    /** The densest cloud at {@code player}'s eyes this tick, or null outside deep space. */
    @Nullable
    private static DustField.Sample sample(Player player) {
        return SAMPLE.get(player, () -> {
            DustField field = DustField.of(player.level());
            return field == null ? null : field.sample(player.getEyePosition());
        });
    }

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || !(mc.getCameraEntity() instanceof Player player) || !DustSensor.has(player) || WeatherScramble.of(mc.level) > 0f) {
            return;
        }
        DustField.Sample sample = sample(player);
        if (sample == null) {
            return;
        }
        Font font = mc.font;
        Camera camera = mc.gameRenderer.getMainCamera();
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        double fov = HudFov.current();
        Vec3 eyes = player.getEyePosition();

        DustField field = DustField.of(player.level());
        if (sample.inCloud() && field != null) {
            DustCloud cloud = sample.cloud();
            int kindColor = DustKinds.color(player.registryAccess(), cloud.kind());
            // Near a black hole the core is drawn where it is seen, and the edge is measured the way out as it is seen (DustBend).
            Vec3 core = field.shown(cloud.center());
            double toCenter = eyes.distanceTo(core);
            if (toCenter > 2.0) {
                Vec3 inward = core.subtract(eyes).normalize();
                marker(graphics, font, camera, inward, fov, width, height,
                        Component.translatable("hud.void_reclaimer.sensor.core", Math.round(toCenter)), kindColor);
                Vec3 outward = inward.scale(-1);
                marker(graphics, font, camera, outward, fov, width, height,
                        Component.translatable("hud.void_reclaimer.sensor.edge", Math.round(field.edgeAhead(cloud, eyes, outward))), 0x8899AA);
            }
        }

        SensorEchoPayload echo = ClientSensorController.echo();
        if (echo != null) {
            int alpha = Mth.clamp((int) (ClientSensorController.echoFade() * 255), 8, 255);
            // A rock on the heading dims the mark and its words (EchoRock), so the player flies round it: the fade alone runs only in its last two seconds.
            int shown = Mth.clamp((int) (alpha * ClientSensorController.echoClearness()), 8, 255);
            if (echo.strength() == SensorPulse.Strength.NONE) {
                graphics.drawCenteredString(font, Component.translatable("hud.void_reclaimer.sensor.echo.none"),
                        width / 2, height / 2 + 20, (alpha << 24) | 0x8899AA);
            } else {
                Component label = EchoWords.label(echo.strength(), echo.kind().map(kind -> DustKinds.name(player.registryAccess(), kind)).orElse(null));
                int mark = echo.kind().map(kind -> DustKinds.color(player.registryAccess(), kind) & 0xFFFFFF).orElse(ECHO_COLOUR);
                marker(graphics, font, camera, echo.direction(), fov, width, height, label, (shown << 24) | mark, (shown << 24) | ECHO_COLOUR);
            }
        }
    }

    /**
     * The sensor's lines for the stack at the top centre, top first: inside a cloud its kind and density over a bar; outside, "clear" (only
     * in the full HUD mode, {@link HudMode#showsIdleLines}), and the hum's signal over a bar while there is one. Nothing without a sensor, or while an ion storm blinds it.
     */
    static void pieces(Minecraft mc, Player player, List<HudPiece> out) {
        if (!DustSensor.has(player) || WeatherScramble.of(mc.level) > 0f) {
            return;
        }
        DustField.Sample sample = sample(player);
        if (sample == null) {
            return;
        }
        if (sample.inCloud()) {
            DustCloud cloud = sample.cloud();
            int kindColor = DustKinds.color(player.registryAccess(), cloud.kind());
            Component title = Component.translatable("hud.void_reclaimer.sensor.cloud", DustKinds.name(player.registryAccess(), cloud.kind()),
                    Math.round(sample.density() * 100));
            Font font = mc.font;
            int beside = DustIcons.SIZE + ICON_GAP;
            out.add(new HudPiece(font.width(title) + 2 * beside, LINE, (graphics, x, y, room) -> {
                // Cut so the icon still fits left of the centred title.
                FormattedCharSequence shown = HudPiece.cut(font, title, room - 2 * beside);
                int centre = x + room / 2;
                graphics.drawCenteredString(font, shown, centre, y, kindColor);
                DustIcons.draw(graphics, player.registryAccess(), cloud.kind(), centre - font.width(shown) / 2 - beside, y, 1f);
            }));
            out.add(bar((float) sample.density(), 0xFF000000 | kindColor));
        } else {
            if (HudModes.current().showsIdleLines()) {
                out.add(line(HudPiece.centred(Component.translatable("hud.void_reclaimer.sensor.clear"), 0x8899AA)));
            }
            float signal = ClientSensorController.signal();
            if (signal > 0f) {
                out.add(line(HudPiece.centred(Component.translatable("hud.void_reclaimer.sensor.signal"), TEXT)));
                out.add(bar(signal, 0xFF7FD4FF));
            }
        }
    }

    /** A centred line at the sensor's spacing. */
    private static HudPiece line(HudPiece text) {
        return new HudPiece(text.width(), LINE, text.drawer());
    }

    private static HudPiece bar(float fraction, int color) {
        return new HudPiece(BAR_WIDTH, BAR_PIECE, (graphics, x, y, room) -> {
            int left = x + room / 2 - BAR_WIDTH / 2;
            graphics.fill(left, y, left + BAR_WIDTH, y + BAR_HEIGHT, DustMeterLayer.TRACK);
            int filled = Mth.clamp(Math.round(fraction * BAR_WIDTH), 0, BAR_WIDTH);
            if (filled > 0) {
                graphics.fill(left, y, left + filled, y + BAR_HEIGHT, color);
            }
        });
    }

    private static void marker(GuiGraphics graphics, Font font, Camera camera, Vec3 direction, double fov,
                               int width, int height, Component label, int color) {
        marker(graphics, font, camera, direction, fov, width, height, label, color, color);
    }

    /** A mark in {@code color} with its label in {@code labelColor}; either with no alpha is opaque. */
    private static void marker(GuiGraphics graphics, Font font, Camera camera, Vec3 direction, double fov,
                               int width, int height, Component label, int color, int labelColor) {
        ScreenProjection.Point point = ScreenProjection.project(camera, direction, fov, width, height, MARKER_MARGIN, MARKER_BOTTOM_MARGIN);
        point = HudKeepOut.mark(point);
        MarkerShape.DUST_CLOUD.draw(graphics, point.x(), point.y(), opaque(color));
        MarkLabels.add(point.x(), point.y(), label, opaque(labelColor));
    }

    private static int opaque(int color) {
        return (color & 0xFF000000) == 0 ? 0xFF000000 | color : color;
    }
}
