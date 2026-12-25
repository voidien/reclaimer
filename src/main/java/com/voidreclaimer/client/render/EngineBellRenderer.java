package com.voidreclaimer.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.hull.EngineBellBlock;
import com.voidreclaimer.hull.EngineBellBlockEntity;
import com.voidreclaimer.ship.EngineLook;
import com.voidreclaimer.ship.EnginePlume;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.joml.Matrix4f;

/**
 * Draws a whole Engine Bell from its first block ({@link BellMesh}), over the mounts that are its blocks' models, and its glow: light laid over
 * the inside from the throat to the lip, as bright as the vessel is pushed. The light is drawn as a thruster's flame is.
 */
public class EngineBellRenderer implements BlockEntityRenderer<EngineBellBlockEntity> {
    private static final int VIEW_DISTANCE = 256;
    private static final int SHELL = EnginePlume.CHEMICAL.shell(), CORE = EnginePlume.CHEMICAL.core();

    public EngineBellRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(EngineBellBlockEntity bell, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        BlockState state = bell.getBlockState();
        if (bell.getLevel() == null || !EngineBellBlock.place(state).first()) {
            return;
        }
        long started = FrameCost.start();
        Direction facing = state.getValue(EngineBellBlock.FACING);
        BellMesh mesh = BellMesh.of(state.getValue(EngineBellBlock.SIZE), bell.rows());
        Matrix4f at = place(facing);
        pose.pushPose();
        pose.last().pose().mul(at);
        VertexConsumer buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS));
        PoseStack.Pose last = pose.last();
        for (int texture = 0; texture < BellMesh.TEXTURES; texture++) {
            TextureAtlasSprite sprite = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(VoidReclaimer.id("block/" + BellMesh.NAMES[texture]));
            for (RoundMesh.Face face : mesh.faces.get(texture)) {
                // The place turns and scales; a face's way is only turned, so it is worked out here and not by the pose.
                float nx = way(at, face.way(), 0), ny = way(at, face.way(), 1), nz = way(at, face.way(), 2);
                for (int i = 0; i < 4; i++) {
                    float shade = face.light()[i];
                    buffer.addVertex(last, face.at()[3 * i], face.at()[3 * i + 1], face.at()[3 * i + 2]).setColor(shade, shade, shade, 1f)
                            .setUv(sprite.getU(texel(face.uv()[2 * i])), sprite.getV(texel(face.uv()[2 * i + 1]))).setOverlay(overlay).setLight(light).setNormal(last, nx, ny, nz);
                }
            }
        }
        EngineLook look = bell.look();
        if (look.seen()) {
            double now = bell.getLevel().getGameTime() + (double) partialTick;
            look.advance(now);
            glow(mesh, buffers.getBuffer(RenderType.dragonRays()), last.pose(), look, now, Mth.murmurHash3Mixer(bell.getBlockPos().hashCode()) & 0xFFFF);
        }
        pose.popPose();
        FrameCost.end(FrameCost.ENGINE_BELL, started);
    }

    /** From the mesh's own frame (across, out, up, in texels) to the block's. */
    private static Matrix4f place(Direction facing) {
        Direction across = com.voidreclaimer.hull.BellSquares.across(facing.getAxis()), up = com.voidreclaimer.hull.BellSquares.up(facing.getAxis());
        float s = 0.0625f;
        boolean back = facing.getAxisDirection() == Direction.AxisDirection.NEGATIVE;
        return new Matrix4f(
                across.getStepX() * s, across.getStepY() * s, across.getStepZ() * s, 0,
                facing.getStepX() * s, facing.getStepY() * s, facing.getStepZ() * s, 0,
                up.getStepX() * s, up.getStepY() * s, up.getStepZ() * s, 0,
                back && facing.getAxis() == Direction.Axis.X ? 1 : 0, back && facing.getAxis() == Direction.Axis.Y ? 1 : 0, back && facing.getAxis() == Direction.Axis.Z ? 1 : 0, 1);
    }

    private static float way(Matrix4f at, float[] way, int axis) {
        return 16 * (at.get(0, axis) * way[0] + at.get(1, axis) * way[1] + at.get(2, axis) * way[2]);
    }

    /** A place on a texture in texels, kept a hair off its edge so no other sprite shows. */
    private static float texel(float at) {
        return Mth.clamp(at, 0.02f, 15.98f) / 16;
    }

    /** Light over the inside: bright at the throat, and as far toward the lip as the push is strong. */
    private static void glow(BellMesh mesh, VertexConsumer buffer, Matrix4f at, EngineLook look, double now, int seed) {
        float heat = look.heat(), strong = look.plume();
        float steady = 1 - 0.18f * ThrusterPlumeRenderer.flicker(now, seed);
        int rings = mesh.inside.length;
        for (int i = 0; i + 1 < rings; i++) {
            float near = i / (float) (rings - 1), far = (i + 1) / (float) (rings - 1);
            ring(mesh, buffer, at, lit(mesh, i), lit(mesh, i + 1), bright(near, heat, strong) * steady, bright(far, heat, strong) * steady, SHELL);
        }
        float[] throat = mesh.inside[0];
        float[] mouth = {throat[0] + 0.15f, throat[1]};
        ring(mesh, buffer, at, new float[] {mouth[0], 0}, mouth, Math.min(1, heat + strong) * steady, Math.min(1, heat + 0.5f * strong) * steady, CORE);
        // A haze from the throat to where it has thinned out: flat rounds that fade to nothing at their edges, so from no side is there an edge to see.
        int reach = Math.max(1, Math.round((rings - 1) * (0.4f + 0.5f * strong)));
        for (int i = 1; i <= reach; i++) {
            float[] edge = {mesh.inside[i][0], mesh.inside[i][1] * 0.85f};
            ring(mesh, buffer, at, new float[] {edge[0], 0}, edge, 0.4f * strong * steady * (1 - i / (reach + 1f)), 0, CORE);
        }
    }

    /** A ring of the inside a hair off the wall it lies on, less at the lip, where a gap would show. Neighbours share it, so no line shows between them. */
    private static float[] lit(BellMesh mesh, int ring) {
        float[] wall = mesh.inside[ring];
        return new float[] {wall[0], wall[1] - (ring + 1 < mesh.inside.length ? 0.12f : 0.03f)};
    }

    private static float bright(float share, float heat, float strong) {
        float left = 1 - share;
        return Mth.clamp(heat * (0.18f + 0.62f * left * left) + strong * 0.2f * left, 0, 1);
    }

    /** One ring of light between two heights and radii, seen from both sides. */
    private static void ring(BellMesh mesh, VertexConsumer buffer, Matrix4f at, float[] low, float[] high, float lowBright, float highBright, int colour) {
        int from = Mth.clamp((int) (lowBright * 255), 0, 255) << 24 | colour & 0xFFFFFF, to = Mth.clamp((int) (highBright * 255), 0, 255) << 24 | colour & 0xFFFFFF;
        for (int side = 0; side < mesh.sides; side++) {
            float[] a = mesh.corner(low[1], low[0], side), b = mesh.corner(low[1], low[0], side + 1);
            float[] c = mesh.corner(high[1], high[0], side + 1), d = mesh.corner(high[1], high[0], side);
            triangle(buffer, at, a, b, c, from, from, to);
            triangle(buffer, at, a, c, b, from, to, from);
            triangle(buffer, at, a, c, d, from, to, to);
            triangle(buffer, at, a, d, c, from, to, to);
        }
    }

    private static void triangle(VertexConsumer buffer, Matrix4f at, float[] a, float[] b, float[] c, int first, int second, int third) {
        buffer.addVertex(at, a[0], a[1], a[2]).setColor(first);
        buffer.addVertex(at, b[0], b[1], b[2]).setColor(second);
        buffer.addVertex(at, c[0], c[1], c[2]).setColor(third);
    }

    @Override
    public AABB getRenderBoundingBox(EngineBellBlockEntity bell) {
        return EngineBellBlock.place(bell.getBlockState()).first() ? bell.box() : new AABB(bell.getBlockPos());
    }

    @Override
    public int getViewDistance() {
        return VIEW_DISTANCE;
    }

    /** A big bell's first block can be out of sight while the bell is not. */
    @Override
    public boolean shouldRenderOffScreen(EngineBellBlockEntity bell) {
        return bell.getBlockState().getValue(EngineBellBlock.SIZE) > 1;
    }

    /** The item: the mount and on it the smallest bell. */
    static final class Item extends BakedModelWrapper<BakedModel> {
        private final List<BakedQuad> bell = new ArrayList<>();

        Item(BakedModel mount, Map<Integer, TextureAtlasSprite> sprites) {
            super(mount);
            BellMesh mesh = BellMesh.of(1, 1);
            for (int texture = 0; texture < BellMesh.TEXTURES; texture++) {
                bell.addAll(RoundMesh.quads(mesh.faces.get(texture), Direction.UP, sprites.get(texture)));
            }
        }

        @Override
        public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource rand) {
            List<BakedQuad> mount = super.getQuads(state, side, rand);
            if (side != null) {
                return mount;
            }
            List<BakedQuad> all = new ArrayList<>(mount);
            all.addAll(bell);
            return all;
        }

        @Override
        public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource rand, ModelData data, RenderType layer) {
            return getQuads(state, side, rand);
        }

        @Override
        public BakedModel applyTransform(net.minecraft.world.item.ItemDisplayContext context, PoseStack pose, boolean left) {
            super.applyTransform(context, pose, left);
            return this;
        }

        @Override
        public List<BakedModel> getRenderPasses(net.minecraft.world.item.ItemStack stack, boolean fabulous) {
            return List.of(this);
        }
    }
}
