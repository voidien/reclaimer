package com.voidreclaimer.client.debug;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.voidreclaimer.client.camera.HelmCamera;
import com.voidreclaimer.ship.Ships;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * {@code /vrclient camera} (the owner's Build it on n1213a-idea-debug-camera): the third-person camera's wanted distance and the one it
 * stands at, and the block that pulled it in, the world's or a ship's. The wanted distance is the last frame's, noted where the mod sets
 * it ({@link #noteWanted}, from the body's camera-distance hook); the pull-in is found again now by vanilla's eight rays from the eyes
 * backward along the look ({@code Camera.getMaxZoom}: corners 0.1 off the eye, the visual shape), with the same pass through a pilot's own
 * ship ({@link HelmCamera#passOwnShip}). Read only, client only.
 */
public final class CameraProbe {
    private CameraProbe() {}

    /** One corner ray's offset from the eye, as vanilla's. */
    static final double CORNER = 0.1;

    private static float bodyBlocks = Float.NaN;
    private static float helmBlocks = Float.NaN;
    private static float zoom = 1f;

    /** The last frame's distances, in blocks: the body's own, the one chosen (at a Helm, by the ship's size), and the orbit zoom. */
    public static void noteWanted(float body, float chosen, float orbitZoom) {
        bodyBlocks = body;
        helmBlocks = chosen;
        zoom = orbitZoom;
    }

    /** What pulled the camera in: the block's id, where, how far from the eye, and the ship's name (null for a world block). */
    record Pull(String block, BlockPos pos, double distance, @Nullable String ship) {}

    /** The readout's lines, from the numbers alone (unit tested). */
    static List<String> lines(boolean thirdPerson, float body, float chosen, float orbitZoom, double stands, @Nullable String helmShip,
                              @Nullable Pull pull) {
        List<String> lines = new ArrayList<>();
        if (!thirdPerson) {
            lines.add("First person: no third-person camera to read (F5 for one)");
            return lines;
        }
        if (Float.isNaN(chosen)) {
            lines.add("No third-person frame drawn yet");
            return lines;
        }
        double wanted = chosen * orbitZoom;
        lines.add(String.format(Locale.ROOT, "Camera wanted %.2f blocks back (%s, orbit zoom %.2f), stands %.2f from the eyes",
                wanted, helmShip == null ? "the body's own " + num(body) : "at the Helm of " + helmShip + ", by its size, the body's own "
                        + num(body), orbitZoom, stands));
        if (pull == null || pull.distance() >= wanted - 1.0E-3) {
            lines.add("Not pulled in: no block within the wanted distance on any of the eight rays");
        } else {
            lines.add(String.format(Locale.ROOT, "Pulled in to %.2f by %s at %d %d %d, %s", pull.distance(), pull.block(), pull.pos().getX(),
                    pull.pos().getY(), pull.pos().getZ(), pull.ship() == null ? "a world block" : "on the ship " + pull.ship()));
        }
        if (helmShip != null) {
            lines.add("The rays pass through " + helmShip + " and every ship joined to it");
        }
        return lines;
    }

    /** The nearest block the eight corner rays meet within {@code wanted} back from {@code eye} along {@code forwards}, or null. */
    @Nullable
    static Pull nearest(Level level, Entity entity, Vec3 eye, Vec3 forwards, double wanted) {
        Pull best = null;
        for (int i = 0; i < 8; i++) {
            Vec3 from = eye.add(((i & 1) * 2 - 1) * CORNER, ((i >> 1 & 1) * 2 - 1) * CORNER, ((i >> 2 & 1) * 2 - 1) * CORNER);
            Vec3 to = from.add(forwards.scale(-wanted));
            ClipContext clip = HelmCamera.passOwnShip(new ClipContext(from, to, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, entity), entity);
            BlockHitResult hit = level.clip(clip);
            if (hit.getType() == HitResult.Type.MISS) {
                continue;
            }
            SubLevel ship = Ships.shipAt(level, hit.getBlockPos());
            Vec3 point = ship == null ? hit.getLocation() : ship.logicalPose().transformPosition(hit.getLocation());
            double distance = point.distanceTo(eye);
            if (best == null || distance < best.distance()) {
                String block = BuiltInRegistries.BLOCK.getKey(level.getBlockState(hit.getBlockPos()).getBlock()).toString();
                best = new Pull(block, hit.getBlockPos(), distance, ship == null ? null : name(ship));
            }
        }
        return best;
    }

    public static LiteralArgumentBuilder<CommandSourceStack> command() {
        return Commands.literal("camera").executes(c -> {
            Minecraft mc = Minecraft.getInstance();
            Camera camera = mc.gameRenderer.getMainCamera();
            Entity entity = camera.getEntity();
            if (mc.level == null || entity == null) {
                c.getSource().sendFailure(Component.literal("No player in a world."));
                return 0;
            }
            boolean third = !mc.options.getCameraType().isFirstPerson();
            float partial = mc.getTimer().getGameTimeDeltaPartialTick(true);
            Vec3 eye = entity.getEyePosition(partial);
            SubLevel helm = HelmCamera.pilotedShip(entity);
            Pull pull = third && !Float.isNaN(helmBlocks)
                    ? nearest(mc.level, entity, eye, new Vec3(camera.getLookVector()), helmBlocks * zoom) : null;
            List<String> lines = lines(third, bodyBlocks, helmBlocks, zoom, camera.getPosition().distanceTo(eye), helm == null ? null : name(helm), pull);
            lines.forEach(line -> c.getSource().sendSuccess(() -> Component.literal(line), false));
            return lines.size();
        });
    }

    private static String name(SubLevel ship) {
        return ship.getName() == null ? ship.getUniqueId().toString() : ship.getName();
    }

    private static String num(float value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }
}
