package com.voidreclaimer.gametest.world;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.relic.BuiltinRelics;
import com.voidreclaimer.relic.RelicField;
import com.voidreclaimer.relic.RelicLockerBlockEntity;
import com.voidreclaimer.relic.Relics;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** A wreck's crawlspace (IDEA-008, row n1207c-crawlspaces): a Drone fits along it, a Mech does not, and the cache at its end holds loot. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CrawlspaceGameTests {
    private CrawlspaceGameTests() {}

    /** The design's other blocks: no lights (they follow the solid blocks) and no heavy parts (they keep out of the crawlspace). */
    private static java.util.Set<String> rest(List<Relics.Placed> placed) {
        java.util.Set<String> rest = new java.util.HashSet<>();
        for (Relics.Placed block : placed) {
            boolean light = block.state().is(ModBlocks.WRECK_NAV_LIGHT.get()) || block.state().is(ModBlocks.WRECK_EMERGENCY_LIGHT.get())
                    || block.state().is(ModBlocks.WRECK_SPARKS.get());
            if (!light && !block.state().is(ModBlocks.HEAVY_SALVAGE) && block.loot() == null) {
                rest.add(block.at() + " " + block.state());
            }
        }
        return rest;
    }

    /**
     * A crawlspace draws from a random of its own, so the rest of the wreck is the one it was without it: an ark with its crawlspace is the
     * ark with none, less the blocks the crawlspace took, for several seeds.
     */
    @GameTest(template = "empty")
    public static void aCrawlspaceLeavesTheRestOfTheWreckAsItWas(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        Relics.Entry roomed = Relics.designs(server.registryAccess()).stream().filter(entry -> entry.id().equals(VoidReclaimer.id("ark"))).findFirst().orElseThrow();
        // Without its locked room, which keeps out of the crawlspace's way and so lies elsewhere without one (LockedRoomGameTests).
        Relics.Entry ark = new Relics.Entry(roomed.id(), roomed.design().withLockedRoom(java.util.Optional.empty()));
        Relics.Entry none = new Relics.Entry(ark.id(), ark.design().withCrawlspace(java.util.Optional.empty()));
        for (long seed = 1; seed <= 5; seed++) {
            RelicField.Spot spot = new RelicField.Spot(0, 0, new BlockPos(500, 200, 500), seed * 104_729L, (int) seed);
            List<Relics.Placed> with = Relics.build(server, spot, ark);
            java.util.Set<String> without = rest(Relics.build(server, spot, none));
            java.util.Set<String> kept = rest(with);
            helper.assertTrue(without.containsAll(kept), "the crawlspace moved a block of the ark of seed " + seed);
            // Its hole, its shaft, its tunnel and the cache's spot, or nothing when the wreck had no room for one.
            long cut = with.stream().anyMatch(block -> block.loot() != null) ? 2 + 5 + 1 : 0;
            long gone = without.size() - kept.size();
            helper.assertTrue(gone == cut, "the crawlspace of seed " + seed + " took " + gone + " blocks, not " + cut);
        }
        helper.succeed();
    }

    /**
     * {@code relic build} names where a wreck's caches, its locked room's door and its heavy parts stand (relic-build-says-where): the one
     * cache of each kind, the door's lower block, every heavy part, nothing else.
     */
    @GameTest(template = "empty")
    public static void aBuiltWrecksLandmarksAreItsCachesDoorAndHeavyParts(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        Relics.Entry ark = Relics.designs(server.registryAccess()).stream().filter(entry -> entry.id().equals(VoidReclaimer.id("ark"))).findFirst().orElseThrow();
        List<Relics.Placed> placed = List.of();
        for (long seed = 424_242L; seed < 424_262L && placed.stream().filter(block -> block.loot() != null).count() < 2; seed++) {
            placed = Relics.build(server, new RelicField.Spot(0, 0, new BlockPos(215_200, 300, 6_000), seed, 0), ark);
        }
        List<Relics.Placed> marks = Relics.landmarks(ark, placed);
        long caches = marks.stream().filter(block -> BuiltinRelics.CACHE_LOOT.equals(block.loot())).count();
        List<String> names = marks.stream().map(block -> Relics.landmarkName(ark, block)).filter(java.util.Objects::nonNull).sorted().toList();
        long heavy = placed.stream().filter(block -> block.state().is(ModBlocks.HEAVY_SALVAGE)).count();
        helper.assertTrue(caches == 1, "the landmarks hold " + caches + " caches");
        helper.assertTrue(heavy > 0, "the ark has no heavy part");
        helper.assertTrue(names.equals(List.of("crawlspace cache", "locked room cache", "locked room door")), "the landmarks are named " + names);
        BlockPos door = marks.stream().filter(block -> "locked room door".equals(Relics.landmarkName(ark, block))).findFirst().orElseThrow().at();
        helper.assertTrue(placed.stream().anyMatch(block -> block.at().equals(door.above()) && block.state().is(ModBlocks.WRECK_DOOR.get())), "the door named is not its lower block");
        helper.assertTrue(marks.size() == heavy + 3, marks.size() + " landmarks for 2 caches, a door and " + heavy + " heavy parts");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aDroneCrawlsToTheCacheAndAMechDoesNot(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        Relics.Entry ark = Relics.designs(server.registryAccess()).stream().filter(entry -> entry.id().equals(VoidReclaimer.id("ark"))).findFirst().orElseThrow();
        // A wrecked ark has room for its crawlspace about six times in ten (the damage breaks the solid wreck round it): take the first
        // seed from a fixed one whose ark has one, so the test is the same every run.
        List<Relics.Placed> placed = List.of();
        List<Relics.Placed> caches = List.of();
        for (long seed = 424_242L; seed < 424_262L && caches.isEmpty(); seed++) {
            placed = Relics.build(server, new RelicField.Spot(0, 0, new BlockPos(215_200, 300, 6_000), seed, 0), ark);
            caches = placed.stream().filter(block -> BuiltinRelics.CACHE_LOOT.equals(block.loot())).toList();
        }
        helper.assertTrue(caches.size() == 1, "an ark of 20 seeds has " + caches.size() + " caches");
        List<Relics.Placed> wreck = placed;
        BlockPos cache = caches.get(0).at();
        TestAreas.inLoadedArea(helper, cache, 1, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            BlockPos.betweenClosed(cache.offset(-9, -9, -9), cache.offset(9, 9, 9)).forEach(at -> space.setBlock(at, Blocks.AIR.defaultBlockState(), 2));
            Relics.write(space, ark, wreck, at -> at.closerThan(cache, 9.0));
            // The tunnel's last step: the open block beside the cache with wreck over and under it.
            BlockPos step = null;
            for (Direction way : Direction.Plane.HORIZONTAL) {
                BlockPos at = cache.relative(way);
                if (space.getBlockState(at).isAir() && !space.getBlockState(at.above()).isAir() && !space.getBlockState(at.below()).isAir()) {
                    step = at;
                }
            }
            helper.assertTrue(step != null, "no tunnel reaches the cache at " + cache);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, step.getX() + 0.5, step.getY(), step.getZ() + 0.5);
            try {
                // Stored again so its scale applies, and the box follows it.
                Bodies.store(player, Bodies.starter());
                player.refreshDimensions();
                helper.assertTrue(Bodies.stats(player).size().equals(BuiltinBodies.DRONE_SIZE), "the body isn't a Drone");
                helper.assertTrue(space.noCollision(player, player.getBoundingBox()), "a Drone doesn't fit the crawlspace: " + player.getBoundingBox());
                Bodies.store(player, Bodies.preset(BuiltinBodies.MECH, true));
                player.refreshDimensions();
                helper.assertTrue(!space.noCollision(player, player.getBoundingBox()), "a Mech fits the crawlspace: " + player.getBoundingBox());
                helper.assertTrue(space.getBlockState(cache).is(ModBlocks.RELIC_LOCKER.get()), "the cache is " + space.getBlockState(cache));
                RelicLockerBlockEntity locker = (RelicLockerBlockEntity) space.getBlockEntity(cache);
                helper.assertTrue(BuiltinRelics.CACHE_LOOT.equals(locker.getLootTable()), "the cache's loot is " + locker.getLootTable());
                locker.unpackLootTable(player);
                helper.assertTrue(!locker.isEmpty(), "the cache rolled nothing");
                locker.clearContent();
                helper.succeed();
            } finally {
                TestPlayers.remove(player);
            }
        });
    }
}
