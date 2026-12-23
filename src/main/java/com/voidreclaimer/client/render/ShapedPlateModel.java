package com.voidreclaimer.client.render;

import com.voidreclaimer.api.blockwear.BlockWearStage;
import com.voidreclaimer.hull.PlateShape;
import com.voidreclaimer.hull.ShapedBlock;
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
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.model.IDynamicBakedModel;
import net.neoforged.neoforge.client.model.data.ModelData;

/**
 * A shaped block's model, one for every state of a {@link ShapedBlock}: the shape's own sides ({@link PlateShape#sides}) with the block's
 * texture ({@link Skin}), laid as on a whole block, and a worn plate's crack over them. {@link JoinedPlateModel} goes round a hull plate's, so
 * a slope carries on the panels of the hull beside it. Each shape's quads are made once, when it is first drawn, and shared.
 */
final class ShapedPlateModel implements IDynamicBakedModel {
    private static final int STRIDE = net.neoforged.neoforge.client.model.IQuadTransformer.STRIDE;

    /** What is on the sides of a shape painted as the block's {@code face}. */
    interface Skin {
        TextureAtlasSprite at(BlockState state, Direction face);
    }

    private final Skin skin;
    private final TextureAtlasSprite particle;
    private final TextureAtlasSprite[] cracks;
    /** The colour its sides take from the block's colours, as in a model file; -1 for none. */
    private final int tint;
    private final boolean seeThrough;
    /** By shape, facing, half, wear and light ({@link #key}): the quads of each side of the block, and last those on none of them. */
    private final Map<Integer, List<List<BakedQuad>>> made = new ConcurrentHashMap<>();

    ShapedPlateModel(TextureAtlasSprite plate, TextureAtlasSprite[] cracks) {
        this((state, face) -> plate, plate, cracks, -1, false);
    }

    ShapedPlateModel(Skin skin, TextureAtlasSprite particle, TextureAtlasSprite[] cracks, int tint, boolean seeThrough) {
        this.skin = skin;
        this.particle = particle;
        this.cracks = cracks;
        this.tint = tint;
        this.seeThrough = seeThrough;
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand, ModelData data, @Nullable RenderType renderType) {
        if (state == null || !(state.getBlock() instanceof ShapedBlock)) {
            return List.of();
        }
        return made.computeIfAbsent(key(state), k -> bake(state)).get(side == null ? Direction.values().length : side.ordinal());
    }

    private static int key(BlockState state) {
        return (((ShapedBlock.shape(state).ordinal() * 4 + state.getValue(ShapedBlock.FACING).get2DDataValue()) * 2 + state.getValue(ShapedBlock.HALF).ordinal()) * 4
                + wear(state)) * 2 + (state.getOptionalValue(BlockStateProperties.LIT).orElse(false) ? 1 : 0);
    }

    private static int wear(BlockState state) {
        return state.getOptionalValue(BlockWearStage.STAGE).orElse(0);
    }

    private List<List<BakedQuad>> bake(BlockState state) {
        List<List<BakedQuad>> out = new ArrayList<>();
        for (int i = 0; i <= Direction.values().length; i++) {
            out.add(new ArrayList<>());
        }
        int stage = wear(state);
        List<PlateShape.Side> sides = ShapedBlock.shape(state).sides(state.getValue(ShapedBlock.FACING), state.getValue(ShapedBlock.HALF));
        for (boolean crack : stage == 0 ? new boolean[] {false} : new boolean[] {false, true}) {
            for (PlateShape.Side side : sides) {
                TextureAtlasSprite sprite = crack ? cracks[stage - 1] : skin.at(state, side.paintedAs());
                List<BakedQuad> quads = out.get(side.on() == null ? Direction.values().length : side.on().ordinal());
                fan(side, corners -> quads.add(quad(side, corners, sprite, crack ? -1 : tint)));
            }
        }
        return out.stream().map(List::copyOf).toList();
    }

    /** A fan of quads over a side's corners, each given as the numbers of its four; a triangle's last corner counts twice. */
    static void fan(PlateShape.Side side, java.util.function.Consumer<int[]> quad) {
        for (int i = 1; i + 1 < side.count(); i += 2) {
            quad.accept(new int[] {0, i, i + 1, Math.min(i + 2, side.count() - 1)});
        }
    }

    /** One quad of a side, its texture laid as the same spot of a whole block's has it. */
    static BakedQuad quad(PlateShape.Side side, int[] corners, TextureAtlasSprite sprite, int tint) {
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
        return new BakedQuad(vertices, tint, face, sprite, flat);
    }

    /** How light a slanting side is: between what the game gives the sides, the top and the foot, by how far it faces each. */
    static float shade(float x, float y, float z) {
        return x * x * 0.6f + y * y * (y > 0 ? 1f : 0.5f) + z * z * 0.8f;
    }

    @Override
    public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource rand, ModelData data) {
        return ChunkRenderTypeSet.of(wear(state) == 0 && !seeThrough ? RenderType.solid() : RenderType.cutout());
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
        return particle;
    }

    @Override
    public ItemOverrides getOverrides() {
        return ItemOverrides.EMPTY;
    }
}
