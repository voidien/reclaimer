package com.voidreclaimer.client.render;

import com.voidreclaimer.hull.CarvedBlock;
import com.voidreclaimer.hull.CarvedBlockEntity;
import com.voidreclaimer.hull.CarvedFaces;
import com.voidreclaimer.hull.Carving;
import com.voidreclaimer.hull.PlateShape;
import com.voidreclaimer.hull.Turns;
import com.voidreclaimer.registry.ModDataComponents;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;

/**
 * A {@link CarvedBlock}'s model: every side of its pieces that shows, painted with what the piece's block has at that spot of a whole one, so a
 * plate cut in half keeps its seams and rivets where they were. A piece of a block that is gone with its mod has this block's own plain look.
 */
public final class CarvedModel extends BakedModelWrapper<BakedModel> {
    /** A quad's colour number: its material's, times this, and the number its own model gives it. */
    private static final int TINTS = 16;
    private static final ModelProperty<Look> LOOK = new ModelProperty<>();

    /** What there is to draw: its rectangles, and by material the state it shows, the way round it stands in the world, and its model's data. */
    private record Look(Direction facing, List<CarvedFaces.Face> faces, List<BlockState> states, List<ModelData> data) {}

    CarvedModel(BakedModel plain) {
        super(plain);
    }

    /** The block a quad of colour number {@code tint} is of, as it stands, facing {@code facing}; null for none. */
    @Nullable
    public static BlockState tinted(@Nullable Carving carving, Direction facing, int tint) {
        if (carving == null || tint < 0 || tint / TINTS >= carving.materials().size()) {
            return null;
        }
        BlockState state = carving.materials().get(tint / TINTS).state();
        return state == null ? null : turned(state, facing);
    }

    /** The number that block's own colours know the quad by. */
    public static int ownTint(int tint) {
        return tint % TINTS;
    }

    @SuppressWarnings("deprecation")
    private static BlockState turned(BlockState state, Direction facing) {
        return state.rotate(Turns.to(facing));
    }

