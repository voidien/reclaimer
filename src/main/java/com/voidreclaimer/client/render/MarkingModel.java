package com.voidreclaimer.client.render;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.hull.MarkRing;
import com.voidreclaimer.hull.Marking;
import com.voidreclaimer.hull.MarkingBlock;
import com.voidreclaimer.hull.MarkingBlockEntity;
import com.voidreclaimer.hull.OnFace;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import javax.annotation.Nullable;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;

/**
 * A {@link MarkingBlock} as its block entity says ({@link MarkingBlockEntity#LOOK}): one sheet a hair off the face it is on, seen from the front, and
 * through a window from behind. Baked into the chunk, so a wall of them costs nothing a frame.
 */
public final class MarkingModel extends BakedModelWrapper<BakedModel> {
    /** How far the sheet is off its face: a quarter of a sixteenth, as redstone dust is. */
    private static final double OFF = 0.25 / 16;
    /** Its corners as it lies on a floor, x and z, against the clock seen from above. */
    private static final int[][] CORNERS = {{0, 0}, {0, 1}, {1, 1}, {1, 0}};

    private record Key(BlockState state, MarkingBlockEntity.Look look) {}

    private final Function<ResourceLocation, TextureAtlasSprite> sprites;
    private final Map<Key, List<BakedQuad>> made;

    /** @param made the quads made so far, shared by the block's states */
    public MarkingModel(BakedModel plain, Function<ResourceLocation, TextureAtlasSprite> sprites, Map<Key, List<BakedQuad>> made) {
        super(plain);
        this.sprites = sprites;
        this.made = made;
    }

    /** An empty map for {@link #MarkingModel}, one for each time the models are loaded. */
    public static Map<Key, List<BakedQuad>> cache() {
        return new ConcurrentHashMap<>();
    }

    private static MarkingBlockEntity.Look look(ModelData data) {
        MarkingBlockEntity.Look look = data.get(MarkingBlockEntity.LOOK);
        return look == null ? new MarkingBlockEntity.Look(Marking.LINE, MarkRing.ALONE) : look;
    }

    private TextureAtlasSprite sprite(MarkingBlockEntity.Look look) {
        return sprites.apply(VoidReclaimer.id(look.marking().texture(look.ring().wide())));
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand, ModelData data, @Nullable RenderType layer) {
        if (state == null || side != null || layer != null && layer != RenderType.cutout()) {
            return List.of();
        }
        return made.computeIfAbsent(new Key(state, look(data)), key -> List.of(quad(key, true), quad(key, false)));
    }

    /** Where on its texture (0 to 1 across the whole of a landing circle) a corner of the sheet is, {@code x} and {@code z} as it lies on a floor before it is turned. */
    static float[] at(MarkRing ring, boolean flipped, int x, int z) {
        return new float[] {(ring.across() + (flipped ? 1 - x : x)) / (float) ring.wide(), (ring.down() + z) / (float) ring.wide()};
    }

    private BakedQuad quad(Key key, boolean front) {
        BlockState state = key.state;
        Direction facing = state.getValue(MarkingBlock.FACING);
        boolean flipped = state.getValue(MarkingBlock.FLIPPED) && key.look.marking().flips();
        float[] corners = new float[12];
        float[] u = new float[4];
        float[] v = new float[4];
        for (int i = 0; i < 4; i++) {
            int[] corner = CORNERS[front ? i : 3 - i];
            float[] at = at(key.look.ring(), flipped, corner[0], corner[1]);
            u[i] = at[0];
            v[i] = at[1];
            double x = corner[0] - 0.5;
            double z = corner[1] - 0.5;
            for (int turn = state.getValue(MarkingBlock.TURN); turn > 0; turn--) {
                double was = x;
                x = -z;
                z = was;
            }
            Vec3 on = OnFace.turned(facing, new Vec3(x + 0.5, OFF, z + 0.5));
            corners[3 * i] = (float) on.x;
            corners[3 * i + 1] = (float) on.y;
            corners[3 * i + 2] = (float) on.z;
        }
        Direction to = front ? facing : facing.getOpposite();
        return ShapedPlateModel.quad(corners, u, v, to.getStepX(), to.getStepY(), to.getStepZ(), sprite(key.look), key.look.marking().dyed() ? 0 : -1);
    }

    @Override
    public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource rand, ModelData data) {
        return ChunkRenderTypeSet.of(RenderType.cutout());
    }

    @Override
    public TextureAtlasSprite getParticleIcon(ModelData data) {
        return sprite(look(data));
    }
}
