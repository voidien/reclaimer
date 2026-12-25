package com.voidreclaimer.client.render;

import com.voidreclaimer.hull.tube.TubeBlock;
import com.voidreclaimer.hull.tube.TubeKind;
import com.voidreclaimer.hull.tube.TubePart;
import com.voidreclaimer.hull.tube.TubeSkin;
import com.voidreclaimer.hull.tube.TubeTurn;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import javax.annotation.Nullable;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.IDynamicBakedModel;
import net.neoforged.neoforge.client.model.data.ModelData;

/** The model of every piece of station tube: the sides {@link TubePart} says, turned as the piece lies. Each state's are made once, when first drawn. */
final class TubeModel implements IDynamicBakedModel {
    private final Map<TubeSkin, TextureAtlasSprite> skins;
    /** By state: the quads of each side of the block, and last those on none of them. */
    private final Map<BlockState, List<List<BakedQuad>>> made = new ConcurrentHashMap<>();

    private TubeModel(Map<TubeSkin, TextureAtlasSprite> skins) {
        this.skins = skins;
    }

    static TubeModel of(Function<String, TextureAtlasSprite> sprites) {
        Map<TubeSkin, TextureAtlasSprite> skins = new EnumMap<>(TubeSkin.class);
        for (TubeSkin skin : TubeSkin.values()) {
            skins.put(skin, sprites.apply(switch (skin) {
                case PLATE -> "block/tube_plate";
                case RIB -> "block/tube_rib";
                case END -> "block/tube_end";
                case LINING -> "block/tube_lining";
                case GLASS -> "block/viewport";
                case BRASS -> "block/docking_collar_band";
                case LATCH -> "block/docking_collar_latch";
            }));
        }
        return new TubeModel(skins);
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction on, RandomSource rand, ModelData data, @Nullable RenderType renderType) {
        if (state == null || !(state.getBlock() instanceof TubeBlock)) {
            return List.of();
        }
        return made.computeIfAbsent(state, this::bake).get(on == null ? Direction.values().length : on.ordinal());
    }

    private List<List<BakedQuad>> bake(BlockState state) {
        TubeBlock block = (TubeBlock) state.getBlock();
        TubeTurn way = block.way(state);
        List<List<BakedQuad>> out = new ArrayList<>();
        for (int i = 0; i <= Direction.values().length; i++) {
            out.add(new ArrayList<>());
        }
        for (TubePart.Face face : block.part().faces(block.spot(state))) {
            List<BakedQuad> into = out.get(face.on() == null ? Direction.values().length : way.turn(face.on()).ordinal());
            int before = into.size();
            quads(face, way::point, way.turn(face.out()), into);
            if (block.part().kind() == TubeKind.CAP && face.on() == null) {
                // The game's soft shadows are for sides that fill a block: on a cap's slopes they are black smears.
                into.subList(before, into.size()).replaceAll(quad -> new BakedQuad(quad.getVertices(), quad.getTintIndex(), quad.getDirection(), quad.getSprite(), quad.isShade(), false));
            }
        }
        return out.stream().map(List::copyOf).toList();
    }

    /** {@code face} in fours: a flat shape of more corners is several. */
    private void quads(TubePart.Face face, UnaryOperator<Vec3> placed, Vec3 out, List<BakedQuad> into) {
        int count = face.corners().size();
        Direction looks = Direction.getNearest(out.x, out.y, out.z);
        for (int i = 1; i + 1 < count; i += 2) {
            int[] four = {0, i, i + 1, Math.min(i + 2, count - 1)};
            int first = 0;
            Vec3[] at = new Vec3[4];
            for (int k = 0; k < 4; k++) {
                at[k] = placed.apply(face.corners().get(four[k]));
                first = start(looks, at[k]) > start(looks, at[first]) + 1e-4 ? k : first;
            }
            float[] corners = new float[12];
            float[] u = new float[4];
            float[] v = new float[4];
            for (int k = 0; k < 4; k++) {
                int from = (first + k) % 4;
                corners[3 * k] = (float) at[from].x;
                corners[3 * k + 1] = (float) at[from].y;
                corners[3 * k + 2] = (float) at[from].z;
                u[k] = face.u()[four[from]];
                v[k] = face.v()[four[from]];
            }
            into.add(ShapedPlateModel.quad(corners, u, v, (float) out.x, (float) out.y, (float) out.z, skins.get(face.skin()), -1));
        }
    }

