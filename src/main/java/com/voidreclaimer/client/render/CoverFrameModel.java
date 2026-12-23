package com.voidreclaimer.client.render;

import com.voidreclaimer.api.blockwear.BlockWearStage;
import com.voidreclaimer.hull.CoverFrame;
import com.voidreclaimer.hull.CoverFrameBlockEntity;
import com.voidreclaimer.hull.PlateShape;
import com.voidreclaimer.hull.ShapedBlock;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.IQuadTransformer;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import net.neoforged.neoforge.common.util.TriState;

/**
 * A {@link CoverFrame}'s model. Bare, it is the model it goes round. Covered and whole, it is the cover's own model, layers, colours, joined
 * textures and all; covered and in a shape, the shape's sides ({@link PlateShape#sides}) take what the cover has on the same side of a whole
 * block, so a slope of planks carries on the wall beside it. A worn frame's crack lies over either.
 */
public final class CoverFrameModel extends BakedModelWrapper<BakedModel> {
    /** The cover's own model data, as if it stood where the frame does. */
    private static final ModelProperty<ModelData> OWN = new ModelProperty<>();
    /** The sides a block of the cover's kind lies against, a bit each: see-through ones beside each other show no pane between them. */
    private static final ModelProperty<Integer> JOINED = new ModelProperty<>();
    private static final int STRIDE = IQuadTransformer.STRIDE;
    private static final float NEAR = 1e-3f;
    /** A whole block's sides, for the cracks of a whole frame. */
    private static final List<PlateShape.Side> WHOLE = List.of(
            side(Direction.UP, 0, 1, 1, 1, 1, 1, 1, 1, 0, 0, 1, 0), side(Direction.DOWN, 0, 0, 0, 1, 0, 0, 1, 0, 1, 0, 0, 1),
            side(Direction.NORTH, 1, 0, 0, 0, 0, 0, 0, 1, 0, 1, 1, 0), side(Direction.SOUTH, 0, 0, 1, 1, 0, 1, 1, 1, 1, 0, 1, 1),
            side(Direction.WEST, 0, 0, 0, 0, 0, 1, 0, 1, 1, 0, 1, 0), side(Direction.EAST, 1, 0, 1, 1, 0, 0, 1, 1, 0, 1, 1, 1));

    private final TextureAtlasSprite[] cracks;

    CoverFrameModel(BakedModel bare, TextureAtlasSprite[] cracks) {
        super(bare);
        this.cracks = cracks;
    }

    private static PlateShape.Side side(Direction on, float... corners) {
        return new PlateShape.Side(corners, on.getStepX(), on.getStepY(), on.getStepZ(), on);
    }

    static BakedModel modelOf(BlockState cover) {
        return Minecraft.getInstance().getBlockRenderer().getBlockModel(cover);
    }

    /** A whole block's side that faces {@code to}. */
    static PlateShape.Side whole(Direction to) {
        return WHOLE.stream().filter(side -> side.on() == to).findFirst().orElseThrow();
    }

