package com.voidreclaimer.client.render;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.blockwear.BlockWearStage;
import com.voidreclaimer.hull.GlassTint;
import com.voidreclaimer.hull.PlateShape;
import com.voidreclaimer.hull.Window;
import com.voidreclaimer.registry.ModBlocks;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.IntStream;
import javax.annotation.Nullable;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.IQuadTransformer;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;

/**
 * A {@link Window}'s model in the world: glass, and steel along the edges where no other window goes on in the same plane ({@link WindowPane}), so
 * windows side by side are one wide pane, whatever its outline. Asked without a place (an item, a copycat, a moving contraption's block) it has
 * steel all round. The glass is part of a sheet of four by four blocks, so its streaks do not repeat in every block. One for all states of all
 * windows, dyed or not; tinted glass is drawn see-through, the steel and clear glass cut out. Each side's quads are made once for each way it can look, and shared.
 */
public final class WindowModel extends BakedModelWrapper<BakedModel> {
    /** Where the window is on its sheet ({@link PlateSheet#key}), and for each of its sides the {@link WindowPane#mask}. */
    private record Look(int key, int[] masks) {}

    private static final ModelProperty<Look> LOOK = new ModelProperty<>();
    static final ChunkRenderTypeSet CLEAR = ChunkRenderTypeSet.of(RenderType.cutout());
    static final ChunkRenderTypeSet TINTED = ChunkRenderTypeSet.of(RenderType.cutout(), RenderType.translucent());

    /** The pictures a window is made of. */
    record Art(TextureAtlasSprite steel, TextureAtlasSprite glass, TextureAtlasSprite tinted, TextureAtlasSprite[] cracks) {}

    /** One look of one side: which of {@link WindowSides} it is, the edges it has, where on the sheet, how worn and tinted. */
    private record Key(PlateShape.Side side, int mask, int place, int wear, GlassTint tint) {}

    /** A side's quads: those cut out, and those see-through. */
    private record Quads(List<BakedQuad> cut, List<BakedQuad> through) {}

    private final Art art;
    private final Map<Key, Quads> made;

