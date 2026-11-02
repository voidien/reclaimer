package com.voidreclaimer.gametest;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.earth.EarthRestoration;
import com.voidreclaimer.earth.RuinedEarth;
import com.voidreclaimer.earth.SectorMap;
import com.voidreclaimer.earth.Sectors;
import com.voidreclaimer.link.RelayPower;
import com.voidreclaimer.monolith.MonolithBlock;
import com.voidreclaimer.monolith.MonolithBlockEntity;
import com.voidreclaimer.monolith.Monoliths;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.replicator.Replicator;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Data Monolith. The sector map is one value for the whole test world, so these tests run in a batch of their own and leave it as they found
 * it. Sectors in use here: 5, 6, 9, 10, 11, 12 and 13. The test pack replaces the shape with a small one of 9 blocks.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MonolithGameTests {
    private static final String BATCH = "monolith";
    private static final int HEALED = 5;
    private static final int RUINED = 6;
    private static final int Y = 220;

    private MonolithGameTests() {}

    private static ServerLevel earth(GameTestHelper helper) {
        return helper.getLevel().getServer().getLevel(RuinedEarth.DIMENSION);
    }

    /** A spot in {@code sector}, {@code east} blocks along it. */
    private static BlockPos spot(int sector, int east) {
        return new BlockPos(Sectors.minX(sector) + 64 + east, Y, Sectors.minZ(sector) + 64);
    }

    /** The two sectors loaded, the first healed and the second not, and the map and the blocks put back afterwards. */
    private static void onEarth(GameTestHelper helper, java.util.function.Consumer<ServerLevel> body) {
        ServerLevel earth = earth(helper);
        SpireGameTests.forceChunks(earth, spot(HEALED, 0), 2, true);
        SpireGameTests.forceChunks(earth, spot(RUINED, 0), 2, true);
        helper.runAfterDelay(5, () -> {
            SectorMap before = SectorMap.of(earth);
            EarthRestoration.set(earth, new SectorMap(1 << HEALED));
            try {
                earth.setBlock(spot(HEALED, 0), Blocks.AIR.defaultBlockState(), 3);
                earth.setBlock(spot(HEALED, 8), Blocks.AIR.defaultBlockState(), 3);
                earth.setBlock(spot(RUINED, 0), Blocks.AIR.defaultBlockState(), 3);
                body.accept(earth);
            } finally {
                earth.setBlock(spot(HEALED, 0), Blocks.AIR.defaultBlockState(), 3);
                earth.setBlock(spot(HEALED, 8), Blocks.AIR.defaultBlockState(), 3);
                EarthRestoration.set(earth, before);
                SpireGameTests.forceChunks(earth, spot(HEALED, 0), 2, false);
                SpireGameTests.forceChunks(earth, spot(RUINED, 0), 2, false);
            }
        });
    }

    /** Gives {@code player} {@code count} logs, whichever they are. */
    private static void holdLogs(ServerLevel level, ServerPlayer player, int count) {
        var data = Replicator.data(player);
        for (var milestone : level.registryAccess().registryOrThrow(VoidReclaimerRegistries.MILESTONE).registryKeySet().stream().limit(count).toList()) {
            data = data.withUnlocked(milestone);
        }
        Replicator.store(player, data);
    }

    private static void place(ServerLevel level, ServerPlayer player, BlockPos pos) {
        ItemStack stack = new ItemStack(ModItems.DATA_MONOLITH.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPlaceContext context = new BlockPlaceContext(level, player, InteractionHand.MAIN_HAND, stack, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
        ((BlockItem) stack.getItem()).place(context);
    }

    @GameTest(template = "empty", timeoutTicks = 200, batch = BATCH)
    public static void aMonolithStandsOnHealedGroundOneToASector(GameTestHelper helper) {
        onEarth(helper, earth -> {
            ServerPlayer player = TestPlayers.survivalOnRuinedEarth(helper, spot(HEALED, 0).getX() + 0.5, Y + 2, spot(HEALED, 0).getZ() + 0.5);
            try {
                int logs = Config.MONOLITH_LOGS.get();
                Replicator.store(player, com.voidreclaimer.replicator.ReplicatorData.EMPTY);
                holdLogs(earth, player, logs - 1);
                place(earth, player, spot(HEALED, 0));
                helper.assertTrue(earth.getBlockState(spot(HEALED, 0)).isAir(), "it stood for a player a log short");
                holdLogs(earth, player, logs);
                int held = Replicator.data(player).unlocked().size();

                place(earth, player, spot(RUINED, 0));
                helper.assertTrue(earth.getBlockState(spot(RUINED, 0)).isAir(), "it stood on ruined ground");

                place(earth, player, spot(HEALED, 0));
                helper.assertTrue(earth.getBlockState(spot(HEALED, 0)).is(ModBlocks.DATA_MONOLITH.get()), "it would not stand on healed ground");
                helper.assertTrue(Monoliths.in(earth, HEALED).isPresent(), "the list did not hear of it");
                helper.assertTrue(Replicator.data(player).unlocked().size() == held, "the logs were used up");

                place(earth, player, spot(HEALED, 8));
                helper.assertTrue(earth.getBlockState(spot(HEALED, 8)).isAir(), "a second one stood in the sector");

                // Gone, it gives the sector back.
                earth.setBlock(spot(HEALED, 0), Blocks.AIR.defaultBlockState(), 3);
                helper.assertTrue(Monoliths.in(earth, HEALED).isEmpty(), "the list kept one that has gone");
                place(earth, player, spot(HEALED, 8));
                helper.assertTrue(earth.getBlockState(spot(HEALED, 8)).is(ModBlocks.DATA_MONOLITH.get()), "the sector stayed taken");
                helper.succeed();
            } finally {
                TestPlayers.remove(player);
            }
        });
    }

    /** Nowhere but Earth, though space has coordinates that fall inside a sector. */
    @GameTest(template = "empty", timeoutTicks = 200, batch = BATCH)
    public static void aMonolithStandsOnlyOnEarth(GameTestHelper helper) {
        BlockPos pos = spot(HEALED, 0);
        NaniteGameTests.inLoadedArea(helper, pos, 1, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            SectorMap before = SectorMap.of(earth(helper));
            EarthRestoration.set(earth(helper), new SectorMap(1 << HEALED));
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 3, pos.getZ() + 0.5);
            try {
                place(space, player, pos);
                helper.assertTrue(space.getBlockState(pos).isAir(), "it stood in deep space");
                helper.succeed();
            } finally {
                EarthRestoration.set(earth(helper), before);
                TestPlayers.remove(player);
            }
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300, batch = BATCH)
    public static void aMonolithRunsOnForgeEnergyAndGoesDark(GameTestHelper helper) {
        ServerLevel earth = earth(helper);
        BlockPos pos = spot(9, 0);
        SpireGameTests.forceChunks(earth, pos, 2, true);
        helper.runAfterDelay(5, () -> {
            earth.setBlock(pos, ModBlocks.DATA_MONOLITH.get().defaultBlockState(), 3);
            MonolithBlockEntity monolith = (MonolithBlockEntity) earth.getBlockEntity(pos);
            int perTick = Config.MONOLITH_FE_PER_TICK.get();
            Monoliths.shape(earth).cells().forEach(cell -> earth.setBlock(pos.offset(cell), ModBlocks.MONOLITH_STONE.get().defaultBlockState(), 3));
            var energy = earth.getCapability(Capabilities.EnergyStorage.BLOCK, pos, null);
            helper.assertTrue(energy != null, "no energy capability");
            helper.assertTrue(energy.extractEnergy(10, false) == 0, "energy came out");
            energy.receiveEnergy(perTick * (RelayPower.RESTART_TICKS + 3), false);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(earth.getBlockState(pos).getValue(MonolithBlock.LIT), "it stayed dark with power: " + monolith.storedEnergy()))
                    .thenWaitUntil(() -> helper.assertFalse(earth.getBlockState(pos).getValue(MonolithBlock.LIT), "it stayed lit with no power: " + monolith.storedEnergy()))
                    .thenExecute(() -> {
                        earth.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                        Monoliths.shape(earth).cells().forEach(cell -> earth.setBlock(pos.offset(cell), Blocks.AIR.defaultBlockState(), 3));
                        SpireGameTests.forceChunks(earth, pos, 2, false);
                    })
                    .thenSucceed();
        });
    }

    /** It stays a ghost, spending nothing, until every cell holds the shape's block. The shape is the test pack's, not the built-in one. */
    @GameTest(template = "empty", timeoutTicks = 300, batch = BATCH)
    public static void aMonolithRisesOnceItsShapeIsFilled(GameTestHelper helper) {
        ServerLevel earth = earth(helper);
        BlockPos pos = spot(11, 0);
        SpireGameTests.forceChunks(earth, pos, 3, true);
        helper.runAfterDelay(5, () -> {
            var cells = Monoliths.shape(earth).cells();
            helper.assertTrue(cells.size() == 9, "the test pack's shape did not load: " + cells.size() + " cells");
            cells.forEach(cell -> earth.setBlock(pos.offset(cell), Blocks.AIR.defaultBlockState(), 3));
            earth.setBlock(pos, ModBlocks.DATA_MONOLITH.get().defaultBlockState(), 3);
            MonolithBlockEntity monolith = (MonolithBlockEntity) earth.getBlockEntity(pos);
            monolith.energy().receiveEnergy(10_000, false);
            int stored = monolith.storedEnergy();
            int raised = java.util.Collections.frequency(TestEventListeners.MONOLITHS_RAISED, pos);
            cells.subList(1, cells.size()).forEach(cell -> earth.setBlock(pos.offset(cell), ModBlocks.MONOLITH_STONE.get().defaultBlockState(), 3));
            // The wrong block in the last cell doesn't count.
            earth.setBlock(pos.offset(cells.get(0)), Blocks.STONE.defaultBlockState(), 3);
            helper.runAfterDelay(30, () -> {
                helper.assertTrue(!monolith.raised(), "it rose with a cell unfilled");
                helper.assertTrue(monolith.storedEnergy() == stored, "a ghost spent energy");
                helper.assertTrue(Monoliths.left(earth, pos).size() == 1, "cells left: " + Monoliths.left(earth, pos));
                earth.setBlock(pos.offset(cells.get(0)), ModBlocks.MONOLITH_STONE.get().defaultBlockState(), 3);
                helper.startSequence()
                        .thenWaitUntil(() -> helper.assertTrue(monolith.raised(), "it did not rise with its shape full"))
                        .thenExecute(() -> {
                            int fired = java.util.Collections.frequency(TestEventListeners.MONOLITHS_RAISED, pos) - raised;
                            helper.assertTrue(fired == 1, "the event fired " + fired + " times");
                            helper.assertTrue(Monoliths.in(earth, 11).filter(entry -> entry.raised()).isPresent(), "the list did not hear it rose");
                            var saved = monolith.saveWithoutMetadata(earth.registryAccess());
                            MonolithBlockEntity loaded = new MonolithBlockEntity(pos, earth.getBlockState(pos));
                            loaded.loadWithComponents(saved, earth.registryAccess());
                            helper.assertTrue(loaded.raised(), "a save forgot it had risen");
                        })
                        .thenWaitUntil(() -> helper.assertTrue(monolith.storedEnergy() < stored, "a raised Monolith spent nothing"))
                        .thenExecute(() -> {
                            earth.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                            cells.forEach(cell -> earth.setBlock(pos.offset(cell), Blocks.AIR.defaultBlockState(), 3));
                            SpireGameTests.forceChunks(earth, pos, 3, false);
                        })
                        .thenSucceed();
            });
        });
    }

    /** The Monolith's block is buried in its base, so power and funnels reach it through any stone of the shape, and no stone beyond it. */
    @GameTest(template = "empty", timeoutTicks = 200, batch = BATCH)
    public static void anyStoneOfTheShapeStandsInForTheMonolith(GameTestHelper helper) {
        ServerLevel earth = earth(helper);
        BlockPos pos = spot(13, 0);
        SpireGameTests.forceChunks(earth, pos, 3, true);
        helper.runAfterDelay(5, () -> {
            earth.setBlock(pos, ModBlocks.DATA_MONOLITH.get().defaultBlockState(), 3);
            MonolithBlockEntity monolith = (MonolithBlockEntity) earth.getBlockEntity(pos);
            Monoliths.shape(earth).cells().forEach(cell -> earth.setBlock(pos.offset(cell), ModBlocks.MONOLITH_STONE.get().defaultBlockState(), 3));
            BlockPos stone = pos.offset(Monoliths.shape(earth).cells().get(3));
            BlockPos stray = pos.offset(5, 0, 0);
            earth.setBlock(stray, ModBlocks.MONOLITH_STONE.get().defaultBlockState(), 3);
            helper.assertTrue(Monoliths.at(earth, stone) == monolith, "a stone of the shape did not find its Monolith");
            helper.assertTrue(Monoliths.at(earth, stray) == null, "a stray stone found a Monolith");

            var energy = earth.getCapability(Capabilities.EnergyStorage.BLOCK, stone, null);
            helper.assertTrue(energy != null && energy.receiveEnergy(100, false) == 100 && monolith.storedEnergy() == 100, "power did not reach it through a stone");
            helper.assertTrue(earth.getCapability(Capabilities.EnergyStorage.BLOCK, stray, null) == null, "a stray stone took power");

            monolith.tributes().setStackInSlot(0, new ItemStack(Items.WHEAT, 3));
            var slots = earth.getCapability(Capabilities.ItemHandler.BLOCK, stone, null);
            helper.assertTrue(slots != null && slots.extractItem(0, 3, false).getCount() == 3, "a funnel could not reach it through a stone");

            earth.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            earth.setBlock(stray, Blocks.AIR.defaultBlockState(), 3);
            Monoliths.shape(earth).cells().forEach(cell -> earth.setBlock(pos.offset(cell), Blocks.AIR.defaultBlockState(), 3));
            SpireGameTests.forceChunks(earth, pos, 3, false);
            helper.succeed();
        });
    }

    /** A typo in a pack's shape must not read as air, or every empty cell would count as filled and a Monolith would rise for nothing. */
    @GameTest(template = "empty", batch = BATCH)
    public static void aShapeNamingNoBlockTakesMonolithStone(GameTestHelper helper) {
        var typo = new com.voidreclaimer.api.monolith.MonolithShape(VoidReclaimer.id("no_such_block"), java.util.List.of());
        helper.assertTrue(Monoliths.fill(typo) == ModBlocks.MONOLITH_STONE.get(), "an unknown block read as " + Monoliths.fill(typo));
        helper.succeed();
    }

    /** The screen's slots give up a tribute and refuse anything put in, and its numbers read the block. */
    @GameTest(template = "empty", timeoutTicks = 200, batch = BATCH)
    public static void theScreenTakesTributesAndShowsTrust(GameTestHelper helper) {
        ServerLevel earth = earth(helper);
        BlockPos pos = spot(12, 0);
        SpireGameTests.forceChunks(earth, pos, 3, true);
        helper.runAfterDelay(5, () -> {
            earth.setBlock(pos, ModBlocks.DATA_MONOLITH.get().defaultBlockState(), 3);
            MonolithBlockEntity monolith = (MonolithBlockEntity) earth.getBlockEntity(pos);
            Monoliths.shape(earth).cells().forEach(cell -> earth.setBlock(pos.offset(cell), ModBlocks.MONOLITH_STONE.get().defaultBlockState(), 3));
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(monolith.raised(), "it did not rise"))
                    .thenExecute(() -> {
                        ServerPlayer player = TestPlayers.survivalOnRuinedEarth(helper, pos.getX() + 3.5, pos.getY(), pos.getZ() + 0.5);
                        try {
                            monolith.tributes().setStackInSlot(0, new ItemStack(Items.WHEAT, 4));
                            monolith.energy().receiveEnergy(monolith.energyCapacity() / 2, false);
                            var menu = (com.voidreclaimer.monolith.MonolithMenu) monolith.createMenu(1, player.getInventory(), player);
                            helper.assertTrue(menu.value(com.voidreclaimer.monolith.MonolithMenu.TRUST) == monolith.trust(), "the screen's trust reads " + menu.value(com.voidreclaimer.monolith.MonolithMenu.TRUST));
                            helper.assertTrue(menu.value(com.voidreclaimer.monolith.MonolithMenu.POWER) == 50, "the screen's power reads " + menu.value(com.voidreclaimer.monolith.MonolithMenu.POWER));
                            int expected = com.voidreclaimer.monolith.Trust.houses(monolith.trust(), Config.MONOLITH_HOUSES_FEWEST.get(), Config.MONOLITH_HOUSES_MOST.get());
                            helper.assertTrue(menu.value(com.voidreclaimer.monolith.MonolithMenu.HOUSES_ALLOWED) == expected, "houses allowed reads " + menu.value(com.voidreclaimer.monolith.MonolithMenu.HOUSES_ALLOWED));
                            helper.assertFalse(menu.slots.get(1).mayPlace(new ItemStack(Items.STONE)), "a slot took an item");
                            ItemStack moved = menu.quickMoveStack(player, 0);
                            helper.assertTrue(moved.getCount() == 4 && monolith.tributes().getStackInSlot(0).isEmpty(), "shift-click left the tribute: " + monolith.tributes().getStackInSlot(0));
                            helper.assertTrue(player.getInventory().countItem(Items.WHEAT) == 4, "the wheat did not reach the player");
                            helper.assertTrue(menu.quickMoveStack(player, 20).isEmpty(), "a shift-click put something in");
                        } finally {
                            TestPlayers.remove(player);
                            earth.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                            Monoliths.shape(earth).cells().forEach(cell -> earth.setBlock(pos.offset(cell), Blocks.AIR.defaultBlockState(), 3));
                            SpireGameTests.forceChunks(earth, pos, 3, false);
                        }
                    })
                    .thenSucceed();
        });
    }

    /** A funnel can empty the slots and nothing can fill them, and they last through a save. */
    @GameTest(template = "empty", timeoutTicks = 200, batch = BATCH)
    public static void tributesComeOutAndNothingGoesIn(GameTestHelper helper) {
        ServerLevel earth = earth(helper);
        BlockPos pos = spot(10, 0);
        SpireGameTests.forceChunks(earth, pos, 2, true);
        helper.runAfterDelay(5, () -> {
            earth.setBlock(pos, ModBlocks.DATA_MONOLITH.get().defaultBlockState(), 3);
            MonolithBlockEntity monolith = (MonolithBlockEntity) earth.getBlockEntity(pos);
            monolith.tributes().setStackInSlot(0, new ItemStack(Items.WHEAT, 5));

            var saved = monolith.saveWithoutMetadata(earth.registryAccess());
            MonolithBlockEntity loaded = new MonolithBlockEntity(pos, earth.getBlockState(pos));
            loaded.loadWithComponents(saved, earth.registryAccess());
            helper.assertTrue(loaded.tributes().getStackInSlot(0).getCount() == 5, "the slots did not last a save");

            var slots = earth.getCapability(Capabilities.ItemHandler.BLOCK, pos, null);
            helper.assertTrue(slots != null && slots.getSlots() == MonolithBlockEntity.SLOTS, "no slots to empty");
            ItemStack left = slots.insertItem(1, new ItemStack(Items.STONE, 3), false);
            helper.assertTrue(left.getCount() == 3 && monolith.tributes().getStackInSlot(1).isEmpty(), "something went in");
            helper.assertTrue(slots.extractItem(0, 5, false).getCount() == 5, "a funnel could not take the tribute");
            earth.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            SpireGameTests.forceChunks(earth, pos, 2, false);
            helper.succeed();
        });
    }
}