    private static Look look(Carving carving, Direction facing, @Nullable BlockAndTintGetter level, BlockPos pos) {
        List<BlockState> states = new ArrayList<>();
        List<ModelData> data = new ArrayList<>();
        for (Carving.Material material : carving.materials()) {
            BlockState state = material.state() == null ? null : turned(material.state(), facing);
            states.add(state);
            data.add(state == null || level == null ? ModelData.EMPTY : CoverFrameModel.modelOf(state).getModelData(level, pos, state, ModelData.EMPTY));
        }
        return new Look(facing, CarvedFaces.of(carving, i -> states.get(i) != null && !states.get(i).isSolidRender(EmptyBlockGetter.INSTANCE, BlockPos.ZERO)), states, data);
    }

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        Carving carving = data.get(CarvedBlockEntity.CARVING);
        return carving == null ? super.getModelData(level, pos, state, data) : data.derive().with(LOOK, look(carving, state.getValue(CarvedBlock.FACING), level, pos)).build();
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand, ModelData data, @Nullable RenderType layer) {
        Look look = data.get(LOOK);
        return look != null ? quads(originalModel, look, side, rand, layer) : data.has(CarvedBlockEntity.CARVING) || state == null ? super.getQuads(state, side, rand, data, layer) : List.of();
    }

    private static List<BakedQuad> quads(BakedModel plain, Look look, @Nullable Direction side, RandomSource rand, @Nullable RenderType layer) {
        long seed = rand.nextLong();
        List<BakedQuad> out = new ArrayList<>();
        for (CarvedFaces.Face face : look.faces()) {
            Direction to = Turns.to(look.facing()).rotate(face.to());
            if ((face.edge() ? to : null) != side) {
                continue;
            }
            BlockState of = look.states().get(face.material());
            BakedModel model = of == null ? plain : CoverFrameModel.modelOf(of);
            ModelData own = look.data().get(face.material());
            rand.setSeed(seed);
            if (layer != null && !(of == null ? layer == RenderType.solid() : model.getRenderTypes(of, rand, own).contains(layer))) {
                continue;
            }
            List<BakedQuad> laid = new ArrayList<>();
            CoverFrameModel.lay(laid, side(face, look.facing(), to), model, of, rand, seed, own, of == null ? null : layer);
            for (BakedQuad quad : laid) {
                out.add(!quad.isTinted() ? quad : new BakedQuad(quad.getVertices(), face.material() * TINTS + quad.getTintIndex(), quad.getDirection(), quad.getSprite(), quad.isShade(),
                        quad.hasAmbientOcclusion()));
            }
        }
        return out;
    }

    /** A rectangle where it is in the world: the whole block's side, each corner drawn in to the rectangle's, then turned. */
    private static PlateShape.Side side(CarvedFaces.Face face, Direction facing, Direction to) {
        float[] whole = CoverFrameModel.whole(face.to()).corners();
        float[] corners = new float[whole.length];
        for (int i = 0; i < whole.length; i += 3) {
            Vec3 at = Turns.turn(new Vec3(whole[i] > 0.5f ? face.most()[0] : face.least()[0], whole[i + 1] > 0.5f ? face.most()[1] : face.least()[1],
                    whole[i + 2] > 0.5f ? face.most()[2] : face.least()[2]), Turns.to(facing));
            corners[i] = (float) at.x;
            corners[i + 1] = (float) at.y;
            corners[i + 2] = (float) at.z;
        }
        return new PlateShape.Side(corners, to.getStepX(), to.getStepY(), to.getStepZ(), face.edge() ? to : null);
    }

    @Override
    public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource rand, ModelData data) {
        Look look = data.get(LOOK);
        if (look == null) {
            return super.getRenderTypes(state, rand, data);
        }
        List<ChunkRenderTypeSet> types = new ArrayList<>();
        for (int i = 0; i < look.states().size(); i++) {
            BlockState of = look.states().get(i);
            types.add(of == null ? ChunkRenderTypeSet.of(RenderType.solid()) : CoverFrameModel.modelOf(of).getRenderTypes(of, rand, look.data().get(i)));
        }
        return ChunkRenderTypeSet.union(types);
    }

    @Override
    public TextureAtlasSprite getParticleIcon(ModelData data) {
        Look look = data.get(LOOK);
        BlockState first = look == null || look.states().isEmpty() ? null : look.states().get(0);
        return first == null ? super.getParticleIcon(data) : CoverFrameModel.modelOf(first).getParticleIcon(look.data().get(0));
    }

    /** The item's: a model for each carving it is asked for, the last hundred or so kept. */
    static final class Items extends BakedModelWrapper<BakedModel> {
        private static final int KEPT = 128;

        private final ItemOverrides overrides = new ItemOverrides() {
            private final Map<Carving, BakedModel> made = Collections.synchronizedMap(new LinkedHashMap<>(16, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<Carving, BakedModel> eldest) {
                    return size() > KEPT;
                }
            });

            @Override
            public BakedModel resolve(BakedModel model, ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity entity, int seed) {
                Carving carving = stack.get(ModDataComponents.CARVING.get());
                if (carving == null) {
                    return model;
                }
                BakedModel known = made.get(carving);
                if (known == null) {
                    known = new One(originalModel, look(carving, Direction.NORTH, null, BlockPos.ZERO));
                    made.put(carving, known);
                }
                return known;
            }
        };

        Items(BakedModel plain) {
            super(plain);
        }

        @Override
        public ItemOverrides getOverrides() {
            return overrides;
        }
    }

    /** One carving's item. */
    private static final class One extends BakedModelWrapper<BakedModel> {
        private final Look look;
        private final Map<Integer, List<BakedQuad>> made = new java.util.concurrent.ConcurrentHashMap<>();
        private final List<RenderType> sheet;

        One(BakedModel plain, Look look) {
            super(plain);
            this.look = look;
            RandomSource rand = RandomSource.create(42L);
            boolean clear = look.states().stream().anyMatch(of -> of != null && CoverFrameModel.modelOf(of).getRenderTypes(of, rand, ModelData.EMPTY).contains(RenderType.translucent()));
            this.sheet = List.of(clear ? Sheets.translucentCullBlockSheet() : Sheets.cutoutBlockSheet());
        }

        @Override
        public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand) {
            return made.computeIfAbsent(side == null ? -1 : side.ordinal(), k -> quads(originalModel, look, side, RandomSource.create(42L), null));
        }

        @Override
        public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand, ModelData data, @Nullable RenderType layer) {
            return getQuads(state, side, rand);
        }

        @Override
        public BakedModel applyTransform(ItemDisplayContext context, com.mojang.blaze3d.vertex.PoseStack poses, boolean leftHand) {
            super.applyTransform(context, poses, leftHand);
            return this;
        }

        @Override
        public List<RenderType> getRenderTypes(ItemStack stack, boolean fabulous) {
            return sheet;
        }

        @Override
        public List<BakedModel> getRenderPasses(ItemStack stack, boolean fabulous) {
            return List.of(this);
        }
    }
}
