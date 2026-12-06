package com.voidreclaimer.gametest.earth;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.event.MonolithRaisedEvent;
import com.voidreclaimer.earth.EarthRestoration;
import com.voidreclaimer.earth.RuinedEarth;
import com.voidreclaimer.earth.SectorMap;
import com.voidreclaimer.earth.Sectors;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.cc.CCPeripheralGameTests;
import com.voidreclaimer.link.RelayPower;
import com.voidreclaimer.monolith.MonolithBlock;
import com.voidreclaimer.monolith.HouseSites;
import com.voidreclaimer.monolith.MonolithBlockEntity;
import com.voidreclaimer.api.monolith.HouseDesign;
import com.voidreclaimer.monolith.Monoliths;
import com.voidreclaimer.monolith.Village;
import com.voidreclaimer.monolith.VillageBuilder;
import com.voidreclaimer.monolith.Villagers;
import com.voidreclaimer.replicator.MilestoneCriteria;
import com.voidreclaimer.replicator.Milestones;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.replicator.Replicator;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModItems;
import java.util.List;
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
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Data Monolith. The sector map is one value for the whole test world, so these tests run in a batch of their own and leave it as they found
 * it. Sectors in use here: all but 8, and 4 twice, the far screen's test in a batch of its own. The test pack replaces the shape with a small one of 9 blocks.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MonolithGameTests {
    private static final String BATCH = "monolith";
    /** The far screen's test, in sector 4 as {@link #aListeningComputerHearsItsVillage} is: a batch of its own, so the two never run at once. */
    private static final String FAR_BATCH = "monolith_far";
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
        TestAreas.inLoadedArea(helper, pos, 1, () -> {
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

    /** When a Monolith rises, every player on the server gets its log, "Standing" (i068); looking at what a player has never reaches it. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aMonolithRisingGivesEveryPlayerItsLog(GameTestHelper helper) {
        ServerLevel earth = earth(helper);
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 269_000.5, 80, 0.5);
        try {
            boolean listed = Milestones.all(player.registryAccess()).stream()
                    .anyMatch(entry -> entry.key().equals(Milestones.MONOLITH_RISEN) && entry.milestone().criterion() instanceof MilestoneCriteria.Never);
            helper.assertTrue(listed, "the generated milestone is missing from the registry, or is not a never one");
            // A Monolith another test raised in this world gave it on joining (aPlayerWhoJoinsAfterAMonolithRoseGetsItsLog): start without it.
            Replicator.store(player, Replicator.data(player).withoutUnlocked(Milestones.MONOLITH_RISEN));
            Replicator.checkMilestones(player);
            helper.assertFalse(Replicator.data(player).isUnlocked(Milestones.MONOLITH_RISEN), "reached by looking, before any Monolith rose");
            NeoForge.EVENT_BUS.post(new MonolithRaisedEvent(earth, new BlockPos(0, 200, 0)));
            helper.assertTrue(Replicator.data(player).isUnlocked(Milestones.MONOLITH_RISEN), "a Monolith rose and the player did not get its log");
            Replicator.checkMilestones(player);
            helper.assertTrue(Replicator.data(player).isUnlocked(Milestones.MONOLITH_RISEN), "a check took it away");
        } finally {
            TestPlayers.remove(player);
        }
        helper.succeed();
    }

    /**
     * A player who joins a world where a Monolith has risen gets its log too (i068): one offline when it rose, or a world older than the log.
     * The raised Monolith is a row on Earth's list off the planet, in no sector, so no other test's sector sees it.
     */
    @GameTest(template = "empty", timeoutTicks = 100, batch = "monolith_standing_late")
    public static void aPlayerWhoJoinsAfterAMonolithRoseGetsItsLog(GameTestHelper helper) {
        ServerLevel earth = earth(helper);
        BlockPos far = new BlockPos(9_000_000, 200, 9_000_000);
        Monoliths.note(earth, new com.voidreclaimer.monolith.MonolithList.Entry(far, true, true));
        ServerPlayer player = null;
        try {
            player = TestPlayers.survivalInDeepSpace(helper, 269_200.5, 80, 0.5);
            helper.assertTrue(Replicator.data(player).isUnlocked(Milestones.MONOLITH_RISEN), "a player who joined after a Monolith rose did not get its log");
        } finally {
            Monoliths.forget(earth, far);
            if (player != null) {
                TestPlayers.remove(player);
            }
        }
        helper.succeed();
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

    /** A test body on a raised Monolith. It calls {@code done} when its checks are over, which clears the Monolith away and passes the test. */
    @FunctionalInterface
    private interface VillageTest {
        void run(ServerLevel earth, MonolithBlockEntity monolith, Runnable done);
    }

    /**
     * A raised Monolith, dark so that only this test moves its village on, with the planet's chunks round it held. The helper never passes the
     * test when the body returns, so a body that waits (a sequence, a delay) cannot pass before its checks have run (i015); a body that never
     * calls {@code done} times out.
     */
    private static void villageAt(GameTestHelper helper, int sector, VillageTest test) {
        villageAt(helper, sector, (earth, monolith) -> {}, test);
    }

    /** As above, with {@code placed} run once the Monolith's block stands, before its shape is filled and it rises. */
    private static void villageAt(GameTestHelper helper, int sector, java.util.function.BiConsumer<ServerLevel, MonolithBlockEntity> placed,
            VillageTest test) {
        ServerLevel earth = earth(helper);
        BlockPos above = spot(sector, 0);
        SpireGameTests.forceChunks(earth, above, 64, true);
        helper.runAfterDelay(20, () -> {
            // On the ground, as one stands in play: a village is counted within reach of its Monolith.
            BlockPos pos = above.atY(earth.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, above.getX(), above.getZ()));
            earth.setBlock(pos, ModBlocks.DATA_MONOLITH.get().defaultBlockState(), 3);
            MonolithBlockEntity monolith = (MonolithBlockEntity) earth.getBlockEntity(pos);
            placed.accept(earth, monolith);
            Monoliths.shape(earth).cells().forEach(cell -> earth.setBlock(pos.offset(cell), ModBlocks.MONOLITH_STONE.get().defaultBlockState(), 3));
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(monolith.raised(), "it did not rise"))
                    // Villagers only count where entities tick, which takes a held chunk's neighbours a little longer.
                    .thenWaitUntil(() -> helper.assertTrue(earth.isPositionEntityTicking(pos.offset(44, 0, 44)) && earth.isPositionEntityTicking(pos.offset(-44, 0, -44))
                            && earth.isPositionEntityTicking(pos.offset(44, 0, -44)) && earth.isPositionEntityTicking(pos.offset(-44, 0, 44)), "the chunks round it aren't ticking"))
                    .thenExecute(() -> test.run(earth, monolith, () -> {
                        earth.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                        Monoliths.shape(earth).cells().forEach(cell -> earth.setBlock(pos.offset(cell), Blocks.AIR.defaultBlockState(), 3));
                        SpireGameTests.forceChunks(earth, above, 64, false);
                        helper.succeed();
                    }));
        });
    }

    private static void clearHouse(ServerLevel earth, Village.House house, HouseDesign design) {
        design.cells().forEach(cell -> earth.setBlock(house.corner().offset(cell.at()), Blocks.AIR.defaultBlockState(), 2));
    }

    private static HouseDesign designOf(ServerLevel earth, Village.House house) {
        return earth.registryAccess().registryOrThrow(com.voidreclaimer.api.VoidReclaimerRegistries.HOUSE_DESIGN).get(house.design());
    }

    /** Nobody near: a house goes up at once, the next waits its turn, and the village stops at what trust allows. */
    @GameTest(template = "empty", timeoutTicks = 400, batch = BATCH)
    public static void withNobodyNearAHouseGoesUpAtOnce(GameTestHelper helper) {
        villageAt(helper, 0, (earth, monolith, done) -> {
            long now = earth.getGameTime();
            monolith.setVillage(monolith.village().nextAt(now));
            VillageBuilder.tick(earth, monolith, now);
            helper.assertTrue(monolith.village().houses().size() == 1, "no house was begun: " + monolith.village());
            VillageBuilder.tick(earth, monolith, now);
            Village.House house = monolith.village().houses().get(0);
            HouseDesign design = designOf(earth, house);
            helper.assertTrue(house.finished(), "with nobody near it did not go up at once: " + house);
            helper.assertTrue(design.cells().stream().allMatch(cell -> earth.getBlockState(house.corner().offset(cell.at())).is(cell.state().getBlock())), "the house isn't what its design says");
            helper.assertTrue(TestEventListeners.HOUSES_BUILT.contains(house.corner()), "no event for the house");

            VillageBuilder.tick(earth, monolith, now);
            helper.assertTrue(monolith.village().houses().size() == 1, "a second house began before its turn");

            int allowed = monolith.housesAllowed();
            long later = now;
            for (int i = 0; i < allowed * 3; i++) {
                later += Config.MONOLITH_HOUSE_GAP_TICKS.get();
                VillageBuilder.tick(earth, monolith, later);
                VillageBuilder.tick(earth, monolith, later);
            }
            helper.assertTrue(monolith.village().houses().size() == allowed, "houses " + monolith.village().houses().size() + " at trust " + monolith.trust() + ", allowed " + allowed);
            var saved = monolith.saveWithoutMetadata(earth.registryAccess());
            MonolithBlockEntity loaded = new MonolithBlockEntity(monolith.getBlockPos(), monolith.getBlockState());
            loaded.loadWithComponents(saved, earth.registryAccess());
            helper.assertTrue(loaded.village().equals(monolith.village()), "a save lost the village");
            monolith.village().houses().forEach(built -> clearHouse(earth, built, designOf(earth, built)));
            done.run();
        });
    }

    /** Someone near: a block at a time, so it can be watched. Lost blocks send it back to building, and only those are set. */
    @GameTest(template = "empty", timeoutTicks = 400, batch = BATCH)
    public static void withSomeoneNearAHouseGoesUpABlockAtATimeAndIsRepaired(GameTestHelper helper) {
        villageAt(helper, 15, (earth, monolith, done) -> {
            BlockPos pos = monolith.getBlockPos();
            ServerPlayer player = TestPlayers.survivalOnRuinedEarth(helper, pos.getX() + 0.5, 80.0, pos.getZ() + 0.5);
            try {
                long now = earth.getGameTime();
                monolith.setVillage(monolith.village().nextAt(now));
                VillageBuilder.tick(earth, monolith, now);
                VillageBuilder.tick(earth, monolith, now);
                VillageBuilder.tick(earth, monolith, now);
                Village.House house = monolith.village().houses().get(0);
                HouseDesign design = designOf(earth, house);
                helper.assertTrue(!house.finished() && house.placed() < design.cells().size(), "it went up with someone watching: " + house);
                for (int i = 0; i < design.cells().size() + 2 && !monolith.village().houses().get(0).finished(); i++) {
                    VillageBuilder.tick(earth, monolith, now);
                }
                helper.assertTrue(monolith.village().houses().get(0).finished(), "it never finished: " + monolith.village());

                var wall = design.cells().stream().filter(cell -> !cell.state().isAir()).findFirst().orElseThrow();
                earth.setBlock(monolith.village().houses().get(0).corner().offset(wall.at()), Blocks.AIR.defaultBlockState(), 2);
                VillageBuilder.tick(earth, monolith, now);
                helper.assertTrue(!monolith.village().houses().get(0).finished(), "a lost block went unnoticed");
                for (int i = 0; i < design.cells().size() + 2 && !monolith.village().houses().get(0).finished(); i++) {
                    VillageBuilder.tick(earth, monolith, now);
                }
                helper.assertTrue(earth.getBlockState(monolith.village().houses().get(0).corner().offset(wall.at())).is(wall.state().getBlock()), "the lost block did not come back");
                clearHouse(earth, monolith.village().houses().get(0), design);
            } finally {
                TestPlayers.remove(player);
            }
            done.run();
        });
    }

    /**
     * What a player puts down near a Monolith stays: a house goes where nothing is in the way, a chest put into a finished house's
     * wall isn't counted as damage, and a house being mended builds round it.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = BATCH)
    public static void villagersBuildRoundWhatAPlayerPutDown(GameTestHelper helper) {
        villageAt(helper, 10, (earth, monolith, done) -> {
            long now = earth.getGameTime();
            // A chest on the ground beside the middle of the first site, where any house would set its floor.
            BlockPos site = monolith.getBlockPos().offset(HouseSites.offset(0));
            int ground = earth.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, site.getX(), site.getZ());
            BlockPos inTheWay = new BlockPos(site.getX() + 1, ground, site.getZ());
            earth.setBlock(inTheWay, Blocks.AIR.defaultBlockState(), 3);
            earth.setBlock(inTheWay, Blocks.CHEST.defaultBlockState(), 3);
            monolith.setVillage(monolith.village().nextAt(now));
            VillageBuilder.tick(earth, monolith, now);
            VillageBuilder.tick(earth, monolith, now);
            Village.House house = monolith.village().houses().get(0);
            HouseDesign design = designOf(earth, house);
            helper.assertTrue(house.finished(), "the house never went up: " + house);
            helper.assertTrue(design.cells().stream().noneMatch(cell -> house.corner().offset(cell.at()).equals(inTheWay)),
                    "a house was begun over the chest at " + inTheWay.toShortString() + ", corner " + house.corner().toShortString());
            helper.assertTrue(earth.getBlockState(inTheWay).is(Blocks.CHEST), "the chest in the way is gone");

            // A chest in the finished house's wall: no damage, so the house stays finished.
            List<HouseDesign.Cell> walls = design.cells().stream().filter(cell -> !cell.state().isAir() && cell.at().getY() > 0).toList();
            BlockPos inWall = house.corner().offset(walls.get(0).at());
            earth.setBlock(inWall, Blocks.AIR.defaultBlockState(), 3);
            earth.setBlock(inWall, Blocks.CHEST.defaultBlockState(), 3);
            VillageBuilder.tick(earth, monolith, now);
            helper.assertTrue(monolith.village().houses().get(0).finished(), "a chest in the wall sent the house back to building");

            // A real hole beside it: mended, and the chest stays.
            BlockPos hole = house.corner().offset(walls.get(walls.size() - 1).at());
            earth.setBlock(hole, Blocks.AIR.defaultBlockState(), 3);
            VillageBuilder.tick(earth, monolith, now);
            helper.assertTrue(!monolith.village().houses().get(0).finished(), "the hole went unnoticed");
            for (int i = 0; i < design.cells().size() + 2 && !monolith.village().houses().get(0).finished(); i++) {
                VillageBuilder.tick(earth, monolith, now);
            }
            helper.assertTrue(monolith.village().houses().get(0).finished(), "the mending never finished");
            helper.assertTrue(earth.getBlockState(hole).is(walls.get(walls.size() - 1).state().getBlock()), "the hole wasn't mended");
            helper.assertTrue(earth.getBlockState(inWall).is(Blocks.CHEST), "the mending built over the chest in the wall");
            clearHouse(earth, house, design);
            earth.setBlock(inTheWay, Blocks.AIR.defaultBlockState(), 3);
            done.run();
        });
    }

    /** {@code #void_reclaimer:village_clears} is data: the GameTest pack adds hay bales, and villagers would dig them away. */
    @GameTest(template = "empty")
    public static void aDatapackSaysWhatVillagersDig(GameTestHelper helper) {
        helper.assertTrue(VillageBuilder.clears(Blocks.HAY_BLOCK.defaultBlockState()), "the pack's hay bale isn't ground to villagers");
        helper.assertTrue(VillageBuilder.clears(ModBlocks.ASHEN_SLAG.get().defaultBlockState()), "Earth's slag isn't ground to villagers");
        helper.assertTrue(VillageBuilder.clears(Blocks.SHORT_GRASS.defaultBlockState()), "grass is in a house's way");
        helper.assertTrue(!VillageBuilder.clears(Blocks.OAK_PLANKS.defaultBlockState()), "villagers would dig away planks");
        helper.assertTrue(!VillageBuilder.clears(Blocks.CHEST.defaultBlockState()), "villagers would dig away a chest");
        helper.succeed();
    }

    /** One to each finished house, at its door. One who dies isn't replaced until a day has gone by. */
    @GameTest(template = "empty", timeoutTicks = 400, batch = BATCH)
    public static void aVillagerComesToEachHouseAndAnotherForOneWhoDies(GameTestHelper helper) {
        villageAt(helper, 3, (earth, monolith, done) -> {
            long now = earth.getGameTime();
            monolith.setVillage(monolith.village().nextAt(now));
            VillageBuilder.tick(earth, monolith, now);
            VillageBuilder.tick(earth, monolith, now);
            Village.House house = monolith.village().houses().get(0);
            helper.assertTrue(house.finished(), "the house did not go up");

            Villagers.tick(earth, monolith, now, false);
            helper.assertTrue(Villagers.around(earth, monolith).isEmpty(), "someone came to a dark Monolith");
            Villagers.tick(earth, monolith, now, true);
            var here = Villagers.around(earth, monolith);
            helper.assertTrue(here.size() == 1, "villagers at one house: " + here.size());
            helper.assertTrue(here.get(0).blockPosition().distManhattan(house.corner().offset(designOf(earth, house).door())) <= 2, "she came nowhere near the door: " + here.get(0).blockPosition());
            helper.assertTrue(TestEventListeners.VILLAGERS_ARRIVED.contains(here.get(0).getUUID()), "no event for her");
            helper.assertTrue(here.get(0).getTags().contains(Villagers.ownerTag(monolith.getBlockPos())), "she doesn't carry her Monolith's tag: " + here.get(0).getTags());
            Villagers.tick(earth, monolith, now, true);
            helper.assertTrue(Villagers.around(earth, monolith).size() == 1, "a second came to the one house");

            here.get(0).discard();
            Villagers.tick(earth, monolith, now, true);
            helper.assertTrue(Villagers.around(earth, monolith).isEmpty(), "another came at once");
            long day = Config.MONOLITH_VILLAGER_RETURN_TICKS.get();
            Villagers.tick(earth, monolith, now + day - 1, true);
            helper.assertTrue(Villagers.around(earth, monolith).isEmpty(), "another came before the day was out");
            Villagers.tick(earth, monolith, now + day, true);
            helper.assertTrue(Villagers.around(earth, monolith).size() == 1, "nobody came after a day");
            Villagers.around(earth, monolith).forEach(net.minecraft.world.entity.Entity::discard);
            clearHouse(earth, house, designOf(earth, house));
            done.run();
        });
    }

    /**
     * Two villages within reach of each other count only their own survivors, so neither keeps the other from calling its own (the mod
     * review, 2026-11-06): a villager carries the spot of the Monolith that called it. One from before that, with no such tag, counts for
     * both, as it did. No Monolith block is needed: the count goes by the spot.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void twoVillagesNearEachOtherCountOnlyTheirOwn(GameTestHelper helper) {
        BlockPos first = new BlockPos(66_300, 80, 0);
        BlockPos second = first.east(40);
        TestAreas.inEntityTickingArea(helper, first, 2, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            var ours = survivor(space, first, Villagers.ownerTag(first));
            var theirs = survivor(space, first.east(2), Villagers.ownerTag(second));
            var older = survivor(space, first.south(2), null);
            try {
                java.util.Set<java.util.UUID> atFirst = ids(Villagers.around(space, first));
                java.util.Set<java.util.UUID> atSecond = ids(Villagers.around(space, second));
                helper.assertTrue(atFirst.contains(ours.getUUID()), "the first Monolith misses its own survivor");
                helper.assertFalse(atFirst.contains(theirs.getUUID()), "the first Monolith counts the second's survivor");
                helper.assertTrue(atSecond.contains(theirs.getUUID()), "the second Monolith misses its own survivor");
                helper.assertFalse(atSecond.contains(ours.getUUID()), "the second Monolith counts the first's survivor");
                helper.assertTrue(atFirst.contains(older.getUUID()) && atSecond.contains(older.getUUID()), "a survivor from before isn't counted by both");
                helper.succeed();
            } finally {
                ours.discard();
                theirs.discard();
                older.discard();
            }
        });
    }

    private static net.minecraft.world.entity.npc.Villager survivor(ServerLevel level, BlockPos at, @javax.annotation.Nullable String owner) {
        var villager = net.minecraft.world.entity.EntityType.VILLAGER.create(level);
        villager.addTag(Villagers.TAG);
        if (owner != null) {
            villager.addTag(owner);
        }
        villager.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        level.addFreshEntity(villager);
        return villager;
    }

    private static java.util.Set<java.util.UUID> ids(List<net.minecraft.world.entity.npc.Villager> villagers) {
        return villagers.stream().map(net.minecraft.world.entity.Entity::getUUID).collect(java.util.stream.Collectors.toSet());
    }

    /** Tributes are how they give, so a survivor won't trade. Any other villager still would. */
    @GameTest(template = "empty", timeoutTicks = 200, batch = BATCH)
    public static void aSurvivorDoesNotTrade(GameTestHelper helper) {
        ServerLevel earth = earth(helper);
        BlockPos pos = spot(14, 0);
        SpireGameTests.forceChunks(earth, pos, 2, true);
        helper.runAfterDelay(10, () -> {
            ServerPlayer player = TestPlayers.survivalOnRuinedEarth(helper, pos.getX() + 2.5, pos.getY(), pos.getZ() + 0.5);
            var survivor = net.minecraft.world.entity.EntityType.VILLAGER.create(earth);
            var stranger = net.minecraft.world.entity.EntityType.VILLAGER.create(earth);
            try {
                survivor.addTag(Villagers.TAG);
                survivor.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
                stranger.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 2.5);
                earth.addFreshEntity(survivor);
                earth.addFreshEntity(stranger);
                helper.assertTrue(interact(player, survivor).isCanceled(), "a survivor opened her trades");
                helper.assertFalse(interact(player, stranger).isCanceled(), "another villager was stopped from trading");
                helper.succeed();
            } finally {
                survivor.discard();
                stranger.discard();
                TestPlayers.remove(player);
                SpireGameTests.forceChunks(earth, pos, 2, false);
            }
        });
    }

    private static net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteract interact(ServerPlayer player, net.minecraft.world.entity.Entity target) {
        return net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteract(player, InteractionHand.MAIN_HAND, target));
    }

    /** Drizzle falls only past healed ground, and only on someone under the open sky. */
    @GameTest(template = "empty", timeoutTicks = 200, batch = BATCH)
    public static void drizzleKillsAWandererButNotAtHomeOrUnderARoof(GameTestHelper helper) {
        onEarth(helper, earth -> {
            BlockPos ruined = spot(RUINED, 4);
            BlockPos healed = spot(HEALED, 4);
            BlockPos roofed = spot(RUINED, 8);
            earth.setBlock(roofed.above(4), Blocks.STONE.defaultBlockState(), 3);
            var wanderer = net.minecraft.world.entity.EntityType.VILLAGER.create(earth);
            var home = net.minecraft.world.entity.EntityType.VILLAGER.create(earth);
            var sheltered = net.minecraft.world.entity.EntityType.VILLAGER.create(earth);
            try {
                wanderer.setPos(Vec3.atCenterOf(ruined));
                home.setPos(Vec3.atCenterOf(healed));
                sheltered.setPos(Vec3.atCenterOf(roofed));
                wanderer.setNoAi(true);
                home.setNoAi(true);
                sheltered.setNoAi(true);
                earth.addFreshEntity(wanderer);
                earth.addFreshEntity(home);
                earth.addFreshEntity(sheltered);
                float full = wanderer.getHealth();
                Villagers.weather(wanderer);
                Villagers.weather(home);
                Villagers.weather(sheltered);
                helper.assertTrue(wanderer.getHealth() < full, "the drizzle spared someone out on ruined ground");
                helper.assertTrue(home.getHealth() == full, "the drizzle fell on healed ground");
                helper.assertTrue(sheltered.getHealth() == full, "the drizzle came through a roof");
                helper.succeed();
            } finally {
                wanderer.discard();
                home.discard();
                sheltered.discard();
                earth.setBlock(roofed.above(4), Blocks.AIR.defaultBlockState(), 3);
            }
        });
    }

    /** There are no enemies: healed ground is plains, with monsters on its list, and none are called on Earth. Animals still are, and space is left alone. */
    @GameTest(template = "empty", batch = BATCH)
    public static void noMonstersComeToEarth(GameTestHelper helper) {
        ServerLevel earth = earth(helper);
        helper.assertTrue(spawns(earth, net.minecraft.world.entity.MobCategory.MONSTER).isCanceled(), "monsters can come to Earth");
        helper.assertFalse(spawns(earth, net.minecraft.world.entity.MobCategory.CREATURE).isCanceled(), "animals can't come to Earth");
        helper.assertFalse(spawns(helper.getLevel(), net.minecraft.world.entity.MobCategory.MONSTER).isCanceled(), "another level lost its monsters");
        helper.succeed();
    }

    private static net.neoforged.neoforge.event.level.LevelEvent.PotentialSpawns spawns(ServerLevel level, net.minecraft.world.entity.MobCategory category) {
        return net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.level.LevelEvent.PotentialSpawns(level, category, BlockPos.ZERO,
                net.minecraft.util.random.WeightedRandomList.create()));
    }

    /** Vanilla blows up a bed used where beds don't work. */
    @GameTest(template = "empty", timeoutTicks = 200, batch = BATCH)
    public static void aBedOnEarthIsLeftAlone(GameTestHelper helper) {
        ServerLevel earth = earth(helper);
        BlockPos pos = spot(14, 8);
        SpireGameTests.forceChunks(earth, pos, 2, true);
        helper.runAfterDelay(10, () -> {
            ServerPlayer player = TestPlayers.survivalOnRuinedEarth(helper, pos.getX() + 2.5, pos.getY(), pos.getZ() + 0.5);
            try {
                earth.setBlock(pos, Blocks.WHITE_BED.defaultBlockState(), 3);
                var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
                var event = net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock(player, InteractionHand.MAIN_HAND, pos, hit));
                helper.assertTrue(event.getUseBlock() == net.neoforged.neoforge.common.util.TriState.FALSE, "the bed could be used");
                helper.succeed();
            } finally {
                earth.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                TestPlayers.remove(player);
                SpireGameTests.forceChunks(earth, pos, 2, false);
            }
        });
    }

    /** The debug tool raises a ghost, powers it and hurries its village, and says so. */
    @GameTest(template = "empty", timeoutTicks = 200, batch = BATCH)
    public static void theVillageReadoutRaisesAndHurries(GameTestHelper helper) {
        ServerLevel earth = earth(helper);
        BlockPos pos = spot(7, 0);
        SpireGameTests.forceChunks(earth, pos, 3, true);
        helper.runAfterDelay(5, () -> {
            earth.setBlock(pos, ModBlocks.DATA_MONOLITH.get().defaultBlockState(), 3);
            MonolithBlockEntity monolith = com.voidreclaimer.debug.VillageReadout.monolith(earth, pos);
            helper.assertTrue(monolith != null, "the readout could not find it");
            helper.assertTrue(com.voidreclaimer.debug.VillageReadout.raise(earth, monolith) == Monoliths.shape(earth).cells().size(), "it did not fill the shape");
            helper.assertTrue(com.voidreclaimer.debug.VillageReadout.lines(earth, monolith).get(0).contains("blocks left"), "a ghost read as raised");
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(monolith.raised(), "it did not rise"))
                    .thenExecute(() -> {
                        com.voidreclaimer.debug.VillageReadout.power(monolith);
                        helper.assertTrue(monolith.storedEnergy() >= monolith.energyCapacity() - 100, "no power: " + monolith.storedEnergy());
                        com.voidreclaimer.debug.VillageReadout.hurry(earth, monolith);
                        helper.assertTrue(monolith.village().nextTributeAt() <= earth.getGameTime() && monolith.village().nextHouseAt() <= earth.getGameTime(), "nothing was hurried: " + monolith.village());
                        helper.assertTrue(com.voidreclaimer.debug.VillageReadout.lines(earth, monolith).get(0).contains("raised"), "it read as a ghost");
                        // `debug village trust`: it has stood long enough for the trust asked for, and asking for less takes nothing back.
                        int wanted = Math.min(com.voidreclaimer.monolith.Trust.MOST, monolith.trust() + 40);
                        helper.assertTrue(monolith.debugStandFor(wanted) && monolith.trust() >= wanted && monolith.trust() <= wanted + 1,
                                "trust " + monolith.trust() + " after asking for " + wanted);
                        helper.assertTrue(monolith.debugStandFor(0) && monolith.trust() < wanted, "asking for none left it at " + monolith.trust());
                    })
                    // Raised by the tool and powered, its readout (a holo-display's, the Control tab's) gives the raised lines, once its
                    // light is on (n1205f-idea-monolith-raise-debug).
                    .thenWaitUntil(() -> {
                        List<String> lines = com.voidreclaimer.control.BlockReadouts.lines(earth, pos);
                        helper.assertTrue(lines.size() == 7 && lines.get(1).startsWith("Online, using "), "a raised, powered Monolith reads " + lines);
                    })
                    .thenExecute(() -> {
                        List<String> lines = com.voidreclaimer.control.BlockReadouts.lines(earth, pos);
                        helper.assertTrue(lines.get(0).equals("DATA MONOLITH")
                                        && lines.get(2).equals("Energy " + monolith.storedEnergy() + " / " + monolith.energyCapacity() + " FE")
                                        && lines.get(3).startsWith("Trust: " + monolith.trust() + " of " + com.voidreclaimer.monolith.Trust.MOST + ", ")
                                        && lines.get(4).equals("Houses: " + monolith.village().finished() + " of " + monolith.housesAllowed())
                                        && lines.get(5).matches("1 villager|\\d+ villagers") && lines.get(6).startsWith("Archive: "),
                                "a raised Monolith's readout lines: " + lines);
                        earth.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                        Monoliths.shape(earth).cells().forEach(cell -> earth.setBlock(pos.offset(cell), Blocks.AIR.defaultBlockState(), 3));
                        SpireGameTests.forceChunks(earth, pos, 3, false);
                    })
                    .thenSucceed();
        });
    }

    /** A rock from the belt breaks a house, and the villagers put it back. */
    @GameTest(template = "empty", timeoutTicks = 500, batch = BATCH)
    public static void aRockFallsOnAHouseAndTheVillagersMendIt(GameTestHelper helper) {
        ServerLevel earth = earth(helper);
        BlockPos above = spot(2, 0);
        SpireGameTests.forceChunks(earth, above, 64, true);
        helper.runAfterDelay(20, () -> {
            BlockPos pos = above.atY(earth.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, above.getX(), above.getZ()));
            earth.setBlock(pos, ModBlocks.DATA_MONOLITH.get().defaultBlockState(), 3);
            MonolithBlockEntity monolith = (MonolithBlockEntity) earth.getBlockEntity(pos);
            Monoliths.shape(earth).cells().forEach(cell -> earth.setBlock(pos.offset(cell), ModBlocks.MONOLITH_STONE.get().defaultBlockState(), 3));
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(monolith.raised(), "it did not rise"))
                    .thenExecute(() -> {
                        long now = earth.getGameTime();
                        monolith.setVillage(monolith.village().nextAt(now));
                        VillageBuilder.tick(earth, monolith, now);
                        VillageBuilder.tick(earth, monolith, now);
                    })
                    .thenWaitUntil(() -> helper.assertTrue(com.voidreclaimer.monolith.VillageRocks.strike(earth, monolith), "no rock could fall"))
                    .thenWaitUntil(() -> {
                        Village.House house = monolith.village().houses().get(0);
                        helper.assertTrue(designOf(earth, house).cells().stream().anyMatch(cell -> !earth.getBlockState(house.corner().offset(cell.at())).is(cell.state().getBlock())), "the rock broke nothing");
                    })
                    .thenExecute(() -> {
                        long now = earth.getGameTime();
                        VillageBuilder.tick(earth, monolith, now + 100_000L);
                        helper.assertFalse(monolith.village().houses().get(0).finished(), "the damage went unseen");
                        VillageBuilder.tick(earth, monolith, now + 100_000L);
                        Village.House house = monolith.village().houses().get(0);
                        helper.assertTrue(house.finished(), "with nobody near it was not mended at once");
                        helper.assertTrue(designOf(earth, house).cells().stream().allMatch(cell -> earth.getBlockState(house.corner().offset(cell.at())).is(cell.state().getBlock())), "the house was not mended");
                        clearHouse(earth, house, designOf(earth, house));
                        earth.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                        Monoliths.shape(earth).cells().forEach(cell -> earth.setBlock(pos.offset(cell), Blocks.AIR.defaultBlockState(), 3));
                        SpireGameTests.forceChunks(earth, above, 64, false);
                    })
                    .thenSucceed();
        });
    }

    private static int held(MonolithBlockEntity monolith) {
        int items = 0;
        for (int slot = 0; slot < MonolithBlockEntity.SLOTS; slot++) {
            items += monolith.tributes().getStackInSlot(slot).getCount();
        }
        return items;
    }

    /** Once a day, and none before; a long absence is made up only so far, and a pack can stop one. */
    @GameTest(template = "empty", timeoutTicks = 400, batch = BATCH)
    public static void aVillageGivesOnceADay(GameTestHelper helper) {
        villageAt(helper, 1, (earth, monolith, done) -> {
            long now = earth.getGameTime();
            long day = Config.MONOLITH_TRIBUTE_TICKS.get();
            monolith.setVillage(monolith.village().nextAt(now).tributeAt(now + day));
            com.voidreclaimer.monolith.Tributes.tick(earth, monolith, now + day);
            helper.assertTrue(held(monolith) == 0, "a village with no house gave a tribute");

            VillageBuilder.tick(earth, monolith, now);
            VillageBuilder.tick(earth, monolith, now);
            Village.House house = monolith.village().houses().get(0);
            com.voidreclaimer.monolith.Tributes.tick(earth, monolith, now + day - 1);
            helper.assertTrue(held(monolith) == 0, "a tribute came early");
            com.voidreclaimer.monolith.Tributes.tick(earth, monolith, now + day);
            int first = held(monolith);
            helper.assertTrue(first > 0, "no tribute on the day");
            helper.assertTrue(monolith.village().nextTributeAt() == now + 2 * day, "the next one is due at " + monolith.village().nextTributeAt());
            com.voidreclaimer.monolith.Tributes.tick(earth, monolith, now + day);
            helper.assertTrue(held(monolith) == first, "two tributes came on one day");

            TestEventListeners.NO_TRIBUTES.add(monolith.getBlockPos());
            com.voidreclaimer.monolith.Tributes.tick(earth, monolith, now + 2 * day);
            TestEventListeners.NO_TRIBUTES.remove(monolith.getBlockPos());
            helper.assertTrue(held(monolith) == first, "a cancelled tribute came anyway");

            // Thirty days away: the next day's still falls on its day, and only a week of them is made up.
            com.voidreclaimer.monolith.Tributes.tick(earth, monolith, now + 33 * day);
            helper.assertTrue(monolith.village().nextTributeAt() == now + 34 * day, "the days lost their step: " + monolith.village().nextTributeAt());
            clearHouse(earth, house, designOf(earth, house));
            done.run();
        });
    }

    /**
     * CC events, PR 4: a computer listening to a Data Monolith hears it rise, a house finished, a survivor come and a tribute given, in
     * that order, and nothing for a tribute an addon stopped. Here with the village's rig; the other CC event tests are in
     * {@link CCPeripheralGameTests}.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = BATCH)
    public static void aListeningComputerHearsItsVillage(GameTestHelper helper) {
        var beside = new CCPeripheralGameTests.TestComputer("top");
        var silent = new CCPeripheralGameTests.TestComputer("right");
        villageAt(helper, 4, (earth, monolith) -> {
            CCPeripheralGameTests.Lookup lookup = CCPeripheralGameTests.Lookup.whole(earth, monolith.getBlockPos());
            try {
                helper.assertTrue(Boolean.TRUE.equals(lookup.call(beside, "listen")[0]) && Boolean.FALSE.equals(lookup.call(beside, "listen")[0]), "listen() answered wrongly");
            } catch (dan200.computercraft.api.lua.LuaException e) {
                helper.fail("Lua error: " + e.getMessage());
            }
        }, (earth, monolith, done) -> {
            java.util.function.Supplier<String> heard = () -> CCPeripheralGameTests.describe(beside);
            helper.assertTrue(beside.events.size() == 1 && beside.events.get(0).length == 2 && com.voidreclaimer.compat.cc.CCEventBridge.MONOLITH_RAISED.equals(beside.events.get(0)[0])
                    && "vr_monolith_raised".equals(beside.events.get(0)[0]) && "top".equals(beside.events.get(0)[1]), "after it rose the computer had " + heard.get());

            long now = earth.getGameTime();
            long day = Config.MONOLITH_TRIBUTE_TICKS.get();
            monolith.setVillage(monolith.village().nextAt(now).tributeAt(now + day));
            VillageBuilder.tick(earth, monolith, now);
            helper.assertTrue(beside.events.size() == 1, "a house only begun was told as built: " + heard.get());
            VillageBuilder.tick(earth, monolith, now);
            Village.House house = monolith.village().houses().get(0);
            helper.assertTrue(house.finished(), "the house did not go up");
            helper.assertTrue(beside.events.size() == 2, "after the house the computer had " + heard.get());
            Object[] built = beside.events.get(1);
            helper.assertTrue(built.length == 6 && "vr_house_built".equals(built[0]) && "top".equals(built[1]) && Integer.valueOf(house.corner().getX()).equals(built[2])
                    && Integer.valueOf(house.corner().getY()).equals(built[3]) && Integer.valueOf(house.corner().getZ()).equals(built[4])
                    && house.design().toString().equals(built[5]), "the house's event reads " + heard.get() + " for " + house);

            Villagers.tick(earth, monolith, now, true);
            helper.assertTrue(Villagers.around(earth, monolith).size() == 1, "nobody came");
            helper.assertTrue(beside.events.size() == 3 && beside.events.get(2).length == 2 && "vr_villager_arrived".equals(beside.events.get(2)[0])
                    && "top".equals(beside.events.get(2)[1]), "after she came the computer had " + heard.get());

            TestEventListeners.NO_TRIBUTES.add(monolith.getBlockPos());
            com.voidreclaimer.monolith.Tributes.tick(earth, monolith, now + day);
            TestEventListeners.NO_TRIBUTES.remove(monolith.getBlockPos());
            helper.assertTrue(held(monolith) == 0 && beside.events.size() == 3, "a tribute an addon stopped was told: " + heard.get());
            com.voidreclaimer.monolith.Tributes.tick(earth, monolith, now + 2 * day);
            int given = held(monolith);
            helper.assertTrue(given > 0, "no tribute on the day");
            helper.assertTrue(beside.events.size() == 4, "after the tribute the computer had " + heard.get());
            Object[] tribute = beside.events.get(3);
            int told = tribute.length == 4 && tribute[3] instanceof java.util.List<?> items
                    ? items.stream().mapToInt(item -> item instanceof java.util.Map<?, ?> map && map.get("name") instanceof String && map.get("count") instanceof Integer count ? count : -1_000).sum()
                    : -1;
            helper.assertTrue("vr_tribute".equals(tribute[0]) && "top".equals(tribute[1]) && Integer.valueOf(monolith.trust()).equals(tribute[2]) && told == given,
                    "the tribute's event reads " + heard.get() + " for " + given + " items at trust " + monolith.trust());
            helper.assertTrue(silent.events.isEmpty(), "a computer that never listened heard " + CCPeripheralGameTests.describe(silent));

            try {
                CCPeripheralGameTests.Lookup lookup = CCPeripheralGameTests.Lookup.whole(earth, monolith.getBlockPos());
                helper.assertTrue(Boolean.TRUE.equals(lookup.call(beside, "stopListening")[0]), "stopListening() did not answer true");
            } catch (dan200.computercraft.api.lua.LuaException e) {
                helper.fail("Lua error: " + e.getMessage());
            }
            helper.assertTrue(com.voidreclaimer.compat.cc.ListeningComputers.count(earth, monolith.getBlockPos()) == 0, "the list was not emptied");
            Villagers.around(earth, monolith).forEach(net.minecraft.world.entity.Entity::discard);
            for (int slot = 0; slot < monolith.tributes().getSlots(); slot++) {
                monolith.tributes().setStackInSlot(slot, ItemStack.EMPTY);
            }
            clearHouse(earth, house, designOf(earth, house));
            done.run();
        });
    }

    /** Void Alloy only from a village that trusts you, and a tribute grows with trust. The tables are the real ones. */
    @GameTest(template = "empty", timeoutTicks = 100, batch = BATCH)
    public static void trustSizesATributeAndOpensVoidAlloy(GameTestHelper helper) {
        ServerLevel earth = earth(helper);
        int wary = 0;
        int trusting = 0;
        int alloy = 0;
        for (int i = 0; i < 400; i++) {
            for (ItemStack stack : com.voidreclaimer.monolith.Tributes.roll(earth, 0)) {
                helper.assertFalse(stack.is(com.voidreclaimer.registry.ModMaterials.VOID_ALLOY.get()), "a wary village gave Void Alloy");
                wary += stack.getCount();
            }
            for (ItemStack stack : com.voidreclaimer.monolith.Tributes.roll(earth, com.voidreclaimer.monolith.Trust.MOST)) {
                if (stack.is(com.voidreclaimer.registry.ModMaterials.VOID_ALLOY.get())) {
                    alloy += stack.getCount();
                } else {
                    trusting += stack.getCount();
                }
            }
        }
        helper.assertTrue(alloy > 0 && alloy < 400, "Void Alloy should come slowly: " + alloy + " in 400 tributes");
        helper.assertTrue(trusting > wary * 2, "trust did not grow the tribute: " + wary + " wary, " + trusting + " trusting");
        helper.succeed();
    }

    /** What villages give can go straight into the Slurry a Spire drinks. */
    @GameTest(template = "empty", batch = BATCH)
    public static void tributesFeedTheSlurryRecipe(GameTestHelper helper) {
        var holder = helper.getLevel().getRecipeManager().byKey(VoidReclaimer.id("create/terraform/bio_nutrient_slurry_from_tributes"));
        helper.assertTrue(holder.isPresent(), "no Slurry recipe for tributes");
        helper.assertTrue(holder.get().value().getIngredients().size() == 2 && holder.get().value().getIngredients().get(0).test(new ItemStack(Items.WHEAT))
                && holder.get().value().getIngredients().get(1).test(new ItemStack(Items.CARROT)), "the recipe doesn't take farm goods: " + holder.get().value().getIngredients());
        helper.succeed();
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
                            // The status strip's ✓ or ■: the menu reads the block's lit state, dark and then lit.
                            helper.assertTrue(menu.value(com.voidreclaimer.monolith.MonolithMenu.LIT) == (monolith.isLit() ? 1 : 0), "the screen's lit reads " + menu.value(com.voidreclaimer.monolith.MonolithMenu.LIT));
                            earth.setBlock(pos, earth.getBlockState(pos).setValue(com.voidreclaimer.monolith.MonolithBlock.LIT, true), 3);
                            helper.assertTrue(menu.value(com.voidreclaimer.monolith.MonolithMenu.LIT) == 1, "a lit Monolith's screen reads dark");
                            int expected = com.voidreclaimer.monolith.Trust.scale(monolith.trust(), Config.MONOLITH_HOUSES_FEWEST.get(), Config.MONOLITH_HOUSES_MOST.get());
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

    /**
     * From afar (far machine screens 2d): a Monolith not raised yet refuses with what its right-click says; raised, it opens over a relay
     * with its tributes and archive and no body slots, the client's menu read from the same bytes; its numbers read the block; a click or
     * shift-click on a tribute moves nothing; and the screen closes when the block goes.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = FAR_BATCH)
    public static void aMonolithFromAfarShowsItsNumbersAndMovesNoItem(GameTestHelper helper) {
        ServerLevel earth = earth(helper);
        BlockPos pos = spot(4, 0);
        java.util.UUID relayRow = new java.util.UUID(4_064L, 1L);
        SpireGameTests.forceChunks(earth, pos, 3, true);
        helper.runAfterDelay(5, () -> {
            earth.setBlock(pos, ModBlocks.DATA_MONOLITH.get().defaultBlockState(), 3);
            MonolithBlockEntity monolith = (MonolithBlockEntity) earth.getBlockEntity(pos);
            // One lit relay halfway reaches the body and the Monolith: a row in a chunk that is not loaded is taken as it was noted.
            double r = com.voidreclaimer.link.Signal.relayRange(earth.getServer());
            net.minecraft.world.phys.Vec3 body = net.minecraft.world.phys.Vec3.atCenterOf(pos).add(0, 0, -0.6 * r);
            com.voidreclaimer.link.Relays.note(earth, new com.voidreclaimer.link.RelayList.Entry(relayRow, pos.offset(0, 0, 900_000),
                    body.add(0, 0, 0.3 * r), true, java.util.Optional.empty()));
            ServerPlayer player = TestPlayers.survivalOnRuinedEarth(helper, body.x, body.y, body.z);
            player.setData(com.voidreclaimer.registry.ModAttachments.FAR_SCREENS, com.voidreclaimer.link.FarScreens.NONE);
            net.minecraft.core.GlobalPos place = net.minecraft.core.GlobalPos.of(earth.dimension(), pos);
            Runnable cleanUp = () -> {
                TestPlayers.remove(player);
                earth.setData(com.voidreclaimer.registry.ModAttachments.RELAYS, com.voidreclaimer.link.Relays.of(earth).without(relayRow));
                for (int slot = 0; slot < MonolithBlockEntity.SLOTS; slot++) {
                    monolith.tributes().setStackInSlot(slot, ItemStack.EMPTY);
                }
                earth.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                Monoliths.shape(earth).cells().forEach(cell -> earth.setBlock(pos.offset(cell), Blocks.AIR.defaultBlockState(), 3));
                SpireGameTests.forceChunks(earth, pos, 3, false);
            };
            try {
                com.voidreclaimer.link.FarScreenPlaces.note(player, place);
                net.minecraft.network.chat.Component early = com.voidreclaimer.link.FarMenus.open(player, place);
                helper.assertTrue(early != null && early.getString().equals(monolith.readout().getString()) && !(player.containerMenu instanceof com.voidreclaimer.monolith.MonolithMenu),
                        "a Monolith not raised yet opened from afar, or said " + (early == null ? "nothing" : early.getString()) + " and not its readout");
            } catch (RuntimeException | AssertionError e) {
                cleanUp.run();
                throw e;
            }
            Monoliths.shape(earth).cells().forEach(cell -> earth.setBlock(pos.offset(cell), ModBlocks.MONOLITH_STONE.get().defaultBlockState(), 3));
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(monolith.raised(), "it did not rise"))
                    .thenExecute(() -> {
                        try {
                            monolith.tributes().setStackInSlot(0, new ItemStack(Items.WHEAT, 4));
                            monolith.energy().receiveEnergy(monolith.energyCapacity() / 2, false);
                            player.getInventory().clearContent();
                            net.minecraft.network.chat.Component refusal = com.voidreclaimer.link.FarMenus.open(player, place);
                            helper.assertTrue(refusal == null && player.containerMenu instanceof com.voidreclaimer.monolith.MonolithMenu,
                                    "the raised Monolith did not open from afar: " + (refusal == null ? "no menu" : refusal.getString()));
                            var menu = (com.voidreclaimer.monolith.MonolithMenu) player.containerMenu;
                            helper.assertTrue(menu.far() != null && menu.slots.size() == MonolithBlockEntity.SLOTS + 1,
                                    "the Monolith from afar has " + menu.slots.size() + " slots, not its " + MonolithBlockEntity.SLOTS + " tributes and archive alone");
                            var written = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), earth.registryAccess());
                            monolith.writeClientSideData(menu, written);
                            var client = new com.voidreclaimer.monolith.MonolithMenu(0, player.getInventory(), written);
                            helper.assertTrue(client.slots.size() == menu.slots.size() && written.readableBytes() == 0 && client.far() != null,
                                    "the client's menu has " + client.slots.size() + " slots against " + menu.slots.size() + ", " + written.readableBytes()
                                            + " bytes unread, far " + (client.far() != null));
                            helper.assertTrue(menu.value(com.voidreclaimer.monolith.MonolithMenu.TRUST) == monolith.trust()
                                    && menu.value(com.voidreclaimer.monolith.MonolithMenu.POWER) == 50, "the far screen's trust reads "
                                    + menu.value(com.voidreclaimer.monolith.MonolithMenu.TRUST) + " and power " + menu.value(com.voidreclaimer.monolith.MonolithMenu.POWER));

                            // A tribute shows and takes no click: not a pick-up, not a shift-click.
                            menu.clicked(0, 0, net.minecraft.world.inventory.ClickType.PICKUP, player);
                            menu.clicked(0, 0, net.minecraft.world.inventory.ClickType.QUICK_MOVE, player);
                            helper.assertTrue(menu.quickMoveStack(player, 0).isEmpty() && menu.getCarried().isEmpty() && player.getInventory().countItem(Items.WHEAT) == 0
                                    && monolith.tributes().getStackInSlot(0).getCount() == 4, "a click on a far tribute moved its wheat: carried " + menu.getCarried()
                                    + ", body " + player.getInventory().countItem(Items.WHEAT) + ", tribute " + monolith.tributes().getStackInSlot(0));

                            helper.assertTrue(menu.stillValid(player), "the Monolith's far screen closed at once");
                            monolith.tributes().setStackInSlot(0, ItemStack.EMPTY);
                            earth.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                            helper.assertTrue(!menu.stillValid(player), "the Monolith's far screen stayed open with the block gone");
                            player.closeContainer();
                        } finally {
                            cleanUp.run();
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
