package com.voidreclaimer.gametest.body;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.asteroid.Drilling;
import com.voidreclaimer.gametest.Rigs;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModItems;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Replay finding 75 (2026-11-26, vrfirst6): a Depot under a pulling Encased Fan's stream, mined with the Matter Harvester, was lost: no item in
 * the pack, none in the world, and the hold had taken about three seconds where a Depot goes in one. These two tests run the replay's layout (the
 * {@code fan_line} rig, the fan pulling at 16 RPM, a rock ending the line three cells out, the Depot under the second cell) on the server's own
 * break path ({@code gameMode.destroyBlock}). They show what the replay's cause was: the fan did nothing to it. The hand held a Shaft, and an
 * item in the hand decides for itself ({@code Modules#activeType}: the tool module is the active one only with the hand empty), so the Harvester
 * was not the right tool: the Depot broke at the bare hand's pace, about three times slower, and being stone that wants a pickaxe it dropped nothing.
 * The HUD says it while the trigger is held ("EMPTY HAND NEEDED", {@code ToolReach#handFull}).
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class LostDepotGameTests {
    private LostDepotGameTests() {}

    /** The rig as the replay stood: the fan (x 3) pulls, its stream's cells are x 2, 1 and 0, a rock ends it at x 0 and the Depot is under the second cell. */
    private static BlockPos layout(ServerLevel level, BlockPos area) {
        Rigs.place(level, area, "fan_line");
        level.setBlock(area.offset(1, 2, 2), Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(area.offset(2, 1, 2), Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(area.offset(0, 2, 2), Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(area.offset(0, 1, 2), Blocks.STONE.defaultBlockState(), 3);
        return area.offset(1, 1, 2);
    }

    private static List<ItemEntity> drops(ServerLevel level, BlockPos around) {
        return level.getEntitiesOfClass(ItemEntity.class, new AABB(around).inflate(60));
    }

    /** With the hand empty and the Harvester picked the Depot comes back as its item, at rest where it stood, and the pulling fan does not move it. */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aDepotMinedWithTheHarvesterBesideAPullingFanStaysWhereItFell(GameTestHelper helper) {
        BlockPos area = new BlockPos(239_600, 80, 0);
        TestAreas.inEntityTickingArea(helper, area.offset(3, 2, 2), 12, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, area.getX() + 6.5, area.getY() + 1, area.getZ() + 2.5);
            TestPlayers.installModule(player, ModuleKind.TOOL, 0, new ItemStack(ModItems.MATTER_HARVESTER.get()));
            BlockPos depot = layout(level, area);
            BlockState state = AllBlocks.DEPOT.getDefaultState();
            helper.startSequence()
                    .thenWaitUntil(() -> {
                        float speed = ((KineticBlockEntity) level.getBlockEntity(area.offset(3, 2, 2))).getSpeed();
                        helper.assertTrue(speed == 16f, "the fan should run: it turns at " + speed);
                    })
                    .thenExecute(() -> {
                        level.setBlock(depot, state, 3);
                        helper.assertTrue(player.getMainHandItem().isEmpty() && player.hasCorrectToolForDrops(state, level, depot),
                                "with the hand empty the Harvester should be the right tool for a Depot");
                        helper.assertTrue(player.gameMode.destroyBlock(depot), "the Depot was not broken");
                    })
                    .thenIdle(200)
                    .thenExecute(() -> {
                        List<ItemEntity> found = drops(level, depot);
                        helper.assertTrue(found.size() == 1 && found.get(0).getItem().is(AllBlocks.DEPOT.asItem()), "the Depot should have come back as one item, the world holds " + found);
                        ItemEntity item = found.get(0);
                        helper.assertTrue(item.getDeltaMovement().equals(Vec3.ZERO) && item.position().distanceTo(Vec3.atCenterOf(depot)) < 1.0,
                                "the Depot's item should lie where it stood beside the pulling fan, it is at " + item.position() + " moving " + item.getDeltaMovement());
                        found.forEach(ItemEntity::discard);
                        TestPlayers.remove(player);
                    })
                    .thenSucceed();
        });
    }

    /** With a Shaft in the hand the Harvester is not the active tool: the Depot takes three times as long and comes back as nothing (the replay's loss). */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aDepotMinedWithAnItemInTheHandIsLostAndTakesThreeTimesAsLong(GameTestHelper helper) {
        BlockPos area = new BlockPos(239_800, 80, 0);
        TestAreas.inEntityTickingArea(helper, area.offset(3, 2, 2), 12, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, area.getX() + 6.5, area.getY() + 1, area.getZ() + 2.5);
            TestPlayers.installModule(player, ModuleKind.TOOL, 0, new ItemStack(ModItems.MATTER_HARVESTER.get()));
            BlockPos depot = layout(level, area);
            BlockState state = AllBlocks.DEPOT.getDefaultState();
            helper.startSequence()
                    .thenExecute(() -> {
                        level.setBlock(depot, state, 3);
                        float withTool = state.getDestroyProgress(player, level, depot);
                        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(AllBlocks.SHAFT.get()));
                        float withShaft = state.getDestroyProgress(player, level, depot);
                        helper.assertTrue(!player.hasCorrectToolForDrops(state, level, depot), "a Shaft in the hand left the Harvester the right tool for a Depot");
                        helper.assertTrue(Drilling.breaksToNothing(player.getMainHandItem(), state), "the HUD's rule did not call a Depot lost under a Shaft");
                        helper.assertTrue(withShaft > 0f && withTool >= 3f * withShaft,
                                "with a Shaft in the hand the Depot should take at least three times as long: " + (1f / withTool) + " ticks with the tool, " + (1f / withShaft) + " with the Shaft");
                        helper.assertTrue(player.gameMode.destroyBlock(depot), "the Depot was not broken");
                    })
                    .thenIdle(100)
                    .thenExecute(() -> {
                        helper.assertTrue(drops(level, depot).isEmpty(), "a Depot broken with a Shaft in the hand should leave nothing, the world holds " + drops(level, depot));
                        helper.assertTrue(level.getBlockState(depot).isAir(), "the Depot is still there");
                        TestPlayers.remove(player);
                    })
                    .thenSucceed();
        });
    }

    /** One case of the busy-hand word: this block under this hand, whether the rule calls it lost, and whether it breaks at all. */
    private record Case(String what, BlockState state, ItemStack hand, boolean lost, boolean breaks) {}

    /**
     * The HUD's "this block would break to nothing" ({@code Drilling#breaksToNothing}, the owner's "Build it" on {@code t1126e-busy-hand-loss}) is
     * said of exactly the blocks that really come back as nothing on the server's break path, and of no other: a Depot or a stone under a Shaft,
     * not dirt (no tool wanted), not stone under a pickaxe (the right tool), not a Depot with the hand free (the Harvester takes it), and not
     * asteroid rock, which with a busy hand does not break at all.
     */
    @GameTest(template = "empty", timeoutTicks = 800)
    public static void theBusyHandWordNamesExactlyTheBlocksThatBreakToNothing(GameTestHelper helper) {
        BlockPos area = new BlockPos(240_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, area.offset(3, 2, 2), 12, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, area.getX() + 6.5, area.getY() + 1, area.getZ() + 2.5);
            TestPlayers.installModule(player, ModuleKind.TOOL, 0, new ItemStack(ModItems.MATTER_HARVESTER.get()));
            BlockPos spot = area.offset(1, 1, 2);
            ItemStack shaft = new ItemStack(AllBlocks.SHAFT.get());
            List<Case> cases = List.of(
                    new Case("a Depot under a Shaft", AllBlocks.DEPOT.getDefaultState(), shaft, true, true),
                    new Case("stone under a Shaft", Blocks.STONE.defaultBlockState(), shaft, true, true),
                    new Case("dirt under a Shaft", Blocks.DIRT.defaultBlockState(), shaft, false, true),
                    new Case("stone under a pickaxe", Blocks.STONE.defaultBlockState(), new ItemStack(Items.IRON_PICKAXE), false, true),
                    new Case("a Depot with the hand free", AllBlocks.DEPOT.getDefaultState(), ItemStack.EMPTY, false, true),
                    new Case("asteroid rock under a Shaft", ModBlocks.ASTEROID_SILICATE.get().defaultBlockState(), shaft, false, false));
            var sequence = helper.startSequence();
            for (Case c : cases) {
                sequence = sequence
                        .thenExecute(() -> {
                            level.setBlock(spot, c.state(), 3);
                            player.setItemInHand(InteractionHand.MAIN_HAND, c.hand().copy());
                            helper.assertTrue(Drilling.breaksToNothing(player.getMainHandItem(), c.state()) == c.lost(),
                                    c.what() + ": the rule says lost=" + !c.lost() + ", it should say " + c.lost());
                            helper.assertTrue(player.gameMode.destroyBlock(spot) == c.breaks(), c.what() + ": the break " + (c.breaks() ? "failed" : "went through"));
                        })
                        .thenIdle(5)
                        .thenExecute(() -> {
                            List<ItemEntity> found = drops(level, spot);
                            if (c.breaks()) {
                                helper.assertTrue(found.isEmpty() == c.lost(),
                                        c.what() + ": " + (c.lost() ? "should have left nothing, the world holds " + found : "should have dropped something, the world holds nothing"));
                            }
                            found.forEach(ItemEntity::discard);
                            level.setBlock(spot, Blocks.AIR.defaultBlockState(), 3);
                        });
            }
            sequence.thenExecute(() -> TestPlayers.remove(player)).thenSucceed();
        });
    }
}
