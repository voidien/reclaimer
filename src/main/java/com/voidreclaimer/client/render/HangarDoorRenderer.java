package com.voidreclaimer.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.hull.DoorFold;
import com.voidreclaimer.hull.Folding;
import com.voidreclaimer.hull.HangarDoorBlockEntity;
import com.voidreclaimer.hull.SlidingHatchBlock;
import com.voidreclaimer.hull.SlidingHatchBlockEntity;
import java.util.Arrays;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.FastColor;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.IQuadTransformer;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Draws a Hangar Door while it moves or stands open: each block's piece of its leaf, turned and moved as {@link Folding} says, and cut off
 * where it has gone past the frame, into the wall. A shut, still door is in the chunk mesh, as a Sliding Hatch is. What a block draws is kept on
 * its block entity until something of it changes, so a door standing open costs no more than its corners.
 */
public final class HangarDoorRenderer extends SlidingHatchRenderer {
    /** Of a corner while it is worked out: how far from the frame, out of the door's plane and along the door it is, and its place on the texture. */
    private static final int FROM = 0;
    private static final int OUT = 1;
    private static final int LONG = 2;
    private static final int STRIDE = 5;
    /** Of a corner kept: its place in the block, its place on the texture, the way its side faces and how light it is. */
    private static final int KEPT = 9;

    private final RandomSource random = RandomSource.create();

    /** What a block's piece of its door looks like, and all that went into it. */
    private record Drawn(BakedModel model, BlockState state, DoorFold fold, String paint, float openness, int beyond, int width, float[] corners) {
        boolean still(BakedModel model, BlockState state, DoorFold fold, String paint, float openness, int beyond, int width) {
            return this.model == model && this.state == state && this.fold == fold && this.paint.equals(paint) && this.openness == openness && this.beyond == beyond && this.width == width;
        }
    }

