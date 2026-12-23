package com.voidreclaimer.client.render;

import com.voidreclaimer.hull.EngineHousingBlock;
import com.voidreclaimer.hull.HousingShape;
import com.voidreclaimer.hull.OnFace;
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
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.model.IDynamicBakedModel;
import net.neoforged.neoforge.client.model.data.ModelData;

/**
 * An Engine Housing's model, one for all its states: the outline {@link HousingShape} says, its bands running round every side and its copper lip
 * at the exhaust, whichever way that is. Each state's sides are made once, when it is first drawn.
 */
final class HousingModel implements IDynamicBakedModel {
    private final TextureAtlasSprite side;
    private final TextureAtlasSprite end;
    /** By state: the quads of each side of the block, and last those on none of them. */
    private final Map<BlockState, List<List<BakedQuad>>> made = new ConcurrentHashMap<>();

    HousingModel(TextureAtlasSprite side, TextureAtlasSprite end) {
        this.side = side;
        this.end = end;
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction on, RandomSource rand, ModelData data, @Nullable RenderType renderType) {
        if (state == null || !(state.getBlock() instanceof EngineHousingBlock)) {
            return List.of();
        }
        return made.computeIfAbsent(state, this::bake).get(on == null ? Direction.values().length : on.ordinal());
    }

    private List<List<BakedQuad>> bake(BlockState state) {
        Direction facing = state.getValue(EngineHousingBlock.FACING);
        List<int[]> outline = HousingShape.outline(EngineHousingBlock.sides(state));
        List<List<BakedQuad>> out = new ArrayList<>();
        for (int i = 0; i <= Direction.values().length; i++) {
            out.add(new ArrayList<>());
        }
        int count = outline.size();
        for (int i = 0; i < count; i++) {
            int[] a = outline.get(i);
            int[] b = outline.get((i + 1) % count);
            // Going round as the outline does, what is outside is on the left: north when going east.
            Vec3 normal = new Vec3(b[1] - a[1], 0, a[0] - b[0]).normalize();
            boolean flat = a[0] == b[0] || a[1] == b[1];
            Direction local = flat ? Direction.getNearest(normal.x, 0, normal.z) : null;
            float from = flat ? 16 - along(local, a) : (float) Math.hypot(b[0] - a[0], b[1] - a[1]) >= 16 ? 16 : 11;
            float to = flat ? 16 - along(local, b) : from == 16 ? 0 : 5;
            Direction on = flat ? OnFace.world(facing, local) : null;
            float[][] corners = {{b[0], 16, b[1]}, {b[0], 0, b[1]}, {a[0], 0, a[1]}, {a[0], 16, a[1]}};
            out.get(on == null ? Direction.values().length : on.ordinal())
                    .add(quad(facing, corners, new float[] {to, to, from, from}, new float[] {0, 16, 16, 0}, normal, side));
        }
        for (boolean top : new boolean[] {true, false}) {
            Direction on = top ? facing : facing.getOpposite();
            for (int i = 1; i + 1 < count; i += 2) {
                int[] four = {0, i, i + 1, Math.min(i + 2, count - 1)};
                float[][] corners = new float[4][];
                float[] u = new float[4];
                float[] v = new float[4];
                for (int k = 0; k < 4; k++) {
                    // The outline goes round with the clock seen from above, so the top takes it backwards.
                    int[] at = outline.get(four[top ? 3 - k : k]);
                    corners[k] = new float[] {at[0], top ? 16 : 0, at[1]};
                    u[k] = at[0];
                    v[k] = top ? at[1] : 16 - at[1];
                }
                out.get(on.ordinal()).add(quad(facing, corners, u, v, new Vec3(0, top ? 1 : -1, 0), end));
            }
        }
        return out.stream().map(List::copyOf).toList();
    }

    /** How far {@code point} is along its side, going round. */
    private static int along(Direction side, int[] point) {
        return switch (side) {
            case NORTH -> point[0];
            case EAST -> point[1];
            case SOUTH -> 16 - point[0];
            default -> 16 - point[1];
        };
    }

    private static BakedQuad quad(Direction facing, float[][] corners, float[] u, float[] v, Vec3 normal, TextureAtlasSprite sprite) {
        float[] at = new float[12];
        for (int i = 0; i < 4; i++) {
            Vec3 spot = OnFace.turned(facing, new Vec3(corners[i][0] / 16, corners[i][1] / 16, corners[i][2] / 16));
            at[3 * i] = (float) spot.x;
            at[3 * i + 1] = (float) spot.y;
            at[3 * i + 2] = (float) spot.z;
            u[i] /= 16;
            v[i] /= 16;
        }
        Vec3 way = OnFace.way(facing, normal);
        return ShapedPlateModel.quad(at, u, v, (float) way.x, (float) way.y, (float) way.z, sprite, -1);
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
        return side;
    }

    @Override
    public ItemOverrides getOverrides() {
        return ItemOverrides.EMPTY;
    }
}
