package com.voidreclaimer.client.render;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.blockwear.BlockWearStage;
import com.voidreclaimer.hull.Lying;
import com.voidreclaimer.hull.MarkRing;
import com.voidreclaimer.hull.Marking;
import com.voidreclaimer.hull.OnFace;
import com.voidreclaimer.hull.StenciledPlateBlockEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import javax.annotation.Nullable;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.IQuadTransformer;
import net.neoforged.neoforge.client.model.data.ModelData;

/**
 * A plate with markings painted into its sides ({@link StenciledPlateBlockEntity#SIDES}): the plate's own model, and over each painted side the same quad
 * again with the marking on it, cut out, as the game draws the grass over a grass block's dirt. Nothing stands off the side, and as the corners are the
 * very same ones the two never flicker. A worn plate's cracks go over the paint.
 */
public final class StenciledPlateModel extends BakedModelWrapper<BakedModel> {
    private static final int STRIDE = IQuadTransformer.STRIDE;

    /** One painted side as it is in the world. */
    private record Key(Marking marking, MarkRing ring, Lying lies) {}

    private final Function<ResourceLocation, TextureAtlasSprite> sprites;
    private final Map<Key, BakedQuad> made;

    /** @param made the painted quads made so far, shared by every plate: all have the same sides */
    StenciledPlateModel(BakedModel plate, Function<ResourceLocation, TextureAtlasSprite> sprites, Map<Key, BakedQuad> made) {
        super(plate);
        this.sprites = sprites;
        this.made = made;
    }

    /** An empty map for {@link #StenciledPlateModel}, one for each time the models are loaded. */
    static Map<Key, BakedQuad> cache() {
        return new ConcurrentHashMap<>();
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand, ModelData data, @Nullable RenderType layer) {
        List<BakedQuad> plate = layer == null || state == null || super.getRenderTypes(state, rand, data).contains(layer) ? super.getQuads(state, side, rand, data, layer) : List.of();
        Map<Direction, StenciledPlateBlockEntity.Side> sides = data.get(StenciledPlateBlockEntity.SIDES);
        if (state == null || side == null || sides == null || layer != null && layer != RenderType.cutout()) {
            return plate;
        }
        Lying block = Lying.of(state);
        StenciledPlateBlockEntity.Side on = sides.get(block.local(side));
        if (on == null) {
            return plate;
        }
        Key key = new Key(on.paint().marking(), on.paint().ring(), on.lies().within(block));
        BakedQuad paint = made.get(key);
        if (paint == null) {
            List<BakedQuad> bare = super.getQuads(state, side, rand, ModelData.EMPTY, null);
            if (bare.isEmpty()) {
                return plate;
            }
            paint = painted(bare.get(0), key);
            made.put(key, paint);
        }
        List<BakedQuad> out = new ArrayList<>(plate);
        // The crack of a worn plate is the last of its quads.
        out.add(BlockWearStage.of(state) > 0 && !out.isEmpty() ? out.size() - 1 : out.size(), paint);
        return out;
    }

    /** {@code side}, a plate's whole side, with the marking on it. */
    private BakedQuad painted(BakedQuad side, Key key) {
        Marking marking = key.marking;
        TextureAtlasSprite sprite = sprites.apply(VoidReclaimer.id(marking.texture(key.ring.wide())));
        int[] vertices = side.getVertices().clone();
        float[][] at = new float[4][];
        float midU = 0;
        float midV = 0;
        for (int corner = 0; corner < 4; corner++) {
            int from = corner * STRIDE;
            at[corner] = onTexture(key.ring, key.lies, marking.flips(), new Vec3(Float.intBitsToFloat(vertices[from]), Float.intBitsToFloat(vertices[from + 1]), Float.intBitsToFloat(vertices[from + 2])));
            midU += at[corner][0] / 4;
            midV += at[corner][1] / 4;
        }
        float shrink = sprite.uvShrinkRatio();
        for (int corner = 0; corner < 4; corner++) {
            int uv = corner * STRIDE + IQuadTransformer.UV0;
            vertices[uv] = Float.floatToRawIntBits(sprite.getU(Mth.lerp(shrink, at[corner][0], midU)));
            vertices[uv + 1] = Float.floatToRawIntBits(sprite.getV(Mth.lerp(shrink, at[corner][1], midV)));
        }
        return new BakedQuad(vertices, marking.dyed() ? tint(key.lies.facing()) : -1, side.getDirection(), sprite, side.isShade(), side.hasAmbientOcclusion());
    }

    /** The tint number of the paint on {@code side}. Not 0: a broken block's bits ask for that one, and they are the plate's own colour. */
    static int tint(Direction side) {
        return 1 + side.get3DDataValue();
    }

    /** The side whose paint has the tint number {@code index}, null for a number that is no paint's. */
    @org.jetbrains.annotations.Nullable
    public static Direction tinted(int index) {
        return index >= 1 && index <= 6 ? Direction.from3DDataValue(index - 1) : null;
    }

    /** Where on the marking's texture (0 to 1 across the whole of a landing circle) {@code corner} of a block is, with paint that lies as {@code lies} on its side. */
    static float[] onTexture(MarkRing ring, Lying lies, boolean flips, Vec3 corner) {
        Vec3 floor = OnFace.local(lies.facing(), BlockPos.ZERO, corner);
        double x = floor.x - 0.5;
        double z = floor.z - 0.5;
        for (int turn = lies.turn(); turn > 0; turn--) {
            double was = x;
            x = z;
            z = -was;
        }
        return MarkingModel.at(ring, lies.flipped() && flips, (int) Math.round(x + 0.5), (int) Math.round(z + 0.5));
    }

    @Override
    public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource rand, ModelData data) {
        return ChunkRenderTypeSet.union(super.getRenderTypes(state, rand, data), ChunkRenderTypeSet.of(RenderType.cutout()));
    }
}
