package com.voidreclaimer.client.render;

import com.voidreclaimer.hull.StrappedTankBlock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;

/**
 * A Strapped Fuel Tank's model, one for all its states and its item: an eight-sided barrel that runs on into the next piece or ends in a dome,
 * and a brass strap round the middle of every piece. It lies in the chunk as any block does. Each state's faces are made once, when it is
 * first drawn; the item, asked with no state, is a tank of one piece standing up.
 */
final class StrappedTankModel extends BakedModelWrapper<BakedModel> {
    private static final int SIDES = 8;
    /** A dome from its end in: how far from the end of the block, and how wide. */
    private static final float[][] DOME = {{StrappedTankBlock.END, 3.4f}, {1.7f, 5.4f}, {3.4f, StrappedTankBlock.RADIUS}};
    private static final float STRAP = StrappedTankBlock.RADIUS + 0.7f, STRAP_FROM = 6.5f, STRAP_TO = 9.5f;

    private final TextureAtlasSprite side;
    private final TextureAtlasSprite end;
    private final TextureAtlasSprite strap;
    private final Map<Integer, List<BakedQuad>> made = new ConcurrentHashMap<>();

    /** {@code plain}: the block's own model, for how an item is held and the dust of breaking it. */
    StrappedTankModel(BakedModel plain, TextureAtlasSprite side, TextureAtlasSprite end, TextureAtlasSprite strap) {
        super(plain);
        this.side = side;
        this.end = end;
        this.strap = strap;
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction on, RandomSource rand) {
        if (on != null) {
            return List.of();
        }
        boolean placed = state != null && state.getBlock() instanceof StrappedTankBlock;
        Direction high = Direction.fromAxisAndDirection(placed ? state.getValue(StrappedTankBlock.AXIS) : Direction.Axis.Y, Direction.AxisDirection.POSITIVE);
        boolean low = placed && state.getValue(StrappedTankBlock.LOW), more = placed && state.getValue(StrappedTankBlock.HIGH);
        return made.computeIfAbsent(high.ordinal() * 4 + (low ? 1 : 0) + (more ? 2 : 0), key -> bake(high, low, more));
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction on, RandomSource rand, ModelData data, @Nullable RenderType layer) {
        return getQuads(state, on, rand);
    }

    private List<BakedQuad> bake(Direction high, boolean low, boolean more) {
        List<BakedQuad> out = new ArrayList<>();
        float from = low ? 0 : DOME[2][0], to = more ? 16 : 16 - DOME[2][0];
        // The barrel in two halves either side of the strap, each with the texture's own rows at its place.
        out.addAll(RoundMesh.quads(RoundMesh.band(SIDES, 8, StrappedTankBlock.RADIUS, from, StrappedTankBlock.RADIUS, 8, 8, true, 1, 1), high, side));
        out.addAll(RoundMesh.quads(RoundMesh.band(SIDES, 8, StrappedTankBlock.RADIUS, 8, StrappedTankBlock.RADIUS, to, 16 - to, true, 1, 1), high, side));
        if (!low) {
            dome(out, high, 0, 1);
        }
        if (!more) {
            dome(out, high, 16, -1);
        }
        out.addAll(RoundMesh.quads(RoundMesh.band(SIDES, 8, StrappedTankBlock.RADIUS, STRAP_FROM, STRAP, STRAP_FROM, 0, true, 1, 1), high, strap));
        out.addAll(RoundMesh.quads(RoundMesh.band(SIDES, 8, STRAP, STRAP_FROM, STRAP, STRAP_TO, 1, true, 1, 1), high, strap));
        out.addAll(RoundMesh.quads(RoundMesh.band(SIDES, 8, StrappedTankBlock.RADIUS, STRAP_TO, STRAP, STRAP_TO, 0, false, 1, 1), high, strap));
        return List.copyOf(out);
    }

    /** The dome at the end that is at {@code foot}, which goes in by {@code way}. */
    private void dome(List<BakedQuad> out, Direction high, float foot, int way) {
        boolean below = way > 0;
        for (int i = 0; i + 1 < DOME.length; i++) {
            float[] tip = DOME[i], root = DOME[i + 1];
            float row = i == 0 ? 3.4f : 6;
            out.addAll(RoundMesh.quads(below ? RoundMesh.band(SIDES, 8, tip[1], foot + tip[0], root[1], foot + root[0], row, true, 1, 1)
                    : RoundMesh.band(SIDES, 8, root[1], foot - root[0], tip[1], foot - tip[0], row, true, 1, 1), high, end));
        }
        // The lid, a slice a side.
        out.addAll(RoundMesh.quads(RoundMesh.band(SIDES, 8, 0, foot + way * DOME[0][0], DOME[0][1], foot + way * DOME[0][0], 0, below, 1, 1), high, end));
    }

    @Override
    public BakedModel applyTransform(net.minecraft.world.item.ItemDisplayContext context, com.mojang.blaze3d.vertex.PoseStack pose, boolean left) {
        super.applyTransform(context, pose, left);
        return this;
    }

    @Override
    public List<BakedModel> getRenderPasses(net.minecraft.world.item.ItemStack stack, boolean fabulous) {
        return List.of(this);
    }
}
