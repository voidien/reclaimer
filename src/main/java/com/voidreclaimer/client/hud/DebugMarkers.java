package com.voidreclaimer.client.hud;

import com.voidreclaimer.dust.DustKinds;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * {@code /vrphoto markers true|false} (i160, 2026-11-12): one fake mark of every kind on the HUD, some in view and some pinned to the
 * screen's edge, each with the colour and the label its own layer gives it, so the shapes and where the labels land can be checked in
 * one shot (the HUD sweep's {@code markers} state) with no storm, scan, sensor or named station. The marks are placed from the camera,
 * not the world, and go through the same projection and label placer as the real ones, so they stack with them. Nothing is sent to the
 * server and nothing is kept.
 */
public final class DebugMarkers {
    public static final net.minecraft.resources.ResourceLocation ID = com.voidreclaimer.VoidReclaimer.id("debug_markers");
    private static final int MARGIN = 24;
    private static final int BOTTOM_MARGIN = 72;

    /**
     * One fake mark: its shape, which variant of the kind it is (the size of a relic, the kind of a wreck, the strength of an echo),
     * where it is from the camera's look in degrees (yaw to the right, pitch up), whether that puts it at the screen's edge, and
     * how many blocks off its label says.
     */
    record Spot(MarkerShape shape, String variant, double yaw, double pitch, boolean edge, long blocks) {}

    /** At the default field of view and a wide window, in view is within 40 degrees across and 25 up; an edge mark is 70 across or 50 up at least. */
    static final List<Spot> SPOTS = List.of(
            new Spot(MarkerShape.ROCK, "", -14, 8, false, 0),
            new Spot(MarkerShape.ROCK, "", 105, 30, true, 0),
            new Spot(MarkerShape.ORE, "", 24, 10, false, 31),
            // Three things in one direction (an ore in a rock, a wreck and a relic behind it): their marks stand side by side (L186).
            new Spot(MarkerShape.WRECK, "wreck", 24, 10, false, 44),
            new Spot(MarkerShape.RELIC, "small", 24, 10, false, 57),
            new Spot(MarkerShape.DUST_CLOUD, "strong", -4, -14, false, 0),
            new Spot(MarkerShape.DUST_CLOUD, "faint", 0, 70, true, 0),
            new Spot(MarkerShape.STATION, "", -30, -4, false, 212),
            new Spot(MarkerShape.DEATH, "", 82, 0, true, 640),
            new Spot(MarkerShape.RELIC, "small", 10, -12, false, 1450),
            new Spot(MarkerShape.RELIC, "huge", -85, 12, true, 5200),
            new Spot(MarkerShape.WRECK, "wreck", 34, 4, false, 380),
            new Spot(MarkerShape.WRECK, "shell", 160, 0, true, 90),
            new Spot(MarkerShape.WRECK, "home", -150, -20, true, 12000),
            new Spot(MarkerShape.GATE, "", 0, -62, true, 700),
            new Spot(MarkerShape.BLACK_HOLE, "", -36, 16, false, 12_400),
            new Spot(MarkerShape.BLACK_HOLE, "", 120, -40, true, 26_000),
            // A discovery under way: a comet in Comet Dust's violet.
            new Spot(MarkerShape.DISCOVERY, "", 18, 20, false, 430),
            // A pinned block in view and one far off at the edge (the Control tab's "show on HUD"; one on a moving ship needs a real ship).
            new Spot(MarkerShape.PIN, "", -20, 18, false, 18),
            new Spot(MarkerShape.PIN, "", -110, -30, true, 2400),
            // The Orbital Computer's burn mark: where to point for the burn that rounds the orbit.
            new Spot(MarkerShape.BURN, "", 14, -8, false, 0));

    /**
     * {@code /vrphoto markers top} (vrphoto-markers-top, the owner's "Build it" on n1212b-idea-vrphoto-markers-top): labelled marks
     * crowded at the top, some pinned to the top edge and some just under it, all within a few degrees of straight ahead, so a look at
     * how labels keep under the top edge and stack is one command.
     */
    static final List<Spot> TOP_SPOTS = List.of(
            new Spot(MarkerShape.WRECK, "wreck", -4, 60, true, 120),
            new Spot(MarkerShape.RELIC, "small", 0, 64, true, 300),
            new Spot(MarkerShape.STATION, "", 5, 58, true, 90),
            new Spot(MarkerShape.BLACK_HOLE, "", -8, 70, true, 9_000),
            new Spot(MarkerShape.ORE, "", -3, 24, false, 20),
            new Spot(MarkerShape.DEATH, "", 2, 23, false, 64),
            new Spot(MarkerShape.PIN, "", 6, 22, false, 18),
            new Spot(MarkerShape.WRECK, "shell", -7, 25, false, 45));

    /** The fake marks shown: none, every kind ({@link #SPOTS}) or the crowd at the top ({@link #TOP_SPOTS}). */
    private static volatile List<Spot> shown = List.of();

    private DebugMarkers() {}

    public static void set(boolean value) {
        shown = value ? SPOTS : List.of();
    }

    public static void top() {
        shown = TOP_SPOTS;
    }

    public static boolean on() {
        return !shown.isEmpty();
    }

    /** The colour and label a spot has, the same as the layer of its kind gives a real mark. */
    private record Look(int colour, @Nullable Component label, int labelColour) {
        Look(int colour, @Nullable Component label) {
            this(colour, label, colour);
        }
    }

    private static Look look(Spot spot) {
        MarkerShape shape = spot.shape();
        long blocks = spot.blocks();
        if (shape == MarkerShape.ROCK) {
            return new Look(RockMarkerLayer.COLOR, null);
        }
        if (shape == MarkerShape.ORE) {
            return new Look(OreProspectorLayer.colour(Blocks.IRON_ORE), Component.translatable("hud.void_reclaimer.ore_prospector", Blocks.IRON_ORE.getName(), blocks));
        }
        if (shape == MarkerShape.DUST_CLOUD) {
            // A real echo's mark is in its cloud's dust colour and its words are not: the strong one is of Ice here, the faint one of Carbon.
            int dust = DustKinds.BUILTIN.get("strong".equals(spot.variant()) ? DustKinds.ICE : DustKinds.CARBON).color();
            return new Look(0xFF000000 | dust, Component.translatable("hud.void_reclaimer.sensor.echo." + spot.variant()), 0xFF000000 | DustSensorLayer.ECHO_COLOUR);
        }
        if (shape == MarkerShape.STATION) {
            return new Look(StationMarkerLayer.COLOR, Component.translatable("hud.void_reclaimer.station_marker", "Test Station", blocks));
        }
        if (shape == MarkerShape.DEATH) {
            return new Look(DeathMarkerLayer.COLOR, Component.translatable("hud.void_reclaimer.death_marker", blocks));
        }
        if (shape == MarkerShape.RELIC) {
            return new Look(RelicScannerLayer.COLOUR, Component.translatable("hud.void_reclaimer.relic_scanner",
                    Component.translatable("hud.void_reclaimer.relic_scanner." + spot.variant()), blocks));
        }
        if (shape == MarkerShape.WRECK) {
            int colour = switch (spot.variant()) {
                case "home" -> WreckFinderLayer.HOME;
                case "shell" -> WreckFinderLayer.SHELL;
                default -> WreckFinderLayer.WRECK;
            };
            return new Look(colour, Component.translatable("hud.void_reclaimer.wreck_finder." + spot.variant(), blocks));
        }
        if (shape == MarkerShape.PIN) {
            return new Look(PinnedBlockSource.COLOUR, Component.translatable("hud.void_reclaimer.pinned_block", Blocks.BARREL.getName(), blocks));
        }
        if (shape == MarkerShape.BURN) {
            return new Look(OrbitBurnLayer.COLOR, Component.translatable("hud.void_reclaimer.orbit_burn.time", "2.1", "3"));
        }
        if (shape == MarkerShape.DISCOVERY) {
            return new Look(0xFFE6B8FF, Component.translatable("hud.void_reclaimer.discovery.mark", Component.literal("Comet"), blocks));
        }
        if (shape == MarkerShape.BLACK_HOLE) {
            return new Look(BlackHoleMarkLayer.COLOUR, Component.translatable("hud.void_reclaimer.black_hole_mark", blocks));
        }
        return new Look(WayHomeLayer.COLOR, Component.translatable("hud.void_reclaimer.way_home", blocks));
    }

    /** The world direction {@code yaw} degrees to the right of the camera's look and {@code pitch} up. */
    private static Vec3 direction(Camera camera, double yaw, double pitch) {
        Vector3f forward = camera.getLookVector();
        Vector3f left = camera.getLeftVector();
        Vector3f up = camera.getUpVector();
        double y = Math.toRadians(yaw);
        double p = Math.toRadians(pitch);
        double ahead = Math.cos(y) * Math.cos(p);
        double right = Math.sin(y) * Math.cos(p);
        double high = Math.sin(p);
        return new Vec3(forward.x * ahead - left.x * right + up.x * high,
                forward.y * ahead - left.y * right + up.y * high,
                forward.z * ahead - left.z * right + up.z * high);
    }

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        List<Spot> spots = shown;
        if (spots.isEmpty() || mc.options.hideGui || mc.level == null) {
            return;
        }
        Camera camera = mc.gameRenderer.getMainCamera();
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        for (Spot spot : spots) {
            Look look = look(spot);
            ScreenProjection.Point point = ScreenProjection.project(camera, direction(camera, spot.yaw(), spot.pitch()), HudFov.current(),
                    width, height, MARGIN, BOTTOM_MARGIN);
            point = HudKeepOut.mark(point);
            if (spot.shape() == MarkerShape.ROCK) {
                spot.shape().drawOutlined(graphics, point.x(), point.y(), look.colour(), MarkerShape.OUTLINE);
            } else {
                spot.shape().draw(graphics, point.x(), point.y(), look.colour());
            }
            MarkLabels.add(point.x(), point.y(), look.label(), look.labelColour());
        }
    }
}
