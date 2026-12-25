package com.voidreclaimer.client.render;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.hull.HangarDoorBlockEntity;
import com.voidreclaimer.hull.HullGrade;
import com.voidreclaimer.registry.ModBlocks;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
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
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.data.ModelData;

/**
 * A Hangar Door's block model as the chunk mesh sees it: a shut, still door's leaf, as a Sliding Hatch's ({@link SlidingHatchModel}), in
 * its paint. A door has a sheet of its own for each paint, with no panel lines or bolts ({@code NAME_door}, 4 x 4 blocks that repeat over the
 * world as a plate's do, {@link PlateSheet}), so a door of any size is one plain surface. Its renderer draws the same sides ({@link #painted}).
 */
public final class HangarDoorModel extends SlidingHatchModel {
    private static final Direction[] SIDES = {Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST, null};

    /** One side of the model, at its place on a paint's sheet. */
    private record Painted(BakedQuad quad, int place, TextureAtlasSprite sheet) {}

    private final Map<String, TextureAtlasSprite> sheets;
    private final Map<Painted, BakedQuad> made;

    private HangarDoorModel(BakedModel model, Map<String, TextureAtlasSprite> sheets, Map<Painted, BakedQuad> made) {
        super(model);
        this.sheets = sheets;
        this.made = made;
    }

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        return super.getModelData(level, pos, state, data).derive().with(JoinedPlateModel.KEY, PlateSheet.key(pos)).build();
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand, ModelData data, @Nullable RenderType renderType) {
        List<BakedQuad> quads = super.getQuads(state, side, rand, data, renderType);
        Integer key = data.get(JoinedPlateModel.KEY);
        if (key == null || quads.isEmpty()) {
            return quads;
        }
        List<BakedQuad> out = new ArrayList<>(quads.size());
        quads.forEach(quad -> out.add(paint(quad, key, data.get(HangarDoorBlockEntity.PAINT))));
        return out;
    }

    /** Every side of the leaf at {@code pos}, shut, in {@code paint}. Shared: never change one. */
    List<BakedQuad> painted(BlockState state, BlockPos pos, String paint, RandomSource random) {
        List<BakedQuad> out = new ArrayList<>(6);
        for (Direction side : SIDES) {
            random.setSeed(42L);
            for (BakedQuad quad : originalModel.getQuads(state, side, random, ModelData.EMPTY, RenderType.cutout())) {
                out.add(paint(quad, PlateSheet.key(pos), paint));
            }
        }
        return out;
    }

    /** A paint this version doesn't know shows as plain Hull Plate. */
    private BakedQuad paint(BakedQuad quad, int key, @Nullable String paint) {
        TextureAtlasSprite plain = sheets.get(HullGrade.STANDARD.name());
        TextureAtlasSprite sheet = paint == null ? plain : sheets.getOrDefault(paint, plain);
        return made.computeIfAbsent(new Painted(quad, PlateSheet.place(key, quad.getDirection()), sheet), of -> JoinedPlateModel.onSheet(of.quad(), of.place(), of.sheet()));
    }

    /** Every Hangar Door state's model, wrapped once the models are baked (and again on each resource reload). */
    @EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    static final class Wrap {
        private Wrap() {}

        @SubscribeEvent
        static void onModifyBakingResult(ModelEvent.ModifyBakingResult event) {
            Map<String, TextureAtlasSprite> sheets = new java.util.HashMap<>();
            for (HullGrade grade : HullGrade.EVERY) {
                sheets.put(grade.name(), event.getTextureGetter().apply(new Material(TextureAtlas.LOCATION_BLOCKS, VoidReclaimer.id("block/" + grade.name() + "_door"))));
            }
            Map<Painted, BakedQuad> made = new ConcurrentHashMap<>();
            for (BlockState state : ModBlocks.HANGAR_DOOR.get().getStateDefinition().getPossibleStates()) {
                event.getModels().computeIfPresent(BlockModelShaper.stateToModelLocation(state),
                        (location, model) -> model instanceof HangarDoorModel ? model : new HangarDoorModel(model, sheets, made));
            }
        }
    }
}
