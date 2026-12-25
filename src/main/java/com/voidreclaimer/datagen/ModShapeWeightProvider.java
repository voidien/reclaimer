package com.voidreclaimer.datagen;

import com.google.gson.JsonObject;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.hull.CarvedBlock;
import com.voidreclaimer.hull.HullGrade;
import com.voidreclaimer.hull.PlateShape;
import com.voidreclaimer.registry.ModBlocks;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.properties.StairsShape;

/**
 * What a cut plate weighs to Sable (the owner's answer n1222k-shape-weight, "Weigh them by how much metal is left"): the whole block's mass
 * times how much of it the shape fills, one file a block with an override for each shape. A Carved Block's pieces are in its block entity,
 * which physics never reads: it weighs an eighth of a Hull Plate for each half cube of it that has a piece, which is what it bumps with.
 *
 * <p>These come after the grades' own files (a higher priority wins), which still weigh the whole blocks and slabs.
 */
final class ModShapeWeightProvider implements DataProvider {
    private static final int PRIORITY = 1200;
    private static final String MASS = "sable:mass";
    /** What the whole blocks that are no grade of plate weigh in {@code physics_block_properties}. */
    private static final double LAMP = 0.4;
    private static final double WINDOW = 0.4;
    private static final double WIRED = 0.7;

    private final PackOutput.PathProvider paths;

    ModShapeWeightProvider(PackOutput output) {
        this.paths = output.createPathProvider(PackOutput.Target.DATA_PACK, "physics_block_properties/cut");
    }

    @Override
    public CompletableFuture<?> run(CachedOutput cache) {
        List<CompletableFuture<?>> files = new ArrayList<>();
        ModBlocks.HULL.values().forEach(set -> files.add(shapes(cache, set.shaped().get(), set.grade().mass())));
        ModBlocks.HULL.values().forEach(set -> files.add(stairs(cache, set.stairs().get(), set.grade().mass())));
        ModBlocks.COVER_FRAMES.values().forEach(set -> files.add(shapes(cache, set.shaped().get(), set.grade().mass())));
        files.add(shapes(cache, ModBlocks.HULL_LAMP_SHAPED.get(), LAMP));
        files.add(shapes(cache, ModBlocks.VIEWPORT_SHAPED.get(), WINDOW));
        files.add(shapes(cache, ModBlocks.WIRED_HULL_PLATE_SHAPED.get(), WIRED));
        // A block of a dome is one viewport, however little of it is in there.
        files.add(write(cache, ModBlocks.DOME_GLASS.get(), WINDOW, Map.of()));
        Map<String, Double> eighths = new TreeMap<>();
        for (int halves : CarvedBlock.HALVES.getPossibleValues()) {
            eighths.put("halves=" + halves, HullGrade.STANDARD.mass() * Integer.bitCount(halves) / 8.0);
        }
        files.add(write(cache, ModBlocks.CARVED_BLOCK.get(), HullGrade.STANDARD.mass(), eighths));
        return CompletableFuture.allOf(files.toArray(CompletableFuture[]::new));
    }

    private CompletableFuture<?> shapes(CachedOutput cache, Block block, double whole) {
        Map<String, Double> cut = new TreeMap<>();
        block.getStateDefinition().getProperties().stream().filter(property -> property.getValueClass() == PlateShape.class).forEach(property ->
                property.getPossibleValues().forEach(shape -> cut.put(property.getName() + "=" + ((PlateShape) shape).getSerializedName(), whole * ((PlateShape) shape).volume())));
        return write(cache, block, whole, cut);
    }

    /** Stairs are a shape on the wheel too, a block of their own: straight ones fill three quarters, an outer corner five eighths, an inner one seven. */
    private CompletableFuture<?> stairs(CachedOutput cache, Block block, double whole) {
        Map<String, Double> joined = new TreeMap<>();
        for (StairsShape shape : StairBlock.SHAPE.getPossibleValues()) {
            int eighths = shape == StairsShape.STRAIGHT ? 6 : shape == StairsShape.OUTER_LEFT || shape == StairsShape.OUTER_RIGHT ? 5 : 7;
            joined.put("shape=" + shape.getSerializedName(), whole * eighths / 8);
        }
        return write(cache, block, whole, joined);
    }

    private CompletableFuture<?> write(CachedOutput cache, Block block, double whole, Map<String, Double> cut) {
        JsonObject file = new JsonObject();
        file.addProperty("selector", BuiltInRegistries.BLOCK.getKey(block).toString());
        file.addProperty("priority", PRIORITY);
        file.add("properties", mass(whole));
        JsonObject overrides = new JsonObject();
        cut.forEach((state, mass) -> overrides.add(state, mass(mass)));
        file.add("overrides", overrides);
        Path path = paths.json(VoidReclaimer.id(BuiltInRegistries.BLOCK.getKey(block).getPath()));
        return DataProvider.saveStable(cache, file, path);
    }

    private static JsonObject mass(double mass) {
        JsonObject properties = new JsonObject();
        properties.addProperty(MASS, Math.round(mass * 10_000) / 10_000.0);
        return properties;
    }

    @Override
    public String getName() {
        return "Void Reclaimer weights of cut plates";
    }
}
