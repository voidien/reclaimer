package com.voidreclaimer.client.render;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.blockwear.BlockWearStage;
import com.voidreclaimer.hull.ShipLightBlock;
import com.voidreclaimer.registry.ModBlocks;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReferenceArray;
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
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;

/**
 * A hull plate's block model as the chunk mesh sees it: its plate texture is swapped for the part of the plate's sheet at the block's
 * place in the world ({@link PlateSheet}), so the plates of a hull join into bigger panels. Asked without a place (an item, a copycat, a
 * moving contraption's block) it draws the block's own single plate. The block's own quads are shared and never changed (FerriteCore):
 * each keeps up to sixteen copies, one a place, made when first asked for. The cracks of a worn plate have another texture and stay.
 */
public final class JoinedPlateModel extends BakedModelWrapper<BakedModel> {
    static final ModelProperty<Integer> KEY = new ModelProperty<>();
    private static final int STRIDE = net.neoforged.neoforge.client.model.IQuadTransformer.STRIDE;
    private static final int UV = net.neoforged.neoforge.client.model.IQuadTransformer.UV0;

    private final TextureAtlasSprite plate;
    private final TextureAtlasSprite sheet;
    private final Map<BakedQuad, AtomicReferenceArray<BakedQuad>> joined;

    /** {@code joined} holds the copies made: one map for every state of a plate, whose states share most of their quads. */
    JoinedPlateModel(BakedModel model, TextureAtlasSprite plate, TextureAtlasSprite sheet, Map<BakedQuad, AtomicReferenceArray<BakedQuad>> joined) {
        super(model);
        this.plate = plate;
        this.sheet = sheet;
        this.joined = joined;
    }

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        return super.getModelData(level, pos, state, data).derive().with(KEY, PlateSheet.key(pos)).build();
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand, ModelData data, @Nullable RenderType renderType) {
        List<BakedQuad> quads = super.getQuads(state, side, rand, data, renderType);
        Integer key = data.get(KEY);
        if (key == null || quads.isEmpty()) {
            return quads;
        }
        List<BakedQuad> out = new ArrayList<>(quads.size());
        for (BakedQuad quad : quads) {
            out.add(quad.getSprite() == plate ? at(quad, PlateSheet.place(key, quad.getDirection())) : quad);
        }
        return out;
    }

    private BakedQuad at(BakedQuad quad, int place) {
        AtomicReferenceArray<BakedQuad> places = joined.computeIfAbsent(quad, q -> new AtomicReferenceArray<>(PlateSheet.PLACES));
        BakedQuad made = places.get(place);
        if (made == null) {
            made = onSheet(quad, place, sheet);
            places.set(place, made);
        }
        return made;
    }

    /** The same quad with the sheet's texture, each corner where the block's own corner lies on it. */
    static BakedQuad onSheet(BakedQuad quad, int place, TextureAtlasSprite sheet) {
        int[] vertices = quad.getVertices().clone();
        Direction face = quad.getDirection();
        float[] u = new float[4];
        float[] v = new float[4];
        float midU = 0;
        float midV = 0;
        for (int corner = 0; corner < 4; corner++) {
            int at = corner * STRIDE;
            float x = Float.intBitsToFloat(vertices[at]);
            float y = Float.intBitsToFloat(vertices[at + 1]);
            float z = Float.intBitsToFloat(vertices[at + 2]);
            u[corner] = PlateSheet.across(place, face, x, z);
            v[corner] = PlateSheet.down(place, face, y, z);
            midU += u[corner] / 4;
            midV += v[corner] / 4;
        }
        // Drawn in a hair toward the middle, as the game bakes every face, so no texel of the sprite beside it shows at an edge.
        float shrink = sheet.uvShrinkRatio();
        for (int corner = 0; corner < 4; corner++) {
            vertices[corner * STRIDE + UV] = Float.floatToRawIntBits(sheet.getU(net.minecraft.util.Mth.lerp(shrink, u[corner], midU)));
            vertices[corner * STRIDE + UV + 1] = Float.floatToRawIntBits(sheet.getV(net.minecraft.util.Mth.lerp(shrink, v[corner], midV)));
        }
        return new BakedQuad(vertices, quad.getTintIndex(), face, sheet, quad.isShade(), quad.hasAmbientOcclusion());
    }

    /** Every plate block's states, wrapped once the models are baked (and again on each resource reload). */
    @EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    static final class Wrap {
        private Wrap() {}

        @SubscribeEvent
        static void onModifyBakingResult(ModelEvent.ModifyBakingResult event) {
            TextureAtlasSprite[] cracks = IntStream.rangeClosed(1, 3).mapToObj(stage -> sprite(event, "block/wear_crack_" + stage)).toArray(TextureAtlasSprite[]::new);
            var stencils = StenciledPlateModel.cache();
            ModBlocks.HULL.values().forEach(set -> {
                TextureAtlasSprite plate = sprite(event, "block/" + set.grade().name());
                TextureAtlasSprite sheet = sprite(event, "block/" + set.grade().name() + "_sheet");
                Map<BakedQuad, AtomicReferenceArray<BakedQuad>> joined = new ConcurrentHashMap<>();
                for (Block block : List.of(set.block().get(), set.slab().get(), set.stairs().get())) {
                    for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                        event.getModels().computeIfPresent(BlockModelShaper.stateToModelLocation(state),
                                (location, model) -> model instanceof JoinedPlateModel ? model : new JoinedPlateModel(model, plate, sheet, joined));
                    }
                }
                shaped(event, set.shaped().get(), new JoinedPlateModel(new ShapedPlateModel(plate, cracks), plate, sheet, joined));
                // The plate with markings painted into its sides: joined as any other, with the paint over it.
                // Which way it lies turns only the paint, so all that are worn alike share one model.
                Map<Integer, BakedModel> worn = new java.util.HashMap<>();
                for (BlockState state : set.stenciled().get().getStateDefinition().getPossibleStates()) {
                    event.getModels().computeIfPresent(BlockModelShaper.stateToModelLocation(state), (location, model) -> worn.computeIfAbsent(BlockWearStage.of(state), stage ->
                            new StenciledPlateModel(new JoinedPlateModel(model, plate, sheet, joined), id -> event.getTextureGetter().apply(new Material(TextureAtlas.LOCATION_BLOCKS, id)), stencils)));
                }
            });
            // A Carved Block: its pieces' own looks (CarvedModel), and the same for its item.
            for (BlockState state : ModBlocks.CARVED_BLOCK.get().getStateDefinition().getPossibleStates()) {
                event.getModels().computeIfPresent(BlockModelShaper.stateToModelLocation(state), (location, model) -> model instanceof CarvedModel ? model : new CarvedModel(model));
            }
            event.getModels().computeIfPresent(net.minecraft.client.resources.model.ModelResourceLocation.inventory(ModBlocks.CARVED_BLOCK.getId()),
                    (location, model) -> model instanceof CarvedModel.Items ? model : new CarvedModel.Items(model));
            // An Engine Bell's item: its mount with the smallest bell on it, which a placed one's renderer draws (EngineBellRenderer).
            event.getModels().computeIfPresent(net.minecraft.client.resources.model.ModelResourceLocation.inventory(ModBlocks.ENGINE_BELL.getId()),
                    (location, model) -> model instanceof EngineBellRenderer.Item ? model : new EngineBellRenderer.Item(model,
                            Map.of(BellMesh.WALL, sprite(event, "block/engine_bell"), BellMesh.INSIDE, sprite(event, "block/engine_bell_inside"), BellMesh.TRIM, sprite(event, "block/engine_bell_trim"))));
            // A Strapped Fuel Tank: round, and open to the pieces it goes on in (StrappedTankModel).
            BakedModel crate = event.getModels().get(BlockModelShaper.stateToModelLocation(ModBlocks.STRAPPED_FUEL_TANK.get().defaultBlockState()));
            if (crate != null && !(crate instanceof StrappedTankModel)) {
                StrappedTankModel tank = new StrappedTankModel(crate, sprite(event, "block/strapped_fuel_tank"), sprite(event, "block/strapped_fuel_tank_end"),
                        sprite(event, "block/strapped_fuel_tank_strap"));
                shaped(event, ModBlocks.STRAPPED_FUEL_TANK.get(), tank);
                event.getModels().put(net.minecraft.client.resources.model.ModelResourceLocation.inventory(ModBlocks.STRAPPED_FUEL_TANK.getId()), tank);
            }
            // Cover Frames: bare as a plate is, covered as their cover (CoverFrameModel).
            ModBlocks.COVER_FRAMES.values().forEach(set -> {
                for (BlockState state : set.block().get().getStateDefinition().getPossibleStates()) {
                    event.getModels().computeIfPresent(BlockModelShaper.stateToModelLocation(state),
                            (location, model) -> model instanceof CoverFrameModel ? model : new CoverFrameModel(model, cracks));
                }
                shaped(event, set.shaped().get(), new CoverFrameModel(new ShapedPlateModel(sprite(event, "block/" + set.name()), cracks), cracks));
            });
            // Markings: what each one's block entity shows (MarkingModel).
            var markings = MarkingModel.cache();
            for (BlockState state : ModBlocks.MARKING.get().getStateDefinition().getPossibleStates()) {
                event.getModels().computeIfPresent(BlockModelShaper.stateToModelLocation(state), (location, model) -> model instanceof MarkingModel ? model
                        : new MarkingModel(model, id -> event.getTextureGetter().apply(new Material(TextureAtlas.LOCATION_BLOCKS, id)), markings));
            }
            // The hull's working blocks in a shape: their own textures, on no sheet.
            TextureAtlasSprite wired = sprite(event, "block/wired_hull_plate");
            TextureAtlasSprite wiredEnd = sprite(event, "block/wired_hull_plate_end");
            shaped(event, ModBlocks.WIRED_HULL_PLATE_SHAPED.get(), new ShapedPlateModel((state, face) -> face.getAxis() == Direction.Axis.Y ? wiredEnd : wired, wired, cracks, -1));
            TextureAtlasSprite lamp = sprite(event, "block/hull_lamp");
            TextureAtlasSprite lampOn = sprite(event, "block/hull_lamp_on");
            shaped(event, ModBlocks.HULL_LAMP_SHAPED.get(), new ShapedPlateModel((state, face) -> state.getValue(ShipLightBlock.LIT) ? lampOn : lamp, lamp, cracks, 0));
            shaped(event, ModBlocks.ENGINE_HOUSING.get(), new HousingModel(sprite(event, "block/engine_housing"), sprite(event, "block/engine_housing_end")));
            TubeModel tube = TubeModel.of(name -> sprite(event, name));
            ModBlocks.TUBES.values().forEach(block -> shaped(event, block.get(), tube));
            com.voidreclaimer.registry.ModItems.TUBES.forEach((name, item) -> event.getModels().computeIfPresent(
                    net.minecraft.client.resources.model.ModelResourceLocation.inventory(item.getId()),
                    (location, model) -> model instanceof TubeModel.Items ? model : new TubeModel.Items(model, tube, ModBlocks.TUBES.get(name).get().part())));
        }

        private static void shaped(ModelEvent.ModifyBakingResult event, Block block, BakedModel model) {
            for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                event.getModels().put(BlockModelShaper.stateToModelLocation(state), model);
            }
        }

        private static TextureAtlasSprite sprite(ModelEvent.ModifyBakingResult event, String path) {
            return event.getTextureGetter().apply(new Material(TextureAtlas.LOCATION_BLOCKS, VoidReclaimer.id(path)));
        }
    }
}
