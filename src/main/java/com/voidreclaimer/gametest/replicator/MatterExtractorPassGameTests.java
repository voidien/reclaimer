package com.voidreclaimer.gametest.replicator;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.blackhole.VesselStanding;
import com.voidreclaimer.blackhole.BuiltinBlackHoles;
import com.voidreclaimer.blackhole.ExtractorAssembly;
import com.voidreclaimer.blackhole.ExtractorCasing;
import com.voidreclaimer.blackhole.ExtractorReading;
import com.voidreclaimer.blackhole.MatterExtractorBlock;
import com.voidreclaimer.blackhole.MatterExtractorBlockEntity;
import com.voidreclaimer.blackhole.MatterExtractors;
import com.voidreclaimer.compat.cc.MatterExtractorPeripheral;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModBlocks;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Matter Extractors' pass (black holes Phase 6): each extractor stood where a test needs it ({@link MatterExtractors#pass} with a
 * lookup of the test's own), so the rules are read without flying a vessel round a black hole: the share it earns by depth, standing,
 * power and the others on its black hole, the power it draws, and what stops it. The defaults of {@code blackHoles.extractor*} hold:
 * 200 FE a tick, orbit 2, held 1; a small black hole's yield is 4 rolls a minute, its bands 2 and 10 edge radii.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MatterExtractorPassGameTests {
    private static final ResourceLocation SMALL = BuiltinBlackHoles.SMALL.location();
    private static final double CLOSE = 1e-9;
    /** A second's power at 200 FE a tick. */
    private static final int SECOND = 4_000;

    private MatterExtractorPassGameTests() {}

    /** A formed extractor at {@code pos}, facing north, its casing in front of it. */
    public static MatterExtractorBlockEntity formed(ServerLevel level, BlockPos pos) {
        level.setBlock(pos, ModBlocks.MATTER_EXTRACTOR.get().defaultBlockState().setValue(MatterExtractorBlock.FACING, Direction.NORTH), 3);
        ExtractorCasing.casing(pos, Direction.NORTH).forEach(cell -> level.setBlock(cell, ModBlocks.PORTAL_FRAME.get().defaultBlockState(), 3));
        if (!(level.getBlockEntity(pos) instanceof MatterExtractorBlockEntity extractor) || ExtractorAssembly.form(extractor) != ExtractorAssembly.Result.FORMED) {
            throw new IllegalStateException("no formed Matter Extractor at " + pos);
        }
        return extractor;
    }

    /** Takes the extractors and their casings away, what they made with them: nothing drops or spills in the test world. */
    public static void clear(ServerLevel level, List<BlockPos> extractors) {
        for (BlockPos pos : extractors) {
            if (level.getBlockEntity(pos) instanceof MatterExtractorBlockEntity extractor) {
                extractor.clearContent();
            }
            ExtractorCasing.casing(pos, Direction.NORTH).forEach(cell -> level.setBlock(cell, Blocks.AIR.defaultBlockState(), 3));
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        }
    }

    public static MatterExtractors.Aboard standing(VesselStanding.Standing standing, ResourceLocation kind, double depth, long hole) {
        return new MatterExtractors.Aboard(UUID.randomUUID(), Optional.of(new VesselStanding(standing, kind, depth, hole)));
    }

    public static void pass(ServerLevel level, Map<BlockPos, MatterExtractors.Aboard> stands, MatterExtractorBlockEntity... extractors) {
        MatterExtractors.pass(level, List.of(extractors), (at, pos) -> stands.getOrDefault(pos, MatterExtractors.Aboard.NOTHING));
    }

    private static String said(MatterExtractorBlockEntity extractor) {
        return String.valueOf(extractor.reading());
    }

    /**
     * Held at the inner band's edge, alone and powered, an extractor earns its kind's whole yield and draws a second's power; six edge
     * radii out it earns ((10 - 6) / 8)^1.5 of it; with half a second's power, half.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aHeldMatterExtractorEarnsItsDepthsShareAndDrawsItsPower(GameTestHelper helper) {
        BlockPos pos = new BlockPos(464_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            try {
                MatterExtractorBlockEntity extractor = formed(level, pos);
                extractor.energy().receiveEnergy(100_000, false);
                long before = extractor.stored();
                pass(level, Map.of(pos, standing(VesselStanding.Standing.HELD, SMALL, 2.0, 1L)), extractor);
                ExtractorReading edge = extractor.reading();
                helper.assertTrue(edge.working() && Math.abs(edge.share() - 1.0) < CLOSE && edge.sharing() == 1
                        && Math.abs(edge.rollsPerMinute() - 4.0) < CLOSE, "held at the inner band's edge it read " + said(extractor));
                helper.assertTrue(before - extractor.stored() == SECOND, "it drew " + (before - extractor.stored()) + " FE, not a second's " + SECOND);
                pass(level, Map.of(pos, standing(VesselStanding.Standing.HELD, SMALL, 6.0, 1L)), extractor);
                helper.assertTrue(extractor.reading().working() && Math.abs(extractor.reading().share() - Math.pow(0.5, 1.5)) < CLOSE,
                        "held six edge radii out it read " + said(extractor));
                MatterExtractorBlockEntity half = formed(level, pos.east(5));
                half.energy().receiveEnergy(SECOND / 2, false);
                pass(level, Map.of(pos.east(5), standing(VesselStanding.Standing.HELD, SMALL, 2.0, 2L)), half);
                helper.assertTrue(half.reading().working() && Math.abs(half.reading().share() - 0.5) < CLOSE && half.stored() == 0,
                        "with half a second's power it read " + said(half) + " and kept " + half.stored() + " FE");
                helper.succeed();
            } finally {
                clear(level, List.of(pos, pos.east(5)));
            }
        });
    }

    /** In orbit at the inner band's edge an extractor earns twice what a held station does (blackHoles.extractorOrbitShare 2). */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void anOrbitEarnsAMatterExtractorTwiceAHeldStations(GameTestHelper helper) {
        BlockPos pos = new BlockPos(464_200, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            try {
                MatterExtractorBlockEntity extractor = formed(level, pos);
                extractor.energy().receiveEnergy(100_000, false);
                pass(level, Map.of(pos, standing(VesselStanding.Standing.ORBIT, SMALL, 2.0, 1L)), extractor);
                helper.assertTrue(extractor.reading().working() && Math.abs(extractor.reading().share() - 2.0) < CLOSE
                        && Math.abs(extractor.reading().rollsPerMinute() - 8.0) < CLOSE
                        && extractor.reading().standing() == VesselStanding.Standing.ORBIT, "in orbit at the inner band's edge it read " + said(extractor));
                helper.succeed();
            } finally {
                clear(level, List.of(pos));
            }
        });
    }

    /**
     * Each rule that stops an extractor is the reason it gives, in the order the pass looks, and none of them draws power: unformed, aboard
     * no vessel (also by the real lookup, in the open world), no black hole's pull, neither in orbit nor held, a kind with no yield, at or
     * outside the working band, and unpowered.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aMatterExtractorThatCannotWorkSaysWhyAndDrawsNothing(GameTestHelper helper) {
        BlockPos origin = new BlockPos(464_400, 80, 0);
        TestAreas.inLoadedArea(helper, origin, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            List<BlockPos> placed = new ArrayList<>();
            try {
                Map<BlockPos, MatterExtractors.Aboard> stands = new HashMap<>();
                List<MatterExtractorBlockEntity> all = new ArrayList<>();
                List<ExtractorReading.Why> expected = new ArrayList<>();
                List<MatterExtractors.Aboard> cases = List.of(
                        standing(VesselStanding.Standing.HELD, SMALL, 2.0, 1L), // unformed below
                        MatterExtractors.Aboard.NOTHING,
                        new MatterExtractors.Aboard(UUID.randomUUID(), Optional.empty()),
                        standing(VesselStanding.Standing.NONE, SMALL, 2.0, 1L),
                        standing(VesselStanding.Standing.HELD, VoidReclaimer.id("no_such_kind"), 2.0, 1L),
                        standing(VesselStanding.Standing.HELD, SMALL, 10.0, 1L),
                        standing(VesselStanding.Standing.ORBIT, SMALL, 12.0, 1L),
                        standing(VesselStanding.Standing.HELD, SMALL, 2.0, 1L)); // unpowered below
                List<ExtractorReading.Why> whys = List.of(ExtractorReading.Why.NOT_FORMED, ExtractorReading.Why.NO_VESSEL,
                        ExtractorReading.Why.NO_BLACK_HOLE, ExtractorReading.Why.NOT_IN_ORBIT_OR_HELD, ExtractorReading.Why.YIELDS_NOTHING,
                        ExtractorReading.Why.OUT_OF_BAND, ExtractorReading.Why.OUT_OF_BAND, ExtractorReading.Why.UNPOWERED);
                for (int i = 0; i < cases.size(); i++) {
                    BlockPos pos = origin.east(5 * i);
                    placed.add(pos);
                    MatterExtractorBlockEntity extractor = formed(level, pos);
                    if (i == 0) {
                        ExtractorAssembly.setDown(extractor);
                    }
                    if (i != cases.size() - 1) {
                        extractor.energy().receiveEnergy(100_000, false);
                    }
                    stands.put(pos, cases.get(i));
                    all.add(extractor);
                    expected.add(whys.get(i));
                }
                List<Long> before = all.stream().map(MatterExtractorBlockEntity::stored).toList();
                pass(level, stands, all.toArray(MatterExtractorBlockEntity[]::new));
                for (int i = 0; i < all.size(); i++) {
                    ExtractorReading reading = all.get(i).reading();
                    helper.assertTrue(reading.why() == expected.get(i) && reading.share() == 0.0 && reading.sharing() == 0,
                            "case " + i + " should stop as " + expected.get(i) + " but read " + reading);
                    helper.assertTrue(all.get(i).stored() == before.get(i), "case " + i + " (" + expected.get(i) + ") drew power");
                    // Its right-click line says the same reason, once it is formed.
                    if (i > 0 && all.get(i).formed()) {
                        Component line = MatterExtractorBlock.line(all.get(i));
                        String key = line.getContents() instanceof TranslatableContents contents ? contents.getKey() : "";
                        Object reason = line.getContents() instanceof TranslatableContents contents && contents.getArgs().length == 3 ? contents.getArgs()[2] : null;
                        String reasonKey = reason instanceof Component said && said.getContents() instanceof TranslatableContents contents ? contents.getKey() : "";
                        helper.assertTrue(key.endsWith(".reads_stopped") && reasonKey.endsWith(".why." + expected.get(i).name().toLowerCase(java.util.Locale.ROOT)),
                                "case " + i + "'s line is " + key + " for " + reasonKey);
                    }
                }
                MatterExtractorBlockEntity open = all.get(1);
                MatterExtractors.pass(level, List.of(open), MatterExtractors.REAL);
                helper.assertTrue(open.reading().why() == ExtractorReading.Why.NO_VESSEL, "in the open world the real lookup read " + said(open));
                helper.succeed();
            } finally {
                clear(level, placed);
            }
        });
    }

    /**
     * Two extractors working one black hole share its yield, half each; one on another black hole earns its whole share; an unpowered one
     * on the first does not count against the two (row n1130a-bh6-share).
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void twoMatterExtractorsOnOneBlackHoleShareItsYield(GameTestHelper helper) {
        BlockPos origin = new BlockPos(464_800, 80, 0);
        TestAreas.inLoadedArea(helper, origin, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            List<BlockPos> placed = List.of(origin, origin.east(5), origin.east(10), origin.east(15));
            try {
                List<MatterExtractorBlockEntity> all = new ArrayList<>();
                Map<BlockPos, MatterExtractors.Aboard> stands = new HashMap<>();
                for (int i = 0; i < placed.size(); i++) {
                    MatterExtractorBlockEntity extractor = formed(level, placed.get(i));
                    if (i != 3) {
                        extractor.energy().receiveEnergy(100_000, false);
                    }
                    stands.put(placed.get(i), standing(VesselStanding.Standing.HELD, SMALL, 2.0, i == 2 ? 8L : 7L));
                    all.add(extractor);
                }
                pass(level, stands, all.toArray(MatterExtractorBlockEntity[]::new));
                for (int i = 0; i < 2; i++) {
                    ExtractorReading reading = all.get(i).reading();
                    helper.assertTrue(reading.working() && Math.abs(reading.share() - 0.5) < CLOSE && reading.sharing() == 2,
                            "extractor " + i + " of two on one black hole read " + reading);
                }
                ExtractorReading alone = all.get(2).reading();
                helper.assertTrue(alone.working() && Math.abs(alone.share() - 1.0) < CLOSE && alone.sharing() == 1, "the one on another black hole read " + alone);
                helper.assertTrue(all.get(3).reading().why() == ExtractorReading.Why.UNPOWERED, "the unpowered one read " + said(all.get(3)));
                // What a CC computer reads of them.
                MatterExtractorPeripheral lua = new MatterExtractorPeripheral();
                helper.assertTrue("held".equals(lua.getStanding(all.get(0))) && Math.abs(lua.getShare(all.get(0)) - 0.5) < CLOSE
                        && Math.abs(lua.getRate(all.get(0)) - 2.0) < CLOSE && lua.getSharing(all.get(0)) == 2 && lua.getWhyNot(all.get(0)) == null,
                        "a CC computer reads the first as " + lua.getStanding(all.get(0)) + ", share " + lua.getShare(all.get(0)) + ", rate "
                                + lua.getRate(all.get(0)) + ", sharing " + lua.getSharing(all.get(0)) + ", stopped by " + lua.getWhyNot(all.get(0)));
                helper.assertTrue("held".equals(lua.getStanding(all.get(3))) && "unpowered".equals(lua.getWhyNot(all.get(3))),
                        "a CC computer reads the unpowered one as " + lua.getStanding(all.get(3)) + ", stopped by " + lua.getWhyNot(all.get(3)));
                helper.succeed();
            } finally {
                clear(level, placed);
            }
        });
    }

    /** A formed extractor's own tick puts it in its level's pass once a second: in the open world it is soon read as aboard no vessel. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aMatterExtractorsTickPutsItInThePass(GameTestHelper helper) {
        BlockPos pos = new BlockPos(465_400, 80, 0);
        TestAreas.inEntityTickingArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            MatterExtractorBlockEntity extractor = formed(level, pos);
            helper.assertTrue(extractor.reading() == ExtractorReading.NONE, "a new extractor has a reading already: " + said(extractor));
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(extractor.reading().why() == ExtractorReading.Why.NO_VESSEL, "never read: " + said(extractor)))
                    .thenExecute(() -> {
                        clear(level, List.of(pos));
                        helper.succeed();
                    });
        });
    }

    /**
     * It works only while loaded: an extractor whose block does not tick, as in a chunk that is not ticking, is never put in the pass, so
     * it is never read and earns nothing (its Replicator text says so: far from you, a lit Relay aboard keeps its vessel loaded).
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aMatterExtractorThatDoesNotTickIsNeverRead(GameTestHelper helper) {
        BlockPos pos = new BlockPos(465_400, 80, 400);
        TestAreas.inEntityTickingArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            MatterExtractorBlockEntity extractor = formed(level, pos);
            ((com.voidreclaimer.mixin.LevelChunkInvoker) level.getChunkAt(pos)).void_reclaimer$removeBlockEntityTicker(pos);
            helper.runAfterDelay(50, () -> {
                try {
                    helper.assertTrue(extractor.reading() == ExtractorReading.NONE, "an extractor that does not tick was read: " + said(extractor));
                    helper.succeed();
                } finally {
                    ((com.voidreclaimer.mixin.LevelChunkInvoker) level.getChunkAt(pos)).void_reclaimer$updateBlockEntityTicker(extractor);
                    clear(level, List.of(pos));
                }
            });
        });
    }
}
