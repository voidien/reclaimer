package com.voidreclaimer.monolith;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.monolith.HouseDesign;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/** The small houses villagers build. Each is a data file, so a pack can add to them or replace them. */
public final class BuiltinHouses {
    public static final Map<ResourceKey<HouseDesign>, HouseDesign> ALL = build();

    private BuiltinHouses() {}

    private static Map<String, BlockState> palette(Block floor, Block post, Block door, Block bed) {
        Map<String, BlockState> palette = new LinkedHashMap<>();
        palette.put("#", floor.defaultBlockState());
        palette.put("L", post.defaultBlockState());
        palette.put("G", Blocks.GLASS_PANE.defaultBlockState());
        palette.put("T", Blocks.TORCH.defaultBlockState());
        palette.put("D", door.defaultBlockState().setValue(DoorBlock.FACING, Direction.NORTH).setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        palette.put("d", door.defaultBlockState().setValue(DoorBlock.FACING, Direction.NORTH).setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        palette.put("B", bed.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH).setValue(BedBlock.PART, BedPart.FOOT));
        palette.put("b", bed.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH).setValue(BedBlock.PART, BedPart.HEAD));
        return palette;
    }

    private static Map<ResourceKey<HouseDesign>, HouseDesign> build() {
        Map<ResourceKey<HouseDesign>, HouseDesign> houses = new LinkedHashMap<>();
        add(houses, "hut", new HouseDesign(palette(Blocks.OAK_PLANKS, Blocks.OAK_LOG, Blocks.OAK_DOOR, Blocks.WHITE_BED), List.of(
                List.of("#####", "#####", "#####", "#####", "#####"),
                List.of("L###L", "#.Tb#", "#..B#", "#...#", "L#D#L"),
                List.of("L#G#L", "G...G", "#...#", "G...G", "L#d#L"),
                List.of("L###L", "#...#", "#...#", "#...#", "L###L"),
                List.of("#####", "#####", "#####", "#####", "#####")), new BlockPos(2, 1, 5)));
        add(houses, "cottage", new HouseDesign(palette(Blocks.SPRUCE_PLANKS, Blocks.COBBLESTONE, Blocks.SPRUCE_DOOR, Blocks.BROWN_BED), List.of(
                List.of("#######", "#######", "#######", "#######", "#######"),
                List.of("L#####L", "#b...T#", "#B....#", "#.....#", "L##D##L"),
                List.of("L##G##L", "G.....G", "#.....#", "G.....G", "L##d##L"),
                List.of("L#####L", "#.....#", "#.....#", "#.....#", "L#####L"),
                List.of("#######", "#######", "#######", "#######", "#######")), new BlockPos(3, 1, 5)));
        add(houses, "lean_to", new HouseDesign(palette(Blocks.BIRCH_PLANKS, Blocks.STRIPPED_BIRCH_LOG, Blocks.BIRCH_DOOR, Blocks.LIGHT_GRAY_BED), List.of(
                List.of("#####", "#####", "#####", "#####"),
                List.of("L###L", "#b.T#", "#B..#", "L#D#L"),
                List.of("L#G#L", "G...G", "#...#", "L#d#L"),
                List.of("#####", "#####", "#####", "#####")), new BlockPos(2, 1, 4)));
        return houses;
    }

    private static void add(Map<ResourceKey<HouseDesign>, HouseDesign> houses, String name, HouseDesign design) {
        houses.put(ResourceKey.create(VoidReclaimerRegistries.HOUSE_DESIGN, VoidReclaimer.id(name)), design);
    }
}