    WindowModel(BakedModel plain, Art art, Map<Key, Quads> made) {
        super(plain);
        this.art = art;
        this.made = made;
    }

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        return Window.is(state) ? data.derive().with(LOOK, look(level, pos, state)).build() : super.getModelData(level, pos, state, data);
    }

    private static Look look(BlockAndTintGetter level, BlockPos pos, BlockState state) {
        List<WindowPane.Beside> around = new ArrayList<>();
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int x = -1; x <= 1; x++) {
            for (int y = -1; y <= 1; y++) {
                for (int z = -1; z <= 1; z++) {
                    BlockState beside = x == 0 && y == 0 && z == 0 ? null : level.getBlockState(at.setWithOffset(pos, x, y, z));
                    if (beside != null && Window.is(beside)) {
                        for (PlateShape.Side side : WindowSides.of(beside)) {
                            if (seen(level, at, beside, side)) {
                                around.add(new WindowPane.Beside(side, x, y, z));
                            }
                        }
                    }
                }
            }
        }
        List<PlateShape.Side> sides = WindowSides.of(state);
        int[] masks = new int[sides.size()];
        for (int i = 0; i < masks.length; i++) {
            masks[i] = around.isEmpty() ? WindowPane.alone(sides.get(i)) : WindowPane.mask(sides.get(i), around);
        }
        return new Look(PlateSheet.key(pos), masks);
    }

    private static boolean seen(BlockAndTintGetter level, BlockPos pos, BlockState state, PlateShape.Side side) {
        return side.on() == null || Block.shouldRenderFace(state, level, pos, side.on(), pos.relative(side.on()));
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand, ModelData data, @Nullable RenderType layer) {
        if (state == null || !Window.is(state)) {
            return super.getQuads(state, side, rand, data, layer);
        }
        if (layer != null && !getRenderTypes(state, rand, data).contains(layer)) {
            return List.of();
        }
        Look look = data.get(LOOK);
        List<PlateShape.Side> sides = WindowSides.of(state);
        List<BakedQuad> out = List.of();
        for (int i = 0; i < sides.size(); i++) {
            PlateShape.Side each = sides.get(i);
            if (each.on() != side) {
                continue;
            }
            Key key = new Key(each, look == null ? WindowPane.alone(each) : look.masks()[i], look == null ? 0 : PlateSheet.place(look.key(), each.paintedAs()), wear(state),
                    state.getValue(GlassTint.TINT));
            Quads quads = made.get(key);
            if (quads == null) {
                quads = made.computeIfAbsent(key, this::bake);
            }
            if (layer != RenderType.translucent()) {
                out = with(out, quads.cut());
            }
            if (layer == null || layer == RenderType.translucent()) {
                out = with(out, quads.through());
            }
        }
        return out;
    }

    static List<BakedQuad> with(List<BakedQuad> all, List<BakedQuad> more) {
        if (all.isEmpty() || more.isEmpty()) {
            return all.isEmpty() ? more : all;
        }
        List<BakedQuad> out = new ArrayList<>(all);
        out.addAll(more);
        return out;
    }

    private static int wear(BlockState state) {
        return state.getOptionalValue(BlockWearStage.STAGE).orElse(0);
    }

    private Quads bake(Key key) {
        List<BakedQuad> out = new ArrayList<>();
        List<BakedQuad> through = new ArrayList<>();
        for (WindowPane.Piece piece : WindowPane.pieces(key.side(), key.mask())) {
            int count = piece.corners().length / 3;
            // A fan of quads over the piece; a triangle's last corner counts twice.
            for (int i = 1; i + 1 < count; i += 2) {
                int[] corners = {0, i, i + 1, Math.min(i + 2, count - 1)};
                (piece.kind() == WindowPane.Kind.GLASS && key.tint() != GlassTint.CLEAR ? through : out).add(quad(key, piece, corners));
                if (key.wear() > 0 && piece.kind() != WindowPane.Kind.RIVET) {
                    // The crack lies on the very same corners, so it is as near as what it lies on, and drawn after it.
                    out.add(ShapedPlateModel.quad(new PlateShape.Side(piece.corners(), key.side().nx(), key.side().ny(), key.side().nz(), key.side().on()), corners,
                            art.cracks()[key.wear() - 1], -1));
                }
            }
        }
        return new Quads(List.copyOf(out), List.copyOf(through));
    }

    private BakedQuad quad(Key key, WindowPane.Piece piece, int[] corners) {
        PlateShape.Side side = key.side();
        Direction face = side.paintedAs();
        float[] at = new float[12];
        float[] u = new float[4];
        float[] v = new float[4];
        for (int i = 0; i < 4; i++) {
            int corner = corners[i];
            System.arraycopy(piece.corners(), 3 * corner, at, 3 * i, 3);
            switch (piece.kind()) {
                case GLASS -> {
                    u[i] = PlateSheet.across(key.place(), face, at[3 * i], at[3 * i + 2]);
                    v[i] = PlateSheet.down(key.place(), face, at[3 * i + 1], at[3 * i + 2]);
                }
                case STEEL -> {
                    u[i] = piece.along()[corner];
                    v[i] = piece.in()[corner] + (piece.lit() ? 0 : 2 / 16f);
                }
                case RIVET -> {
                    u[i] = (corner == 0 || corner == 3 ? 12 : 14) / 16f;
                    v[i] = (corner < 2 ? 12 : 14) / 16f;
                }
            }
        }
        boolean tinted = piece.kind() == WindowPane.Kind.GLASS && key.tint() != GlassTint.CLEAR;
        BakedQuad quad = ShapedPlateModel.quad(at, u, v, side.nx(), side.ny(), side.nz(), tinted ? art.tinted() : piece.kind() == WindowPane.Kind.GLASS ? art.glass() : art.steel(), -1);
        if (tinted) {
            stain(quad, key.tint().colour());
        }
        return quad;
    }

    /** Multiplies a quad just made by a colour (0xRRGGBB); its own is a grey, the same in every channel. */
    static void stain(BakedQuad quad, int colour) {
        int[] vertices = quad.getVertices();
        for (int at = IQuadTransformer.COLOR; at < vertices.length; at += IQuadTransformer.STRIDE) {
            int light = vertices[at] & 255;
            vertices[at] = 0xFF000000 | (colour & 255) * light / 255 << 16 | (colour >> 8 & 255) * light / 255 << 8 | (colour >> 16 & 255) * light / 255;
        }
    }

    @Override
    public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource rand, ModelData data) {
        return state.getOptionalValue(GlassTint.TINT).orElse(GlassTint.CLEAR) == GlassTint.CLEAR ? CLEAR : TINTED;
    }

    /** Every window's states, wrapped once the models are baked (and again on each resource reload). */
    @EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    static final class Wrap {
        private Wrap() {}

        @SubscribeEvent
        static void onModifyBakingResult(ModelEvent.ModifyBakingResult event) {
            Art art = new Art(sprite(event, "viewport_frame"), sprite(event, "viewport_glass_sheet"), sprite(event, "viewport_tinted_sheet"),
                    IntStream.rangeClosed(1, 3).mapToObj(stage -> sprite(event, "wear_crack_" + stage)).toArray(TextureAtlasSprite[]::new));
            Map<Key, Quads> made = new ConcurrentHashMap<>();
            for (Block block : List.of(ModBlocks.VIEWPORT.get(), ModBlocks.VIEWPORT_SHAPED.get(), ModBlocks.VIEWPORT_PANE.get())) {
                for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                    event.getModels().computeIfPresent(BlockModelShaper.stateToModelLocation(state),
                            (location, model) -> model instanceof WindowModel ? model : new WindowModel(model, art, made));
                }
            }
            BakedModel[] dome = {null};
            for (BlockState state : ModBlocks.DOME_GLASS.get().getStateDefinition().getPossibleStates()) {
                event.getModels().computeIfPresent(BlockModelShaper.stateToModelLocation(state), (location, model) -> {
                    dome[0] = model instanceof DomeModel ? model : dome[0] == null ? new DomeModel(model, art) : dome[0];
                    return dome[0];
                });
            }
        }

        private static TextureAtlasSprite sprite(ModelEvent.ModifyBakingResult event, String name) {
            return event.getTextureGetter().apply(new Material(TextureAtlas.LOCATION_BLOCKS, VoidReclaimer.id("block/" + name)));
        }
    }
}
