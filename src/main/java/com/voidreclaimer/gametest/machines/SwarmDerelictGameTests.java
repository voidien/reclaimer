package com.voidreclaimer.gametest.machines;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.dyson.DerelictsWaiting;
import com.voidreclaimer.dyson.Dyson;
import com.voidreclaimer.dyson.DysonSphereData;
import com.voidreclaimer.dyson.SwarmDerelicts;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModMaterials;
import com.voidreclaimer.relic.BuiltinRelics;
import com.voidreclaimer.relic.RelicLockerBlockEntity;
import com.voidreclaimer.relic.Relics;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Derelict satellites (swarm-derelicts): worn satellites of the AI's own swarm drift down into deep space as small wrecks to salvage. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SwarmDerelictGameTests {
    private static final BlockPos SET_AT = new BlockPos(823_000, 100, 0);
    private static final BlockPos CLEAR_AT = new BlockPos(825_000, 100, 0);
    private static final BlockPos RESTART_ANCHOR = new BlockPos(824_000, 100, 0);
    private static final long RESTART_SEED = 1_234_567L;

    private SwarmDerelictGameTests() {}

    @AfterBatch(batch = "swarm_derelicts")
    public static void putTheShareBack(net.minecraft.server.level.ServerLevel level) {
        // The suite runs with none coming down (TestEventListeners), not with the config's default.
        Config.DYSON_DERELICT_SHARE.set(0.0);
        Config.DYSON_DERELICTS_PER_WEAR.set(1);
    }

    /**
     * A worn launch comes down as a derelict: with a share of 1 and at most one a wear, 5 worn satellites with nobody in deep space make
     * none, and 5 more with a player there make one, which waits near that player while its chunks are not loaded. Set where its chunks are loaded, it is the derelict satellite of
     * {@code #void_reclaimer:derelicts}, every block of it set; its
     * locker holds part of a payload's parts: a cell and a plate every time, now and then a frame, never a payload. No relic region
     * holds one. The sphere is put back in the same tick, so no other test sees it changed.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "swarm_derelicts")
    public static void aWornLaunchComesDownAsADerelictWithPartOfItsParts(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = TestPlayers.deepSpace(helper);
        space.setData(ModAttachments.SWARM_DERELICTS, DerelictsWaiting.NONE);
        Config.DYSON_DERELICT_SHARE.set(1.0);
        Config.DYSON_DERELICTS_PER_WEAR.set(1);
        DysonSphereData saved = DysonSphereData.of(server);
        ServerPlayer player;
        DerelictsWaiting.Waiting came;
        try {
            long life = Config.DYSON_SATELLITE_LIFE_TICKS.get();
            long firstAt = space.getGameTime();
            long secondAt = firstAt + 10 * DysonSphereData.MERGE_TICKS;
            Dyson.set(server, new DysonSphereData(0, 0, 0, 0).withLaunch(5, firstAt).withLaunch(5, secondAt));
            // With nobody in deep space, a worn launch brings none down.
            DysonSphereData alone = Dyson.wearOut(server, firstAt + life);
            helper.assertTrue(alone.worn() == 5 && space.players().isEmpty() && SwarmDerelicts.waiting(space).waiting().isEmpty(),
                    "with nobody in deep space a derelict came down: " + SwarmDerelicts.waiting(space) + ", " + alone);
            player = TestPlayers.survivalInDeepSpace(helper, 822_000.5, 100, 0.5);
            DysonSphereData worn = Dyson.wearOut(server, secondAt + life);
            helper.assertTrue(worn.worn() == 10, "the second launch did not wear out: " + worn);
        } finally {
            Dyson.set(server, saved);
        }
        List<DerelictsWaiting.Waiting> waiting = SwarmDerelicts.waiting(space).waiting();
        helper.assertTrue(waiting.size() == 1, "5 worn satellites at a share of 1 and one a wear came down as " + waiting.size() + " derelicts");
        came = waiting.getFirst();
        double across = Math.hypot(came.at().getX() - player.getX(), came.at().getZ() - player.getZ());
        helper.assertTrue(across >= SwarmDerelicts.NEAREST - 2 && across <= SwarmDerelicts.FARTHEST + 2
                && Math.abs(came.at().getY() - player.getY()) <= SwarmDerelicts.HEIGHT + 1, "it came down at " + came.at() + ", " + across + " across from its player");
        helper.assertTrue(Relics.designs(space).stream().noneMatch(entry -> entry.id().equals(VoidReclaimer.id("derelict_satellite"))),
                "a relic region could hold a derelict satellite");
        // Moved to a spot of the test's own, where its chunks are loaded: it comes down there the next time they are looked at.
        DerelictsWaiting.Waiting here = new DerelictsWaiting.Waiting(SET_AT, came.seed());
        space.setData(ModAttachments.SWARM_DERELICTS, DerelictsWaiting.NONE);
        TestAreas.inEntityTickingArea(helper, SET_AT, 15, () -> {
            SwarmDerelicts.Built built = SwarmDerelicts.build(space, here, Relics.derelicts(space));
            helper.assertTrue(built != null && built.entry().id().equals(VoidReclaimer.id("derelict_satellite")), "not built as the derelict satellite");
            BlockPos locker = built.blocks().stream().filter(block -> block.state().is(ModBlocks.RELIC_LOCKER.get())).map(Relics.Placed::at).findFirst().orElse(null);
            helper.assertTrue(locker != null, "the derelict has no locker");
            space.setData(ModAttachments.SWARM_DERELICTS, DerelictsWaiting.NONE.with(here));
            int set = SwarmDerelicts.setLoaded(space);
            helper.assertTrue(set == 1 && SwarmDerelicts.waiting(space).waiting().isEmpty(), "set " + set + ", still waiting " + SwarmDerelicts.waiting(space));
            List<Relics.Placed> unset = built.blocks().stream().filter(block -> !block.state().isAir()
                    && !space.getBlockState(block.at()).is(block.state().getBlock())).toList();
            helper.assertTrue(unset.isEmpty(), unset.size() + " of the derelict's blocks were not set, the first " + (unset.isEmpty() ? null : unset.getFirst()));
            helper.assertTrue(space.getBlockEntity(locker) instanceof RelicLockerBlockEntity box && BuiltinRelics.DERELICT_SATELLITE_LOOT.equals(box.getLootTable()),
                    "the locker does not hold the derelict's loot: " + space.getBlockEntity(locker));
            Map<Item, Integer> given = new HashMap<>();
            for (int seed = 0; seed < 40; seed++) {
                // Seeds far apart: a legacy random's first draws from seeds 0 to 39 are nearly alike, so a 25% chance never came up.
                for (ItemStack stack : server.reloadableRegistries().getLootTable(BuiltinRelics.DERELICT_SATELLITE_LOOT).getRandomItems(
                        new net.minecraft.world.level.storage.loot.LootParams.Builder(space)
                                .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN, net.minecraft.world.phys.Vec3.ZERO)
                                .create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.CHEST), seed * 0x9E3779B97F4A7C15L)) {
                    given.merge(stack.getItem(), stack.getCount(), Integer::sum);
                }
            }
            helper.assertTrue(given.getOrDefault(ModMaterials.HIGH_EFFICIENCY_SOLAR_CELL.get(), 0) == 40
                    && given.getOrDefault(ModMaterials.CARBON_COMPOSITE_PLATE.get(), 0) == 40
                    && given.getOrDefault(ModMaterials.ZERO_G_PRECISION_FRAME.get(), 0) > 0
                    && given.keySet().size() == 3, "40 derelicts gave " + given + ", not a cell and a plate each and now and then a frame");
            built.blocks().forEach(block -> space.setBlock(block.at(), Blocks.AIR.defaultBlockState(), 3));
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    /**
     * A derelict comes down only where its whole box and a margin round it are clear, so never into a build, a ship or a contraption: a
     * stone two blocks off its box, or an armor stand inside it, keeps it waiting (the other spots it tries lie in chunks not loaded), and
     * once they are gone it is set. A vessel in the box is refused by the same check as a jump's landing ({@code JumpClear.clear}).
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aDerelictWaitsWhileSomethingIsInItsBox(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, CLEAR_AT, 15, () -> {
            DerelictsWaiting.Waiting here = new DerelictsWaiting.Waiting(CLEAR_AT, 77L);
            SwarmDerelicts.Built built = SwarmDerelicts.build(space, here, Relics.derelicts(space));
            helper.assertTrue(built != null && !built.blocks().isEmpty(), "the derelict was not built");
            int maxX = built.blocks().stream().mapToInt(block -> block.at().getX()).max().orElseThrow();
            BlockPos locker = built.blocks().stream().filter(block -> block.state().is(ModBlocks.RELIC_LOCKER.get())).map(Relics.Placed::at).findFirst().orElseThrow();
            // Two blocks off, written out: the margin is what is tested, so the spot must not move with it.
            BlockPos inMargin = new BlockPos(maxX + 2, locker.getY(), locker.getZ());
            space.setBlock(inMargin, Blocks.STONE.defaultBlockState(), 3);
            DerelictsWaiting list = DerelictsWaiting.NONE.with(here);
            space.setData(ModAttachments.SWARM_DERELICTS, list);
            try {
                int set = SwarmDerelicts.setLoaded(space);
                helper.assertTrue(set == 0 && SwarmDerelicts.waiting(space).equals(list) && space.getBlockState(locker).isAir(),
                        "a stone in the margin did not keep it waiting: set " + set + ", " + space.getBlockState(locker));
                space.setBlock(inMargin, Blocks.AIR.defaultBlockState(), 3);
                net.minecraft.world.entity.decoration.ArmorStand stand = new net.minecraft.world.entity.decoration.ArmorStand(space,
                        locker.getX() + 0.5, locker.getY(), locker.getZ() + 0.5);
                space.addFreshEntity(stand);
                set = SwarmDerelicts.setLoaded(space);
                stand.discard();
                helper.assertTrue(set == 0 && SwarmDerelicts.waiting(space).equals(list) && space.getBlockState(locker).isAir(),
                        "an entity in its box did not keep it waiting: set " + set + ", " + space.getBlockState(locker));
                set = SwarmDerelicts.setLoaded(space);
                helper.assertTrue(set == 1 && SwarmDerelicts.waiting(space).waiting().isEmpty() && space.getBlockState(locker).is(ModBlocks.RELIC_LOCKER.get()),
                        "with its box clear it was not set: set " + set + ", " + space.getBlockState(locker));
            } finally {
                space.setData(ModAttachments.SWARM_DERELICTS, DerelictsWaiting.NONE);
                built.blocks().forEach(block -> space.setBlock(block.at(), Blocks.AIR.defaultBlockState(), 3));
            }
            helper.succeed();
        });
    }

    /**
     * A derelict that waits for its chunks is saved: it drifts down round a spot no chunk of which is loaded, and after a restart it still
     * waits there with its seed. The first half ends normally, so the server saves as it stops.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aWaitingDerelictOutlivesARestartBeforeRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        space.setData(ModAttachments.SWARM_DERELICTS, DerelictsWaiting.NONE);
        BlockPos at = SwarmDerelicts.driftDown(space, RESTART_ANCHOR, RESTART_SEED);
        helper.assertTrue(at != null && at.equals(expected(space)), "it came down at " + at + ", not " + expected(space));
        helper.assertTrue(SwarmDerelicts.waiting(space).waiting().equals(List.of(new DerelictsWaiting.Waiting(at, RESTART_SEED))),
                "it does not wait with its chunks unloaded: " + SwarmDerelicts.waiting(space));
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aWaitingDerelictOutlivesARestartAfterRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        DerelictsWaiting loaded = SwarmDerelicts.waiting(space);
        space.setData(ModAttachments.SWARM_DERELICTS, DerelictsWaiting.NONE);
        helper.assertTrue(loaded.waiting().equals(List.of(new DerelictsWaiting.Waiting(expected(space), RESTART_SEED))),
                "the waiting derelict did not come back as saved: " + loaded);
        helper.succeed();
    }

    private static BlockPos expected(ServerLevel space) {
        return SwarmDerelicts.spot(RESTART_ANCHOR, RandomSource.create(RESTART_SEED), space.getMinBuildHeight() + SwarmDerelicts.EDGE,
                space.getMaxBuildHeight() - SwarmDerelicts.EDGE);
    }
}