    public HangarDoorRenderer(BlockEntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(SlidingHatchBlockEntity hatch, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        long started = FrameCost.start();
        renderTimed(hatch, partialTick, pose, buffers, light, overlay);
        FrameCost.end(FrameCost.HANGAR_DOOR, started);
    }

    @Override
    protected void draw(SlidingHatchBlockEntity hatch, float openness, int beyond, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        BlockState state = hatch.getBlockState();
        if (!(hatch instanceof HangarDoorBlockEntity door) || !(Minecraft.getInstance().getBlockRenderer().getBlockModel(state) instanceof HangarDoorModel model)) {
            return;
        }
        DoorFold fold = door.fold();
        if (openness >= 1f && !fold.halves()) {
            return;
        }
        int width = Math.max(door.travel(), beyond + 1);
        Drawn kept = door.drawn() instanceof Drawn last && last.still(model, state, fold, door.paint(), openness, beyond, width) ? last : null;
        if (kept == null) {
            kept = new Drawn(model, state, fold, door.paint(), openness, beyond, width, corners(model, door, state, fold, openness, beyond, width));
            door.drawn(kept);
        }
        int lit = lit(door.getLevel(), door.getBlockPos(), state.getValue(SlidingHatchBlock.AXIS), light);
        VertexConsumer buffer = buffers.getBuffer(RenderType.cutout());
        PoseStack.Pose at = pose.last();
        Matrix4f place = at.pose();
        Vector3f point = new Vector3f();
        Vector3f way = new Vector3f();
        float[] of = kept.corners();
        for (int i = 0; i < of.length; i += KEPT) {
            place.transformPosition(of[i], of[i + 1], of[i + 2], point);
            at.transformNormal(of[i + 5], of[i + 6], of[i + 7], way);
            int shade = FastColor.ARGB32.colorFromFloat(1f, of[i + 8], of[i + 8], of[i + 8]);
            buffer.addVertex(point.x, point.y, point.z, shade, of[i + 3], of[i + 4], overlay, lit, way.x, way.y, way.z);
        }
    }

    /** The brightest of a leaf's own block and the two beside the door: a folded leaf stands between them, and a shut one in the mesh is lit from there. */
    private static int lit(Level level, BlockPos pos, Direction.Axis axis, int own) {
        int front = LevelRenderer.getLightColor(level, pos.relative(axis, 1));
        int back = LevelRenderer.getLightColor(level, pos.relative(axis, -1));
        int block = Math.max(LightTexture.block(own), Math.max(LightTexture.block(front), LightTexture.block(back)));
        int sky = Math.max(LightTexture.sky(own), Math.max(LightTexture.sky(front), LightTexture.sky(back)));
        return LightTexture.pack(block, sky);
    }

    private float[] corners(HangarDoorModel model, HangarDoorBlockEntity door, BlockState state, DoorFold fold, float openness, int beyond, int width) {
        Pieces out = new Pieces(door.getLevel(), state, fold, beyond);
        float half = width / 2f;
        for (BakedQuad quad : model.painted(state, door.getBlockPos(), door.paint(), random)) {
            float[] corners = out.read(quad);
            boolean end = quad.getDirection().getAxis() == state.getValue(SlidingHatchBlock.SLIDE).getAxis();
            if (!fold.halves()) {
                out.add(part(corners, beyond, true, end), quad.getDirection(), Folding.zigzag(2 * beyond, width, openness), false);
                out.add(part(corners, beyond, false, end), quad.getDirection(), Folding.zigzag(2 * beyond + 1, width, openness), false);
            } else if (beyond < half && beyond + 1 > half) {
                // The middle block of a door an odd number long has the fold across it: half of it is of each half.
                out.add(part(corners, beyond, true, end), quad.getDirection(), Folding.half(true, width, openness), true);
                out.add(part(corners, beyond, false, end), quad.getDirection(), Folding.half(false, width, openness), true);
            } else {
                out.add(corners, quad.getDirection(), Folding.half(beyond < half, width, openness), true);
            }
        }
        return Arrays.copyOf(out.made, out.count);
    }

    /** A side of the half of a block's piece that is nearer the frame, or of the other: cut across the middle, or, for an {@code end}, moved to where its half ends. */
    private static float[] part(float[] corners, int beyond, boolean near, boolean end) {
        float middle = beyond + 0.5f;
        if (!end) {
            return Folding.cut(corners, STRIDE, FROM, middle, !near);
        }
        float[] moved = corners.clone();
        for (int i = FROM; i < moved.length; i += STRIDE) {
            moved[i] = near ? Math.min(moved[i], middle) : Math.max(moved[i], middle);
        }
        return moved;
    }

    /** The corners of one block's piece, side by side as they are made. */
    private static final class Pieces {
        private final Level level;
        private final Direction slide;
        private final int slideAxis;
        private final int outAxis;
        private final int longAxis;
        /** 1 or -1: whether the frame, and the way the door folds out, lie where the axes count up. */
        private final int slideSign;
        private final int outSign;
        private final int beyond;
        private float[] made = new float[KEPT * 4 * 8];
        private int count;

        Pieces(Level level, BlockState state, DoorFold fold, int beyond) {
            this.level = level;
            this.slide = state.getValue(SlidingHatchBlock.SLIDE);
            this.slideAxis = slide.getAxis().ordinal();
            this.outAxis = state.getValue(SlidingHatchBlock.AXIS).ordinal();
            this.longAxis = 3 - slideAxis - outAxis;
            this.slideSign = slide.getAxisDirection().getStep();
            this.outSign = fold == DoorFold.HALVES_BACK ? -1 : 1;
            this.beyond = beyond;
        }

        /** A side of the shut leaf in the door's own measures. */
        float[] read(BakedQuad quad) {
            int[] from = quad.getVertices();
            int step = from.length / 4;
            float[] out = new float[4 * STRIDE];
            for (int i = 0; i < 4; i++) {
                float along = Float.intBitsToFloat(from[i * step + slideAxis]);
                out[i * STRIDE + FROM] = beyond + (slideSign > 0 ? 1f - along : along);
                out[i * STRIDE + OUT] = outSign * (Float.intBitsToFloat(from[i * step + outAxis]) - 0.5f);
                out[i * STRIDE + LONG] = Float.intBitsToFloat(from[i * step + longAxis]);
                out[i * STRIDE + 3] = Float.intBitsToFloat(from[i * step + IQuadTransformer.UV0]);
                out[i * STRIDE + 4] = Float.intBitsToFloat(from[i * step + IQuadTransformer.UV0 + 1]);
            }
            return out;
        }

        /** Folds a side with its leaf and keeps what is not in the wall: what is short of the frame, and of halves also what stands out in front of the wall. */
        void add(float[] shut, Direction facing, Folding.Leaf leaf, boolean halves) {
            float[] corners = shut.clone();
            for (int i = 0; i < corners.length; i += STRIDE) {
                corners[i + FROM] = leaf.fromFrame(shut[i + FROM], shut[i + OUT]);
                corners[i + OUT] = leaf.outOf(shut[i + FROM], shut[i + OUT]);
            }
            float[] way = new float[3];
            float from = facing.getAxis() == slide.getAxis() ? facing == slide ? -1f : 1f : 0f;
            float out = facing.getAxis().ordinal() == outAxis ? facing.getAxisDirection().getStep() * outSign : 0f;
            float turnedFrom = from * (float) Math.cos(leaf.turn()) - out * (float) Math.sin(leaf.turn());
            float turnedOut = from * (float) Math.sin(leaf.turn()) + out * (float) Math.cos(leaf.turn());
            way[slideAxis] = -slideSign * turnedFrom;
            way[outAxis] = outSign * turnedOut;
            way[longAxis] = facing.getAxis().ordinal() == longAxis ? facing.getAxisDirection().getStep() : 0f;
            float shade = level.getShade(way[0], way[1], way[2], true);
            keep(Folding.cut(corners, STRIDE, FROM, 0f, true), way, shade);
            if (halves) {
                float[] past = Folding.cut(corners, STRIDE, FROM, 0f, false);
                if (past.length > 0) {
                    keep(Folding.cut(past, STRIDE, OUT, Folding.WALL, true), way, shade);
                }
            }
        }

        /** A side with any number of corners as sides of four, in the block's own measures. */
        private void keep(float[] corners, float[] way, float shade) {
            int sides = corners.length / STRIDE;
            for (int i = 1; i + 1 < sides; i += 2) {
                corner(corners, 0, way, shade);
                corner(corners, i, way, shade);
                corner(corners, i + 1, way, shade);
                corner(corners, Math.min(i + 2, sides - 1), way, shade);
            }
        }

        private void corner(float[] corners, int index, float[] way, float shade) {
            if (count + KEPT > made.length) {
                made = Arrays.copyOf(made, made.length * 2);
            }
            int at = index * STRIDE;
            float along = corners[at + FROM] - beyond;
            made[count + slideAxis] = slideSign > 0 ? 1f - along : along;
            made[count + outAxis] = 0.5f + outSign * corners[at + OUT];
            made[count + longAxis] = corners[at + LONG];
            made[count + 3] = corners[at + 3];
            made[count + 4] = corners[at + 4];
            System.arraycopy(way, 0, made, count + 5, 3);
            made[count + 8] = shade;
            count += KEPT;
        }
    }
}
