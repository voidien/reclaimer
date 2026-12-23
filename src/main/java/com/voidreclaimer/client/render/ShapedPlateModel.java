package com.voidreclaimer.client.render;

import com.voidreclaimer.api.blockwear.BlockWearStage;
import com.voidreclaimer.hull.PlateShape;
import com.voidreclaimer.hull.ShapedPlateBlock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.model.IDynamicBakedModel;
import net.neoforged.neoforge.client.model.data.ModelData;

/**
 * A shaped hull plate's model, one for every state of a grade's {@link ShapedPlateBlock}: the shape's own sides ({@link PlateShape#sides})
 * with the plate's texture, laid as on a whole block, and a worn plate's crack over them. {@link JoinedPlateModel} goes round it, so a slope
 * carries on the panels of the hull beside it. Each shape's quads are made once, when it is first drawn, and shared.
 */
final class ShapedPlateModel implements IDynamicBakedModel {
    private static final int STRIDE = net.neoforged.neoforge.client.model.IQuadTransformer.STRIDE;

    private final TextureAtlasSprite plate;
    private final TextureAtlasSprite[] cracks;
    /** By shape, facing, half and wear ({@link #key}): the quads of each side of the block, and last those on none of them. */
    private final Map<Integer, List<List<BakedQuad>>> made = new ConcurrentHashMap<>();

    ShapedPlateModel(TextureAtlasSprite plate, TextureAtlasSprite[] cracks) {
        this.plate = plate;
        this.cracks = cracks;
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand, ModelData data, @Nullable RenderType renderType) {
        if (state == null || !(state.getBlock() instanceof ShapedPlateBlock)) {
            return List.of();
        }
        return made.computeIfAbsent(key(state), k -> bake(state)).get(side == null ? Direction.values().length : side.ordinal());
    }

    private static int key(BlockState state) {
        return ((state.getValue(ShapedPlateBlock.SHAPE).ordinal() * 4 + state.getValue(ShapedPlateBlock.FACING).get2DDataValue()) * 2
                + state.getValue(ShapedPlateBlock.HALF).ordinal()) * 4 + state.getValue(BlockWearStage.STAGE);
    }

    private List<List<BakedQuad>> bake(BlockState state) {
        List<List<BakedQuad>> out = new ArrayList<>();
        for (int i = 0; i <= Direction.values().length; i++) {
            out.add(new ArrayList<>());
        }
        int stage = state.getValue(BlockWearStage.STAGE);
        List<PlateShape.Side> sides = state.getValue(ShapedPlateBlock.SHAPE).sides(state.getValue(ShapedPlateBlock.FACING), state.getValue(ShapedPlateBlock.HALF));
        for (TextureAtlasSprite sprite : stage == 0 ? List.of(plate) : List.of(plate, cracks[stage - 1])) {
            for (PlateShape.Side side : sides) {
                List<BakedQuad> quads = out.get(side.on() == null ? Direction.values().length : side.on().ordinal());
                // A fan of quads over the side's corners; a triangle's last corner counts twice.
                for (int i = 1; i + 1 < side.count(); i += 2) {
                    quads.add(quad(side, new int[] {0, i, i + 1, Math.min(i + 2, side.count() - 1)}, sprite));
                }
            }
        }
        return out.stream().map(List::copyOf).toList();
    }

    /** One quad of a side, its texture laid as the same spot of a whole block's has it. */
    private static BakedQuad quad(PlateShape.Side side, int[] corners, TextureAtlasSprite sprite) {
        Direction face = side.paintedAs();
        int[] vertices = new int[4 * STRIDE];
        boolean flat = Math.abs(side.nx()) > 0.999f || Math.abs(side.ny()) > 0.999f || Math.abs(side.nz()) > 0.999f;
        int light = flat ? 0xFF : Math.round(255 * shade(side.nx(), side.ny(), side.nz()));
        int normal = (Math.round(side.nx() * 127) & 0xFF) | (Math.round(side.ny() * 127) & 0xFF) << 8 | (Math.round(side.nz() * 127) & 0xFF) << 16;
        float[] u = new float[4];
        float[] v = new float[4];
        float midU = 0;
        float midV = 0;
        for (int i = 0; i < 4; i++) {
            float x = side.corners()[3 * corners[i]];
            float y = side.corners()[3 * corners[i] + 1];
            float z = side.corners()[3 * corners[i] + 2];
            int at = i * STRIDE;
            vertices[at] = Float.floatToRawIntBits(x);
            vertices[at + 1] = Float.floatToRawIntBits(y);
            vertices[at + 2] = Float.floatToRawIntBits(z);
            vertices[at + net.neoforged.neoforge.client.model.IQuadTransformer.COLOR] = 0xFF000000 | light << 16 | light << 8 | light;
            vertices[at + net.neoforged.neoforge.client.model.IQuadTransformer.NORMAL] = normal;
            // The first place on a sheet is a whole block's own texture, a quarter of the sheet across and down.
            u[i] = PlateSheet.across(0, face, x, z) * PlateSheet.BLOCKS;
            v[i] = PlateSheet.down(0, face, y, z) * PlateSheet.BLOCKS;
            midU += u[i] / 4;
            midV += v[i] / 4;
        }
        float shrink = sprite.uvShrinkRatio();
        for (int i = 0; i < 4; i++) {
            vertices[i * STRIDE + net.neoforged.neoforge.client.model.IQuadTransformer.UV0] = Float.floatToRawIntBits(sprite.getU(Mth.lerp(shrink, u[i], midU)));
            vertices[i * STRIDE + net.neoforged.neoforge.client.model.IQuadTransformer.UV0 + 1] = Float.floatToRawIntBits(sprite.getV(Mth.lerp(shrink, v[i], midV)));
        }
        return new BakedQuad(vertices, -1, face, sprite, flat);
    }

    /** How light a slanting side is: between what the game gives the sides, the top and the foot, by how far it faces each. */
    static float shade(float x, float y, float z) {
        return x * x * 0.6f + y * y * (y > 0 ? 1f : 0.5f) + z * z * 0.8f;
    }

    @Override
    public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource rand, ModelData data) {
        return ChunkRenderTypeSet.of(state.getValue(BlockWearStage.STAGE) == 0 ? RenderType.solid() : RenderType.cutout());
    }

    @Override
    public boolean useAmbientOcclusion() {
        return true;
    }

    @Override
    public boolean isGui3d() {
        return true;
    }

    @Override
    public boolean usesBlockLight() {
        return true;
    }

    @Override
    public boolean isCustomRenderer() {
        return false;
    }

    @Override
    public TextureAtlasSprite getParticleIcon() {
        return plate;
    }

    @Override
    public ItemOverrides getOverrides() {
        return ItemOverrides.EMPTY;
    }
}
