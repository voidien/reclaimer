package com.voidreclaimer.client.render;

import com.voidreclaimer.hull.DomeBlockEntity;
import com.voidreclaimer.hull.DomeShape;
import com.voidreclaimer.hull.GlassTint;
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
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;

/**
 * A dome block's own part of its dome ({@link DomeShape}): its ribs in the steel of a window's frame, and its glass, seen from both sides, clear or
 * tinted as a window's is ({@link WindowModel}). One for every state; each part is made once for each way up and each tint it is seen in.
 */
final class DomeModel extends BakedModelWrapper<BakedModel> {
    private record Quads(List<BakedQuad> cut, List<BakedQuad> through) {}

    private final WindowModel.Art art;
    private final Map<DomeBlockEntity.Look, Quads> made = new ConcurrentHashMap<>();

    DomeModel(BakedModel plain, WindowModel.Art art) {
        super(plain);
        this.art = art;
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand, ModelData data, @Nullable RenderType layer) {
        if (state == null) {
            return super.getQuads(null, side, rand, data, layer);
        }
        DomeBlockEntity.Look look = data.get(DomeBlockEntity.LOOK);
        if (look == null || side != null || layer != null && !getRenderTypes(state, rand, data).contains(layer)) {
            return List.of();
        }
        Quads quads = made.get(look);
        if (quads == null) {
            quads = made.computeIfAbsent(look, this::bake);
        }
        return layer == null ? WindowModel.with(quads.cut(), quads.through()) : layer == RenderType.translucent() ? quads.through() : quads.cut();
    }

    private Quads bake(DomeBlockEntity.Look look) {
        boolean tinted = look.tint() != GlassTint.CLEAR;
        List<BakedQuad> cut = new ArrayList<>();
        List<BakedQuad> through = new ArrayList<>();
        for (DomeShape.Part part : look.piece().cell().parts()) {
            int count = part.corners().length / 3;
            // A fan of quads over the piece; a triangle's last corner counts twice.
            for (int i = 1; i + 1 < count; i += 2) {
                int last = Math.min(i + 2, count - 1);
                if (part.steel()) {
                    cut.add(quad(part, look, art.steel(), 1, 0, i, i + 1, last));
                } else {
                    TextureAtlasSprite glass = tinted ? art.tinted() : art.glass();
                    (tinted ? through : cut).add(quad(part, look, glass, 1, 0, i, i + 1, last));
                    (tinted ? through : cut).add(quad(part, look, glass, -1, last, i + 1, i, 0));
                }
            }
        }
        return new Quads(List.copyOf(cut), List.copyOf(through));
    }

    private static BakedQuad quad(DomeShape.Part part, DomeBlockEntity.Look look, TextureAtlasSprite sprite, int facing, int... corners) {
        Direction up = look.piece().up();
        float[] at = new float[12];
        float[] u = new float[4];
        float[] v = new float[4];
        for (int i = 0; i < 4; i++) {
            int corner = corners[i];
            DomeShape.turn(part.corners()[3 * corner], part.corners()[3 * corner + 1], part.corners()[3 * corner + 2], up, at, 3 * i);
            for (int axis = 0; axis < 3; axis++) {
                at[3 * i + axis] += 0.5f;
            }
            // Its two rows of the frame's texture, a little inside them: a corner on the very edge can take the next texture's colour.
            u[i] = part.steel() ? part.uv()[2 * corner] : part.uv()[2 * corner] / PlateSheet.BLOCKS;
            v[i] = part.steel() ? (0.1f + 0.8f * part.uv()[2 * corner + 1] + (part.lit() ? 0 : 1)) * 2 / 16f : part.uv()[2 * corner + 1] / PlateSheet.BLOCKS;
        }
        float[] normal = new float[3];
        DomeShape.turn(part.nx() * facing, part.ny() * facing, part.nz() * facing, up, normal, 0);
        BakedQuad quad = ShapedPlateModel.quad(at, u, v, normal[0], normal[1], normal[2], sprite, -1);
        if (!part.steel() && look.tint() != GlassTint.CLEAR) {
            WindowModel.stain(quad, look.tint().colour());
        }
        for (float place : at) {
            // Steel over the edge of its block (DomeShape gives it to the next one, where a block has none of the glass): smooth light is worked out from the
            // block's own corners, and further out than those it comes out too dark.
            if (place < -1e-3f || place > 1 + 1e-3f) {
                return new BakedQuad(quad.getVertices(), quad.getTintIndex(), quad.getDirection(), quad.getSprite(), quad.isShade(), false);
            }
        }
        return quad;
    }

    @Override
    public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource rand, ModelData data) {
        DomeBlockEntity.Look look = data.get(DomeBlockEntity.LOOK);
        return look == null || look.tint() == GlassTint.CLEAR ? WindowModel.CLEAR : WindowModel.TINTED;
    }
}
