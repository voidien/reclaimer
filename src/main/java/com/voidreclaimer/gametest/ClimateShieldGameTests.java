package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.earth.ClimateShield;
import com.voidreclaimer.earth.EarthRestoration;
import com.voidreclaimer.earth.RuinedEarth;
import com.voidreclaimer.earth.SectorMap;
import com.voidreclaimer.earth.Sectors;
import com.voidreclaimer.monolith.MonolithList;
import com.voidreclaimer.monolith.Monoliths;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.shield.PylonBlockEntity;
import com.voidreclaimer.shield.Pylons;
import com.voidreclaimer.replicator.Milestones;
import com.voidreclaimer.replicator.Replicator;
import com.voidreclaimer.weather.SpaceWeatherTicker;
import com.voidreclaimer.weather.WeatherState;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Climate Shield, in a batch of its own: the sector map, the weather and the Shield are one value each for the whole test world. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ClimateShieldGameTests {
    private static final String BATCH = "climate_shield";
    private static final BlockPos NOWHERE = new BlockPos(100, 300, 100);

    private ClimateShieldGameTests() {}

    private static void place(ServerLevel level, ServerPlayer player, BlockPos pos) {
        ItemStack stack = new ItemStack(ModItems.SHIELD_PYLON.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        ((BlockItem) stack.getItem()).place(new BlockPlaceContext(level, player, InteractionHand.MAIN_HAND, stack, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false)));
    }

    private static BlockPos spot(int sector) {
        return new BlockPos(Sectors.minX(sector) + 64, 220, Sectors.minZ(sector) + 64);
    }

    /** A corner sector, one to each, and only once the planet is ready. */
    @GameTest(template = "empty", timeoutTicks = 200, batch = BATCH)
    public static void aPylonStandsInACornerOnceThePlanetIsReady(GameTestHelper helper) {
        ServerLevel earth = helper.getLevel().getServer().getLevel(RuinedEarth.DIMENSION);
        BlockPos corner = spot(0);
        BlockPos second = corner.east(8);
        BlockPos inner = spot(5);
        SpireGameTests.forceChunks(earth, corner, 16, true);
        SpireGameTests.forceChunks(earth, inner, 2, true);
        helper.runAfterDelay(5, () -> {
            SectorMap before = SectorMap.of(earth);
            MonolithList monoliths = Monoliths.of(earth);
            ServerPlayer player = TestPlayers.survivalOnRuinedEarth(helper, corner.getX() + 0.5, 222.0, corner.getZ() + 0.5);
            try {
                for (BlockPos pos : java.util.List.of(corner, second, inner)) {
                    earth.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                }
                EarthRestoration.set(earth, SectorMap.NONE);
                place(earth, player, corner);
                helper.assertTrue(earth.getBlockState(corner).isAir(), "it stood before the planet was ready");
                EarthRestoration.set(earth, new SectorMap((1 << Sectors.COUNT) - 1));
                earth.setData(ModAttachments.MONOLITHS, MonolithList.EMPTY.with(new MonolithList.Entry(NOWHERE, true, true)));
                place(earth, player, inner);
                helper.assertTrue(earth.getBlockState(inner).isAir(), "it stood away from a corner");
                place(earth, player, corner);
                helper.assertTrue(earth.getBlockState(corner).is(ModBlocks.SHIELD_PYLON.get()), "it would not stand in a corner");
                helper.assertTrue(Pylons.in(earth, 0).isPresent(), "the list did not hear of it");
                place(earth, player, second);
                helper.assertTrue(earth.getBlockState(second).isAir(), "a second stood in the corner");
                earth.setBlock(corner, Blocks.AIR.defaultBlockState(), 3);
                helper.assertTrue(Pylons.in(earth, 0).isEmpty(), "the list kept one that has gone");
                helper.succeed();
            } finally {
                earth.setBlock(corner, Blocks.AIR.defaultBlockState(), 3);
                earth.setData(ModAttachments.MONOLITHS, monoliths);
                EarthRestoration.set(earth, before);
                TestPlayers.remove(player);
                SpireGameTests.forceChunks(earth, corner, 16, false);
                SpireGameTests.forceChunks(earth, inner, 2, false);
            }
        });
    }

    /** It stays a ghost until its shape is full, the tunnels left open. The shape is the test pack's. */
    @GameTest(template = "empty", timeoutTicks = 200, batch = BATCH)
    public static void aPylonRisesOnceItsShapeIsFilled(GameTestHelper helper) {
        ServerLevel earth = helper.getLevel().getServer().getLevel(RuinedEarth.DIMENSION);
        BlockPos pos = spot(3);
        SpireGameTests.forceChunks(earth, pos, 3, true);
        helper.runAfterDelay(5, () -> {
            var shape = Monoliths.shape(earth, Pylons.SHAPE);
            var cells = shape.cells();
            helper.assertTrue(cells.size() == 7, "the test pack's shape did not load: " + cells.size() + " cells");
            helper.assertFalse(cells.contains(new BlockPos(1, 0, 0)), "a tunnel was filled in");
            cells.forEach(cell -> earth.setBlock(pos.offset(cell), Blocks.AIR.defaultBlockState(), 3));
            earth.setBlock(pos, ModBlocks.SHIELD_PYLON.get().defaultBlockState(), 3);
            PylonBlockEntity pylon = (PylonBlockEntity) earth.getBlockEntity(pos);
            cells.subList(1, cells.size()).forEach(cell -> earth.setBlock(pos.offset(cell), ModBlocks.PYLON_STONE.get().defaultBlockState(), 3));
            helper.runAfterDelay(25, () -> {
                helper.assertFalse(pylon.raised(), "it rose with a cell unfilled");
                earth.setBlock(pos.offset(cells.get(0)), ModBlocks.PYLON_STONE.get().defaultBlockState(), 3);
                helper.startSequence()
                        .thenWaitUntil(() -> helper.assertTrue(pylon.raised(), "it did not rise with its shape full"))
                        .thenExecute(() -> {
                            helper.assertTrue(Pylons.in(earth, 3).filter(MonolithList.Entry::raised).isPresent(), "the list did not hear it rose");
                            helper.assertTrue(Pylons.at(earth, pos.offset(cells.get(0))) == pylon, "a stone did not find its pylon");
                            helper.assertTrue(Pylons.at(earth, pos.offset(1, 0, 0)) == null, "a tunnel counted as part of it");
                            var saved = pylon.saveWithoutMetadata(earth.registryAccess());
                            PylonBlockEntity loaded = new PylonBlockEntity(pos, earth.getBlockState(pos));
                            loaded.loadWithComponents(saved, earth.registryAccess());
                            helper.assertTrue(loaded.raised(), "a save forgot it had risen");
                            earth.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                            cells.forEach(cell -> earth.setBlock(pos.offset(cell), Blocks.AIR.defaultBlockState(), 3));
                            SpireGameTests.forceChunks(earth, pos, 3, false);
                        })
                        .thenSucceed();
            });
        });
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void itStartsOnceThePlanetIsHealedAndAMonolithStands(GameTestHelper helper) {
        ServerLevel earth = helper.getLevel().getServer().getLevel(RuinedEarth.DIMENSION);
        SectorMap before = SectorMap.of(earth);
        MonolithList monoliths = Monoliths.of(earth);
        try {
            EarthRestoration.set(earth, new SectorMap((1 << Sectors.COUNT) - 2));
            earth.setData(ModAttachments.MONOLITHS, MonolithList.EMPTY.with(new MonolithList.Entry(NOWHERE, true, true)));
            helper.assertFalse(ClimateShield.canStart(earth), "it could start with a sector still ruined");
            EarthRestoration.set(earth, new SectorMap((1 << Sectors.COUNT) - 1));
            helper.assertTrue(ClimateShield.canStart(earth), "it could not start with the planet healed and a Monolith up");
            earth.setData(ModAttachments.MONOLITHS, MonolithList.EMPTY.with(new MonolithList.Entry(NOWHERE, false, false)));
            helper.assertFalse(ClimateShield.canStart(earth), "a ghost of a Monolith counted");
            helper.succeed();
        } finally {
            earth.setData(ModAttachments.MONOLITHS, monoliths);
            EarthRestoration.set(earth, before);
        }
    }

    /** Up, it ends the storm over Earth and keeps another from coming, and the milestone follows. */
    @GameTest(template = "empty", batch = BATCH)
    public static void raisingItEndsTheStormsAndOpensTheMilestone(GameTestHelper helper) {
        ServerLevel earth = helper.getLevel().getServer().getLevel(RuinedEarth.DIMENSION);
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 68_000.5, 80, 0.5);
        try {
            ClimateShield.lower(earth);
            earth.setData(ModAttachments.WEATHER, new WeatherState(Optional.of(VoidReclaimer.id("ion_storm")), 0, 100, 1f, -1));
            helper.assertTrue(SpaceWeatherTicker.signalLoss(earth) > 0.0, "the test's storm did nothing");
            Replicator.checkMilestones(player);
            helper.assertFalse(Replicator.data(player).isUnlocked(Milestones.CLIMATE_SHIELD), "reached with the Shield down");

            int events = TestEventListeners.SHIELDS_RAISED.get();
            helper.assertTrue(ClimateShield.raise(earth), "it did not go up");
            helper.assertTrue(ClimateShield.isUp(earth) && ClimateShield.isUp(earth.getServer()), "it does not read as up");
            helper.assertFalse(ClimateShield.raise(earth), "it went up twice");
            helper.assertTrue(TestEventListeners.SHIELDS_RAISED.get() == events + 1, "the event fired " + (TestEventListeners.SHIELDS_RAISED.get() - events) + " times");
            helper.assertTrue(SpaceWeatherTicker.of(earth).weather().isEmpty(), "the storm outlived the Shield");
            helper.assertFalse(ClimateShield.isUp(helper.getLevel()), "it went up over another level");

            // Past its gap, nothing can start: there is nothing left that may come.
            earth.setData(ModAttachments.WEATHER, new WeatherState(Optional.empty(), 0, 0, 0f, 0));
            SpaceWeatherTicker.second(earth);
            helper.assertTrue(SpaceWeatherTicker.of(earth).weather().isEmpty(), "weather came over the Shield");

            Replicator.checkMilestones(player);
            helper.assertTrue(Replicator.data(player).isUnlocked(Milestones.CLIMATE_SHIELD), "not reached with the Shield up");
            helper.succeed();
        } finally {
            ClimateShield.lower(earth);
            earth.setData(ModAttachments.WEATHER, WeatherState.NONE);
            TestPlayers.remove(player);
        }
    }
}