    private static ModelData own(ModelData data) {
        ModelData own = data.get(OWN);
        return own == null ? ModelData.EMPTY : own;
    }

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        BlockState cover = data.get(CoverFrameBlockEntity.COVER);
        if (cover == null) {
            return super.getModelData(level, pos, state, data);
        }
        int joined = 0;
        if (state.getValue(CoverFrame.SEE_THROUGH)) {
            for (Direction side : Direction.values()) {
                BlockPos at = pos.relative(side);
                BlockState beside = level.getBlockState(at);
                BlockState seen = beside.getBlock() instanceof CoverFrame ? beside.getBlock() instanceof ShapedBlock ? null : CoverFrame.coverAt(level, at) : beside;
                if (seen != null && cover.skipRendering(seen, side)) {
                    joined |= 1 << side.ordinal();
                }
            }
        }
        return data.derive().with(OWN, modelOf(cover).getModelData(level, pos, cover, ModelData.EMPTY)).with(JOINED, joined).build();
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand, ModelData data, @Nullable RenderType layer) {
        BlockState cover = data.get(CoverFrameBlockEntity.COVER);
        if (cover == null || state == null) {
            return super.getQuads(state, side, rand, data, layer);
        }
        // The renderer seeds the dice before each side: the same draw picks the same one of a cover's several looks on all of them.
        long seed = rand.nextLong();
        List<BakedQuad> out = new ArrayList<>();
        BakedModel model = modelOf(cover);
        ModelData own = own(data);
        PlateShape shape = ShapedBlock.shape(state);
        List<PlateShape.Side> sides = shape == null ? WHOLE : shape.sides(state.getValue(ShapedBlock.FACING), state.getValue(ShapedBlock.HALF));
        Integer joined = data.get(JOINED);
        boolean open = side == null || joined == null || (joined & 1 << side.ordinal()) == 0;
        rand.setSeed(seed);
        if (open && (layer == null || model.getRenderTypes(cover, rand, own).contains(layer))) {
            if (shape == null) {
                rand.setSeed(seed);
                out.addAll(model.getQuads(cover, side, rand, own, layer));
            } else {
                for (PlateShape.Side part : sides) {
                    if (part.on() == side) {
                        lay(out, part, model, cover, rand, seed, own, layer);
                    }
                }
            }
        }
        int stage = state.getOptionalValue(BlockWearStage.STAGE).orElse(0);
        if (stage > 0 && (layer == null || layer == RenderType.cutout())) {
            for (PlateShape.Side part : sides) {
                if (part.on() == side) {
                    ShapedPlateModel.fan(part, corners -> out.add(ShapedPlateModel.quad(part, corners, cracks[stage - 1], -1)));
                }
            }
        }
        return out;
    }

    /** What the cover has on the side {@code part} is painted as, each layer of it, laid over {@code part}. */
    static void lay(List<BakedQuad> out, PlateShape.Side part, BakedModel model, @Nullable BlockState cover, RandomSource rand, long seed, ModelData own, @Nullable RenderType layer) {
        Direction face = part.paintedAs();
        int before = out.size();
        for (Direction from : new Direction[] {face, null}) {
            rand.setSeed(seed);
            for (BakedQuad quad : model.getQuads(cover, from, rand, own, layer)) {
                float[] map = quad.getDirection() == face ? map(quad, face) : null;
                if (map != null) {
                    ShapedPlateModel.fan(part, corners -> out.add(mapped(part, corners, quad, map)));
                }
            }
        }
        if (out.size() == before && fallsBack(model, cover, rand, seed, own, face, layer)) {
            ShapedPlateModel.fan(part, corners -> out.add(ShapedPlateModel.quad(part, corners, model.getParticleIcon(own), -1)));
        }
    }

    /**
     * Whether {@code layer} is where a cover with no whole quad on {@code face}, in any of its layers, gets its plain texture instead (its
     * side is in pieces, or it has none there): the first of them.
     */
    private static boolean fallsBack(BakedModel model, BlockState cover, RandomSource rand, long seed, ModelData own, Direction face, @Nullable RenderType layer) {
        rand.setSeed(seed);
        RenderType first = null;
        for (RenderType other : model.getRenderTypes(cover, rand, own)) {
            first = first == null ? other : first;
            for (Direction from : new Direction[] {face, null}) {
                rand.setSeed(seed);
                for (BakedQuad quad : model.getQuads(cover, from, rand, own, other)) {
                    if (quad.getDirection() == face && map(quad, face) != null) {
                        return false;
                    }
                }
            }
        }
        return layer == null || layer == first;
    }

    /**
     * How a cover's quad lays its texture on its side of the block: the texture's place at the side's upper left corner, and how far it moves
     * across and down. Null for a quad that is not the whole side.
     */
    @Nullable
    private static float[] map(BakedQuad quad, Direction face) {
        int[] vertices = quad.getVertices();
        float[][] corner = new float[3][];
        for (int i = 0; i < 4; i++) {
            int at = i * STRIDE;
            float x = Float.intBitsToFloat(vertices[at]);
            float y = Float.intBitsToFloat(vertices[at + 1]);
            float z = Float.intBitsToFloat(vertices[at + 2]);
            float a = PlateSheet.across(0, face, x, z) * PlateSheet.BLOCKS;
            float b = PlateSheet.down(0, face, y, z) * PlateSheet.BLOCKS;
            boolean left = Math.abs(a) < NEAR;
            boolean top = Math.abs(b) < NEAR;
            if (!left && Math.abs(a - 1) > NEAR || !top && Math.abs(b - 1) > NEAR) {
                return null;
            }
            if (left || top) {
                corner[left && top ? 0 : top ? 1 : 2] = new float[] {Float.intBitsToFloat(vertices[at + IQuadTransformer.UV0]), Float.intBitsToFloat(vertices[at + IQuadTransformer.UV0 + 1])};
            }
        }
        if (corner[0] == null || corner[1] == null || corner[2] == null) {
            return null;
        }
        return new float[] {corner[0][0], corner[0][1], corner[1][0] - corner[0][0], corner[1][1] - corner[0][1], corner[2][0] - corner[0][0], corner[2][1] - corner[0][1]};
    }

    /** A quad of the shape with {@code cover}'s texture, colour and glow. */
    private static BakedQuad mapped(PlateShape.Side part, int[] corners, BakedQuad cover, float[] map) {
        BakedQuad plain = ShapedPlateModel.quad(part, corners, cover.getSprite(), cover.getTintIndex());
        int[] vertices = plain.getVertices().clone();
        Direction face = part.paintedAs();
        for (int i = 0; i < 4; i++) {
            int at = i * STRIDE;
            float a = PlateSheet.across(0, face, Float.intBitsToFloat(vertices[at]), Float.intBitsToFloat(vertices[at + 2])) * PlateSheet.BLOCKS;
            float b = PlateSheet.down(0, face, Float.intBitsToFloat(vertices[at + 1]), Float.intBitsToFloat(vertices[at + 2])) * PlateSheet.BLOCKS;
            vertices[at + IQuadTransformer.UV0] = Float.floatToRawIntBits(map[0] + map[2] * a + map[4] * b);
            vertices[at + IQuadTransformer.UV0 + 1] = Float.floatToRawIntBits(map[1] + map[3] * a + map[5] * b);
            vertices[at + IQuadTransformer.UV2] = cover.getVertices()[at + IQuadTransformer.UV2];
        }
        return new BakedQuad(vertices, cover.getTintIndex(), face, cover.getSprite(), plain.isShade() && cover.isShade(), cover.hasAmbientOcclusion());
    }

    @Override
    public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource rand, ModelData data) {
        BlockState cover = data.get(CoverFrameBlockEntity.COVER);
        if (cover == null) {
            return super.getRenderTypes(state, rand, data);
        }
        ChunkRenderTypeSet types = modelOf(cover).getRenderTypes(cover, rand, own(data));
        return state.getOptionalValue(BlockWearStage.STAGE).orElse(0) == 0 ? types : ChunkRenderTypeSet.union(types, ChunkRenderTypeSet.of(RenderType.cutout()));
    }

    @Override
    public TriState useAmbientOcclusion(BlockState state, ModelData data, RenderType layer) {
        BlockState cover = data.get(CoverFrameBlockEntity.COVER);
        return cover == null ? super.useAmbientOcclusion(state, data, layer) : modelOf(cover).useAmbientOcclusion(cover, own(data), layer);
    }

    @Override
    public TextureAtlasSprite getParticleIcon(ModelData data) {
        BlockState cover = data.get(CoverFrameBlockEntity.COVER);
        return cover == null ? super.getParticleIcon(data) : modelOf(cover).getParticleIcon(own(data));
    }
}