    /** How near {@code at} is to the corner the game starts a side's four with: its soft shadows go by that order. */
    private static double start(Direction side, Vec3 at) {
        return switch (side) {
            case DOWN -> at.z - at.x;
            case UP -> -at.x - at.z;
            case NORTH -> at.x + at.y;
            case SOUTH -> at.y - at.x;
            case WEST -> at.y - at.z;
            case EAST -> at.y + at.z;
        };
    }

    @Override
    public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource rand, ModelData data) {
        return ChunkRenderTypeSet.of(state.getBlock() instanceof TubeBlock tube && tube.part().kind() == TubeKind.WINDOW ? RenderType.cutout() : RenderType.solid());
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
        return skins.get(TubeSkin.PLATE);
    }

    @Override
    public ItemOverrides getOverrides() {
        return ItemOverrides.EMPTY;
    }

    /** What a tube's item shows: the whole part it sets down, made as small as a block. */
    static final class Items extends BakedModelWrapper<BakedModel> {
        private final TubeModel tube;
        private final TubePart part;
        @Nullable
        private List<BakedQuad> made;

        Items(BakedModel bare, TubeModel tube, TubePart part) {
            super(bare);
            this.tube = tube;
            this.part = part;
        }

        @Override
        public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction on, RandomSource rand) {
            if (on != null) {
                return List.of();
            }
            if (made == null) {
                made = bake();
            }
            return made;
        }

        /** The bare model's own would hand itself on to be drawn: a plain block. */
        @Override
        public BakedModel applyTransform(net.minecraft.world.item.ItemDisplayContext seen, com.mojang.blaze3d.vertex.PoseStack pose, boolean leftHand) {
            super.applyTransform(seen, pose, leftHand);
            return this;
        }

        @Override
        public List<BakedModel> getRenderPasses(net.minecraft.world.item.ItemStack stack, boolean fabulous) {
            return List.of(this);
        }

        @Override
        public List<RenderType> getRenderTypes(net.minecraft.world.item.ItemStack stack, boolean fabulous) {
            return List.of(net.minecraft.client.renderer.Sheets.cutoutBlockSheet());
        }

        private List<BakedQuad> bake() {
            Set<Vec3i> cells = new HashSet<>(part.cells());
            Vec3 low = new Vec3(99, 99, 99);
            Vec3 high = new Vec3(-99, -99, -99);
            for (Vec3i cell : cells) {
                low = new Vec3(Math.min(low.x, cell.getX()), Math.min(low.y, cell.getY()), Math.min(low.z, cell.getZ()));
                high = new Vec3(Math.max(high.x, cell.getX() + 1), Math.max(high.y, cell.getY() + 1), Math.max(high.z, cell.getZ() + 1));
            }
            Vec3 middle = low.add(high).scale(0.5);
            double size = Math.max(high.x - low.x, Math.max(high.y - low.y, high.z - low.z));
            List<BakedQuad> out = new ArrayList<>();
            for (int spot = 0; spot < part.cells().size(); spot++) {
                Vec3i cell = part.cells().get(spot);
                for (TubePart.Face face : part.faces(spot)) {
                    if (face.on() == null || !cells.contains(cell.relative(face.on()))) {
                        tube.quads(face, at -> at.add(Vec3.atLowerCornerOf(cell)).subtract(middle).scale(1 / size).add(0.5, 0.5, 0.5), face.out(), out);
                    }
                }
            }
            return List.copyOf(out);
        }
    }
}
