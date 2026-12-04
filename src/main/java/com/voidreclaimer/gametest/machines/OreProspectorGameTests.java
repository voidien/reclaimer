package com.voidreclaimer.gametest.machines;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.asteroid.OreProspector;
import com.voidreclaimer.energy.EnergyData;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModItems;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** What an Ore Prospector marks. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class OreProspectorGameTests {
    /** From the middle of a chunk, all of this lies in the 3 x 3 chunks a test holds. */
    private static final int REACH = 20;

    private OreProspectorGameTests() {}

    private static void put(ServerLevel level, BlockPos pos, Block block) {
        level.setBlock(pos, block.defaultBlockState(), 3);
    }

    private static List<BlockPos> scan(ServerLevel level, Vec3 from) {
        return OreProspector.scan(level, from, REACH).stream().map(OreProspector.Mark::at).toList();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void itMarksTheNearestOfEachOreThroughTheRock(GameTestHelper helper) {
        BlockPos origin = new BlockPos(194_008, 300, 8);
        TestAreas.inEntityTickingArea(helper, origin, REACH + 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos iron = origin.east(3);
            BlockPos farIron = origin.east(12);
            BlockPos rich = origin.south(5);
            BlockPos alloy = origin.west(15);
            put(level, iron, ModBlocks.ASTEROID_IRON_ORE.get());
            put(level, farIron, ModBlocks.ASTEROID_IRON_ORE.get());
            put(level, rich, ModBlocks.RICH_ASTEROID_METALLIC.get());
            put(level, alloy, ModBlocks.ASTEROID_VOID_ALLOY_ORE.get());
            put(level, origin.west(14), ModBlocks.ASTEROID_METALLIC.get());
            put(level, origin.above(2), ModBlocks.ASTEROID_METALLIC.get());
            put(level, origin.north(21), ModBlocks.ASTEROID_COPPER_ORE.get());
            Vec3 from = Vec3.atCenterOf(origin);

            helper.assertTrue(scan(level, from).equals(List.of(iron, rich, alloy)), "marks: " + OreProspector.scan(level, from, REACH));
            helper.assertTrue(OreProspector.scan(level, from, REACH).get(2).block() == ModBlocks.ASTEROID_VOID_ALLOY_ORE.get(), "the mark names the wrong ore");

            // It reads the real blocks, so a mined one is gone and the next of that ore takes its place.
            put(level, iron, Blocks.AIR);
            helper.assertTrue(scan(level, from).equals(List.of(rich, farIron, alloy)), "after mining: " + OreProspector.scan(level, from, REACH));
            helper.succeed();
        });
    }

    /** The section a body is in isn't always where the nearest block is. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aNearerBlockInTheNextSectionWins(GameTestHelper helper) {
        BlockPos origin = new BlockPos(194_408, 300, 8);
        TestAreas.inEntityTickingArea(helper, origin, REACH + 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos sameSection = origin.west(4);
            BlockPos nextSection = origin.east(9);
            put(level, sameSection, ModBlocks.ASTEROID_IRON_ORE.get());
            put(level, nextSection, ModBlocks.ASTEROID_IRON_ORE.get());
            Vec3 from = Vec3.atCenterOf(origin.east(7));
            helper.assertTrue(scan(level, from).equals(List.of(nextSection)), "marks: " + OreProspector.scan(level, from, REACH));
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void itNeedsItsSensorAndPowerAndLoadsNothing(GameTestHelper helper) {
        BlockPos origin = new BlockPos(194_808, 300, 8);
        TestAreas.inEntityTickingArea(helper, origin, REACH + 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            try {
                BlockPos ore = origin.east(6);
                put(level, ore, ModBlocks.ASTEROID_IRON_ORE.get());
                helper.assertTrue(!OreProspector.has(player), "a body has a Prospector from nowhere");
                TestPlayers.installModule(player, ModuleKind.SENSOR, 0, new ItemStack(ModItems.ORE_PROSPECTOR.get()));
                helper.assertTrue(OreProspector.has(player), "the module did not count");
                helper.assertTrue(OreProspector.marks(player).stream().anyMatch(mark -> mark.at().equals(ore)), "no mark on the ore: " + OreProspector.marks(player));

                EnergyData energy = player.getData(ModAttachments.ENERGY);
                player.setData(ModAttachments.ENERGY, new EnergyData(0f, energy.capacity(), true));
                helper.assertTrue(OreProspector.marks(player).isEmpty(), "it marks in low power");

                int far = 9_000_000;
                helper.assertTrue(OreProspector.scan(level, new Vec3(far, 300.0, 0.0), REACH).isEmpty(), "marks in chunks nobody loaded");
                helper.assertTrue(!level.hasChunk(far >> 4, 0), "the scan loaded a chunk");
                helper.succeed();
            } finally {
                TestPlayers.remove(player);
            }
        });
    }

    /** The test pack tags a recovery compass as a Prospector and tuff bricks as something to find: no code names either. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aPackAddsProspectorsAndWhatTheyFind(GameTestHelper helper) {
        BlockPos origin = new BlockPos(195_208, 300, 8);
        TestAreas.inEntityTickingArea(helper, origin, REACH + 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            try {
                BlockPos found = origin.east(6);
                put(level, found, Blocks.TUFF_BRICKS);
                TestPlayers.installModule(player, ModuleKind.SENSOR, 0, new ItemStack(Items.RECOVERY_COMPASS));
                helper.assertTrue(OreProspector.has(player), "the tagged item did not count");
                helper.assertTrue(scan(level, Vec3.atCenterOf(origin)).equals(List.of(found)), "the tagged block is not marked");
                put(level, found, Blocks.AIR);
                helper.succeed();
            } finally {
                TestPlayers.remove(player);
            }
        });
    }
}
