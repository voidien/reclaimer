package com.voidreclaimer.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.ship.EngineLook;
import com.voidreclaimer.ship.EnginePlume;
import com.voidreclaimer.ship.ThrusterLike;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix4f;

/**
 * A ship thruster's plume and the glow of its nozzle (engine-plumes): tapered shells of light, brighter and longer the harder it pushes
 * ({@link EngineLook}, {@link EnginePlume}). Light added to what is behind it, so nothing is sorted and no depth is written. In the thruster's own block
 * coordinates, so aboard a ship it turns with the ship.
 */
public class ThrusterPlumeRenderer<T extends BlockEntity & ThrusterLike & EngineLook.Shown> implements BlockEntityRenderer<T> {
    private static final int VIEW_DISTANCE = 160;
    /** The shell's outline from the nozzle (0) to the tip (1): where, how wide, how bright. */
    private static final float[][] OUTLINE = {{0.0f, 1.0f, 0.55f}, {0.14f, 1.18f, 0.5f}, {0.5f, 0.72f, 0.24f}, {1.0f, 0.18f, 0.0f}};
    private static final float CORE_WIDTH = 0.52f, CORE_LENGTH = 0.62f, CORE_BRIGHT = 1.7f;

    public ThrusterPlumeRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(T thruster, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        EngineLook look = thruster.look();
        if (thruster.getLevel() == null || !look.seen()) {
            return;
        }
        long started = FrameCost.start();
        EnginePlume plume = thruster.plume();
        double now = thruster.getLevel().getGameTime() + (double) partialTick;
        look.advance(now);
        Direction out = thruster.pushDirection().getOpposite();
        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        pose.mulPose(out.getRotation());
        pose.scale(0.0625f, 0.0625f, 0.0625f);
        pose.translate(-8.0, -8.0, -8.0);
        VertexConsumer buffer = buffers.getBuffer(RenderType.dragonRays());
        Matrix4f at = pose.last().pose();
        int seed = Mth.murmurHash3Mixer(thruster.getBlockPos().hashCode()) & 0xFFFF;
        for (int i = 0; i < plume.nozzles().length; i++) {
            float x = plume.nozzles()[i][0], z = plume.nozzles()[i][1];
            float heat = look.heat();
            if (heat > 0.0f) {
                lid(buffer, at, x, plume.mouth(), z, plume.half(), plume.hot(), heat * 0.7f);
            }
            float strong = look.plume();
            if (strong > 0.0f) {
                float flicker = 1.0f - plume.flicker() * flicker(now, seed + i * 977);
                float length = plume.length() * (0.25f + 0.75f * strong) * flicker;
                float bright = (0.55f + 0.45f * strong) * Math.min(1.0f, strong * EngineLook.STEPS);
                shell(buffer, at, x, plume.mouth(), z, plume.half(), length, plume.shell(), bright);
                shell(buffer, at, x, plume.mouth(), z, plume.half() * CORE_WIDTH, length * CORE_LENGTH, plume.core(), bright * CORE_BRIGHT);
            }
        }
        pose.popPose();
        FrameCost.end(FrameCost.THRUSTER_PLUME, started);
    }

    /** 0 to 1, quick and uneven, another for every {@code seed}. */
    static float flicker(double now, int seed) {
        double t = now * 0.9 + seed;
        return (float) (0.5 + 0.25 * Math.sin(t * 2.1) + 0.25 * Math.sin(t * 3.7 + 1.3));
    }

    /** Four sides that follow {@link #OUTLINE} from the nozzle out. */
    private static void shell(VertexConsumer buffer, Matrix4f at, float x, float mouth, float z, float half, float length, int colour, float bright) {
        for (int i = 0; i + 1 < OUTLINE.length; i++) {
            float[] near = OUTLINE[i], far = OUTLINE[i + 1];
            float low = mouth + near[0] * length, high = mouth + far[0] * length;
            float wide = near[1] * half, narrow = far[1] * half;
            int from = lit(colour, near[2] * bright), to = lit(colour, far[2] * bright);
            for (int side = 0; side < 4; side++) {
                float ax = cornerX(side), az = cornerZ(side), bx = cornerX(side + 1), bz = cornerZ(side + 1);
                corner(buffer, at, x + ax * wide, low, z + az * wide, from);
                corner(buffer, at, x + bx * wide, low, z + bz * wide, from);
                corner(buffer, at, x + bx * narrow, high, z + bz * narrow, to);
                corner(buffer, at, x + ax * wide, low, z + az * wide, from);
                corner(buffer, at, x + bx * narrow, high, z + bz * narrow, to);
                corner(buffer, at, x + ax * narrow, high, z + az * narrow, to);
            }
        }
    }

    /** The nozzle's glowing mouth, seen from outside. */
    private static void lid(VertexConsumer buffer, Matrix4f at, float x, float y, float z, float half, int colour, float bright) {
        int lit = lit(colour, bright);
        for (int side = 1; side < 3; side++) {
            corner(buffer, at, x + cornerX(0) * half, y, z + cornerZ(0) * half, lit);
            corner(buffer, at, x + cornerX(side) * half, y, z + cornerZ(side) * half, lit);
            corner(buffer, at, x + cornerX(side + 1) * half, y, z + cornerZ(side + 1) * half, lit);
        }
    }

    private static float cornerX(int corner) {
        return (corner & 3) < 2 ? -1.0f : 1.0f;
    }

    private static float cornerZ(int corner) {
        return (corner & 3) == 1 || (corner & 3) == 2 ? 1.0f : -1.0f;
    }

    private static int lit(int colour, float bright) {
        return Mth.clamp((int) (bright * 255.0f), 0, 255) << 24 | colour;
    }

    private static void corner(VertexConsumer buffer, Matrix4f at, float x, float y, float z, int argb) {
        buffer.addVertex(at, x, y, z).setColor(argb);
    }

    @Override
    public int getViewDistance() {
        return VIEW_DISTANCE;
    }

    @Override
    public AABB getRenderBoundingBox(T thruster) {
        AABB block = new AABB(thruster.getBlockPos());
        EnginePlume plume = thruster.plume();
        Direction out = thruster.pushDirection().getOpposite();
        double reach = (plume.mouth() + plume.length()) / 16.0 - 1.0;
        return thruster.look().seen() ? block.expandTowards(out.getStepX() * reach, out.getStepY() * reach, out.getStepZ() * reach) : block;
    }
}
