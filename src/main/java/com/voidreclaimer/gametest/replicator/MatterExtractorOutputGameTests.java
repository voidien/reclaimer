package com.voidreclaimer.gametest.replicator;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.blackhole.VesselStanding;
import com.voidreclaimer.api.dust.DustSource;
import com.voidreclaimer.api.dust.DustSources;
import com.voidreclaimer.blackhole.BlackHoles;
import com.voidreclaimer.blackhole.ExtractorMilestone;
import com.voidreclaimer.blackhole.ExtractorReading;
import com.voidreclaimer.blackhole.MatterExtractorBlock;
import com.voidreclaimer.blackhole.MatterExtractorBlockEntity;
import com.voidreclaimer.dust.DustKinds;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.blackholes.BlackHoleKnownGameTests;
import com.voidreclaimer.replicator.Milestones;
import com.voidreclaimer.replicator.Replicator;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * What a working Matter Extractor makes (black holes Phase 6 PR 7): its kind's loot table rolled into its output, its dust into its own
 * store, both open to automation; full, it pauses until there is room; broken, it drops what it holds. The GameTest pack's two kinds:
 * {@code test_hole} (2 rolls a minute of 3 amethyst shards; 30 plasma and 15 metallic dust a minute) and {@code test_hole_rich} (1,200
 * rolls a minute of 64 cobblestone; 600,000 metallic a minute). The standing is handed to the pass, as in
 * {@link MatterExtractorPassGameTests}.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MatterExtractorOutputGameTests {
    private static final ResourceLocation TEST = ResourceLocation.fromNamespaceAndPath("void_reclaimer_test", "test_hole");
    private static final ResourceLocation RICH = ResourceLocation.fromNamespaceAndPath("void_reclaimer_test", "test_hole_rich");
    /** A kind whose dust the rich kind's pass leaves room for (its plasma). */
    private static final ResourceLocation PLAIN = ResourceLocation.fromNamespaceAndPath("void_reclaimer_test", "test_hole");
    private static final ResourceLocation PLASMA = ResourceLocation.fromNamespaceAndPath("void_reclaimer_test", "plasma");
    /** A second's power at 200 FE a tick. */
    private static final int SECOND = 4_000;

    private MatterExtractorOutputGameTests() {}

    /** One pass with a second's power, the extractor held at the inner band's edge of {@code kind}'s black hole {@code hole}, alone. */
    private static void passHeld(ServerLevel level, MatterExtractorBlockEntity extractor, ResourceLocation kind, long hole) {
        extractor.energy().receiveEnergy(SECOND, false);
        MatterExtractorPassGameTests.pass(level, Map.of(extractor.getBlockPos(), MatterExtractorPassGameTests.standing(VesselStanding.Standing.HELD, kind, 1.5, hole)),
                extractor);
    }

    private static int count(IItemHandler items, net.minecraft.world.item.Item item) {
        int count = 0;
        for (int slot = 0; slot < items.getSlots(); slot++) {
            ItemStack stack = items.getStackInSlot(slot);
            count += stack.is(item) ? stack.getCount() : 0;
        }
        return count;
    }

    private static int waiting(MatterExtractorBlockEntity extractor) {
        return extractor.waiting().stream().mapToInt(ItemStack::getCount).sum();
    }

    /** Takes everything out of {@code items}, as a pipe would; how many it took. */
    private static int empty(IItemHandler items) {
        int taken = 0;
        for (int slot = 0; slot < items.getSlots(); slot++) {
            taken += items.extractItem(slot, 64, false).getCount();
        }
        return taken;
    }

    /** The key of what its right-click line says stops it, or "" while it works. */
    private static String whyKey(MatterExtractorBlockEntity extractor) {
        Component line = MatterExtractorBlock.line(extractor);
        Object reason = line.getContents() instanceof TranslatableContents contents && contents.getArgs().length == 3 ? contents.getArgs()[2] : null;
        return reason instanceof Component said && said.getContents() instanceof TranslatableContents contents ? contents.getKey() : "";
    }

    /**
     * Held alone at the inner band's edge of a {@code test_hole}, a second at a time: each pass puts half a plasma and a quarter of a
     * metallic in its dust store and carries a thirtieth of a roll; the thirtieth pass rolls the table once, three amethyst shards in its
     * output. A pipe takes them from any side and can put nothing in; a Fabricator's lookup finds its dust and takes it. Its first pass gives
     * Drawn from the Dark to a player beside it and not to one far off and outside any black hole's pull.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aWorkingMatterExtractorRollsItsKindsLootIntoItsOutputAndItsDustIntoItsStore(GameTestHelper helper) {
        BlockPos pos = new BlockPos(465_600, 80, 2_000);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer online = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 4, pos.getZ() + 0.5);
            ServerPlayer far = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 4, pos.getZ() + 64.5);
            try {
                Vec3 farAt = far.position();
                BlackHoles.Hole nearestFar = BlackHoles.nearest(level, farAt, 1);
                helper.assertTrue(farAt.distanceTo(Vec3.atCenterOf(pos)) > ExtractorMilestone.NEAR
                        && (nearestFar == null || farAt.distanceTo(nearestFar.centre()) > nearestFar.reach()),
                        "the far player is near the extractor or within a black hole's pull, at " + farAt);
                MatterExtractorBlockEntity extractor = MatterExtractorPassGameTests.formed(level, pos);
                passHeld(level, extractor, TEST, 11L);
                // Drawn from the Dark (rows n1130a-bh6-milestone, n1130w-first-draw-who): a pass that draws anything gives it to a player
                // near the extractor, and not to one far off and outside its black hole's pull.
                helper.assertTrue(Replicator.data(online).isUnlocked(Milestones.FIRST_DRAW),
                        "a pass that drew dust did not give a player beside it Drawn from the Dark");
                helper.assertTrue(!Replicator.data(far).isUnlocked(Milestones.FIRST_DRAW),
                        "a pass gave Drawn from the Dark to a player 64 blocks off and outside any black hole's pull");
                // Read back from its save, as at a restart: the part of a roll carried and the dust stay.
                extractor.loadWithComponents(extractor.saveWithFullMetadata(level.registryAccess()), level.registryAccess());
                String first = extractor.reading().why() + ", dust " + extractor.dust().amounts() + ", carried " + extractor.carriedRolls()
                        + ", shards " + count(extractor.inventory(), Items.AMETHYST_SHARD);
                helper.assertTrue(extractor.reading().working() && Math.abs(extractor.dust().get(PLASMA) - 0.5f) < 1e-4f
                        && Math.abs(extractor.dust().get(DustKinds.METALLIC) - 0.25f) < 1e-4f && Math.abs(extractor.carriedRolls() - 1.0 / 30.0) < 1e-9
                        && count(extractor.inventory(), Items.AMETHYST_SHARD) == 0, "after one second it read " + first);
                for (int second = 1; second < 30; second++) {
                    passHeld(level, extractor, TEST, 11L);
                }
                int shards = count(extractor.inventory(), Items.AMETHYST_SHARD);
                String facts = "after thirty seconds: shards " + shards + ", dust " + extractor.dust().amounts() + ", carried " + extractor.carriedRolls()
                        + " (after one: " + first + ")";
                helper.assertTrue(shards == 3 && extractor.carriedRolls() < 1e-6, "a minute's thirtieth thirty times did not roll the table once: " + facts);
                helper.assertTrue(Math.abs(extractor.dust().get(PLASMA) - 15f) < 1e-3f && Math.abs(extractor.dust().get(DustKinds.METALLIC) - 7.5f) < 1e-3f,
                        "its dust store did not take thirty seconds' dust: " + facts);
                IItemHandler pipe = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, Direction.UP);
                helper.assertTrue(pipe != null, "a pipe finds no items on the Matter Extractor");
                ItemStack offered = new ItemStack(Items.STONE, 5);
                boolean refused = true;
                for (int slot = 0; slot < pipe.getSlots(); slot++) {
                    refused &= pipe.insertItem(slot, offered.copy(), false).getCount() == 5;
                }
                helper.assertTrue(refused && count(extractor.inventory(), Items.STONE) == 0, "a pipe put stone into the Matter Extractor's output");
                helper.assertTrue(empty(pipe) == 3 && count(extractor.inventory(), Items.AMETHYST_SHARD) == 0, "a pipe could not take the shards out");
                DustSource source = level.getCapability(DustSources.BLOCK, pos, null);
                helper.assertTrue(source != null && source.take(Map.of(PLASMA, 15f), false) && extractor.dust().get(PLASMA) < 1e-3f
                        && !source.take(Map.of(DustKinds.METALLIC, 8f), true),
                        "a Fabricator could not draw its dust as a dust source: " + extractor.dust().amounts());
                helper.succeed();
            } finally {
                MatterExtractorPassGameTests.clear(level, List.of(pos));
                TestPlayers.remove(online);
                TestPlayers.remove(far);
            }
        });
    }

    /**
     * A player within the pull of the black hole an extractor works is given Drawn from the Dark by its pass however far off the extractor is,
     * as Event Horizon is given there (the owner's answer on row {@code n1130w-first-draw-who}); a pass that works another black hole does
     * not give it to them, and one just beyond the pull does not get it.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aPlayerWithinThePullOfTheBlackHoleAnExtractorWorksIsGivenDrawnFromTheDark(GameTestHelper helper) {
        BlockPos pos = new BlockPos(465_200, 80, 2_000);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlackHoles.Hole found = null;
            for (int regions = 61; regions <= 69 && found == null; regions += 2) {
                found = BlackHoleKnownGameTests.eastOfSpawn(level, regions);
            }
            helper.assertTrue(found != null, "no black hole 61 to 69 regions east of spawn");
            BlackHoles.Hole hole = found;
            BlackHoles.forget(level, hole.spot());
            Vec3 inside = hole.centre().add(0.5 * hole.reach(), 0, 0);
            Vec3 outside = hole.centre().add(1.2 * hole.reach(), 0, 0);
            ServerPlayer pulled = TestPlayers.survivalInDeepSpace(helper, inside.x, inside.y, inside.z);
            ServerPlayer beyond = TestPlayers.survivalInDeepSpace(helper, outside.x, outside.y, outside.z);
            try {
                helper.assertTrue(inside.distanceTo(Vec3.atCenterOf(pos)) > ExtractorMilestone.NEAR
                        && ExtractorMilestone.inPull(level, pulled.position(), hole.spot().key()),
                        "the player is near the extractor or outside the black hole's pull, at " + pulled.position());
                BlackHoles.Hole nearestBeyond = BlackHoles.nearest(level, beyond.position(), 1);
                helper.assertTrue(outside.distanceTo(Vec3.atCenterOf(pos)) > ExtractorMilestone.NEAR && nearestBeyond != null
                        && nearestBeyond.spot().key() == hole.spot().key() && !ExtractorMilestone.inPull(level, beyond.position(), hole.spot().key()),
                        "the player beyond is near the extractor, nearer another black hole or within this one's pull, at " + beyond.position());
                MatterExtractorBlockEntity extractor = MatterExtractorPassGameTests.formed(level, pos);
                passHeld(level, extractor, TEST, hole.spot().key() + 1);
                helper.assertTrue(!Replicator.data(pulled).isUnlocked(Milestones.FIRST_DRAW),
                        "a pass that worked another black hole gave Drawn from the Dark to a player within this one's pull");
                passHeld(level, extractor, TEST, hole.spot().key());
                helper.assertTrue(Replicator.data(pulled).isUnlocked(Milestones.FIRST_DRAW),
                        "a pass did not give Drawn from the Dark to a player within the pull of the black hole it worked");
                helper.assertTrue(!Replicator.data(beyond).isUnlocked(Milestones.FIRST_DRAW),
                        "a pass gave Drawn from the Dark to a player just beyond the pull of the black hole it worked, far from the extractor");
                helper.succeed();
            } finally {
                MatterExtractorPassGameTests.clear(level, List.of(pos));
                TestPlayers.remove(pulled);
                TestPlayers.remove(beyond);
                BlackHoles.forget(level, hole.spot());
            }
        });
    }

    /**
     * A {@code test_hole_rich} pass rolls twenty stacks of cobblestone: nine fill the output and eleven wait, and its dust store fills with
     * metallic. The next pass finds it full: it says so, draws nothing and makes nothing, and so does a pass of a kind whose dust it has room
     * for, while anything waits. Emptied, what waits goes in first; with its
     * items out but its dust store still full of the one dust it earns it is full still, and once a Fabricator draws some it works again.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aFullMatterExtractorPausesUntilItsOutputHasRoom(GameTestHelper helper) {
        BlockPos pos = new BlockPos(465_800, 80, 2_000);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            try {
                MatterExtractorBlockEntity extractor = MatterExtractorPassGameTests.formed(level, pos);
                float most = MatterExtractorBlockEntity.dustCapacity();
                passHeld(level, extractor, RICH, 12L);
                int made = count(extractor.inventory(), Items.COBBLESTONE);
                int waited = waiting(extractor);
                helper.assertTrue(extractor.reading().working() && made == 9 * 64 && waited == 11 * 64
                        && Math.abs(extractor.dust().get(DustKinds.METALLIC) - most) < 1e-3f,
                        "one rich pass read " + extractor.reading().why() + ", output " + made + ", waiting " + waited + ", dust " + extractor.dust().amounts());
                // Saved and read back, as at a restart: the output, what waits, the dust and the carried part of a roll all stay.
                String held = count(extractor.inventory(), Items.COBBLESTONE) + "/" + waiting(extractor) + "/" + extractor.dust().amounts() + "/" + extractor.carriedRolls();
                extractor.loadWithComponents(extractor.saveWithFullMetadata(level.registryAccess()), level.registryAccess());
                String read = count(extractor.inventory(), Items.COBBLESTONE) + "/" + waiting(extractor) + "/" + extractor.dust().amounts() + "/" + extractor.carriedRolls();
                helper.assertTrue(read.equals(held), "saved and read back it holds " + read + ", not " + held + " (output/waiting/dust/carried)");
                long before = extractor.stored() + SECOND;
                passHeld(level, extractor, RICH, 12L);
                helper.assertTrue(extractor.reading().why() == ExtractorReading.Why.FULL && extractor.stored() == before
                        && count(extractor.inventory(), Items.COBBLESTONE) == made && waiting(extractor) == waited,
                        "full, a pass read " + extractor.reading().why() + ", drew " + (before - extractor.stored()) + " FE and left output "
                                + count(extractor.inventory(), Items.COBBLESTONE) + ", waiting " + waiting(extractor));
                helper.assertTrue(whyKey(extractor).equals("message.void_reclaimer.matter_extractor.why.full"),
                        "a full extractor's line gives as its reason " + whyKey(extractor));
                // Full of items alone: test_hole's plasma has room in its dust store, and while anything waits it pauses all the same.
                var dustBefore = new java.util.HashMap<>(extractor.dust().amounts());
                long plain = extractor.stored() + SECOND;
                passHeld(level, extractor, PLAIN, 12L);
                helper.assertTrue(extractor.reading().why() == ExtractorReading.Why.FULL && extractor.stored() == plain
                        && extractor.dust().amounts().equals(dustBefore) && waiting(extractor) == waited,
                        "with items waiting and room for plasma, a pass read " + extractor.reading().why() + ", drew " + (plain - extractor.stored())
                                + " FE, dust " + extractor.dust().amounts() + ", waiting " + waiting(extractor));
                empty(extractor.items());
                passHeld(level, extractor, RICH, 12L);
                String refilled = "output " + count(extractor.inventory(), Items.COBBLESTONE) + ", waiting " + waiting(extractor) + ", read " + extractor.reading().why();
                helper.assertTrue(count(extractor.inventory(), Items.COBBLESTONE) == 9 * 64 && waiting(extractor) == 2 * 64
                        && extractor.reading().why() == ExtractorReading.Why.FULL, "emptied once, what waited did not go in first: " + refilled);
                empty(extractor.items());
                passHeld(level, extractor, RICH, 12L);
                String dustFull = "output " + count(extractor.inventory(), Items.COBBLESTONE) + ", waiting " + waiting(extractor) + ", read " + extractor.reading().why()
                        + ", dust " + extractor.dust().amounts();
                helper.assertTrue(count(extractor.inventory(), Items.COBBLESTONE) == 2 * 64 && waiting(extractor) == 0
                        && extractor.reading().why() == ExtractorReading.Why.FULL, "with its dust store full it did not pause: " + dustFull);
                helper.assertTrue(extractor.dustSource().take(Map.of(DustKinds.METALLIC, most / 2), false), "its dust could not be drawn");
                passHeld(level, extractor, RICH, 12L);
                helper.assertTrue(extractor.reading().working() && count(extractor.inventory(), Items.COBBLESTONE) == 9 * 64 && waiting(extractor) > 0,
                        "with dust drawn off it read " + extractor.reading().why() + ", output " + count(extractor.inventory(), Items.COBBLESTONE)
                                + " (before: " + dustFull + ")");
                helper.succeed();
            } finally {
                MatterExtractorPassGameTests.clear(level, List.of(pos));
            }
        });
    }

    /** Broken, a Matter Extractor drops its output and what waits, every item once. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aBrokenMatterExtractorDropsWhatItHoldsAndWhatWaits(GameTestHelper helper) {
        BlockPos pos = new BlockPos(465_600, 80, 2_400);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            AABB around = new AABB(pos).inflate(4);
            try {
                MatterExtractorBlockEntity extractor = MatterExtractorPassGameTests.formed(level, pos);
                passHeld(level, extractor, RICH, 13L);
                int held = count(extractor.inventory(), Items.COBBLESTONE) + waiting(extractor);
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                int dropped = level.getEntitiesOfClass(ItemEntity.class, around, item -> item.getItem().is(Items.COBBLESTONE)).stream()
                        .mapToInt(item -> item.getItem().getCount()).sum();
                helper.assertTrue(held == 20 * 64 && dropped == held, "it held " + held + " cobblestone and dropped " + dropped);
                helper.succeed();
            } finally {
                MatterExtractorPassGameTests.clear(level, List.of(pos));
                level.getEntitiesOfClass(ItemEntity.class, around).forEach(net.minecraft.world.entity.Entity::discard);
            }
        });
    }

    private static final BlockPos RESTART_SPOT = new BlockPos(465_400, 80, 2_000);

    /** What the restart pair's extractor holds, read the same way before the stop and after the start. */
    private static String held(MatterExtractorBlockEntity extractor) {
        return "formed " + extractor.formed() + ", cobblestone " + count(extractor.inventory(), Items.COBBLESTONE) + ", waiting " + waiting(extractor)
                + ", plasma " + extractor.dust().get(PLASMA) + ", metallic " + extractor.dust().get(DustKinds.METALLIC) + ", carried "
                + extractor.carriedRolls() + ", energy " + extractor.energy().getEnergyStored();
    }

    private static boolean holdsWhatWasSaved(MatterExtractorBlockEntity extractor) {
        return extractor.formed() && count(extractor.inventory(), Items.COBBLESTONE) == 576 && waiting(extractor) == 704
                && Math.abs(extractor.dust().get(PLASMA) - 0.5f) < 1e-4f && Math.abs(extractor.dust().get(DustKinds.METALLIC) - 1_000f) < 1e-2f
                && Math.abs(extractor.carriedRolls() - 1.0 / 30.0) < 1e-9 && extractor.energy().getEnergyStored() == 1_234;
    }

    /**
     * What an extractor holds outlives a real stop and start, not only a save and load in memory: a {@code test_hole} pass leaves half a
     * plasma, a quarter of a metallic and a thirtieth of a roll; a {@code test_hole_rich} pass then rolls twenty stacks of cobblestone (nine
     * in its output, eleven waiting) and fills its store's metallic to a tank's most, 1,000, with the thirtieth still carried; 1,234 FE
     * more is put in. The chunk is saved by the server's own stop.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aMatterExtractorsOutputOutlivesARestartBeforeRestart(GameTestHelper helper) {
        TestAreas.inLoadedArea(helper, RESTART_SPOT, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            MatterExtractorBlockEntity extractor = MatterExtractorPassGameTests.formed(level, RESTART_SPOT);
            passHeld(level, extractor, TEST, 41L);
            passHeld(level, extractor, RICH, 42L);
            extractor.energy().receiveEnergy(1_234, false);
            helper.assertTrue(holdsWhatWasSaved(extractor), "before the stop it held " + held(extractor));
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aMatterExtractorsOutputOutlivesARestartAfterRestart(GameTestHelper helper) {
        ServerLevel level = TestPlayers.deepSpace(helper);
        level.getChunk(RESTART_SPOT);
        if (!(level.getBlockEntity(RESTART_SPOT) instanceof MatterExtractorBlockEntity extractor)) {
            helper.fail("no Matter Extractor came back at " + RESTART_SPOT + ": " + level.getBlockState(RESTART_SPOT));
            return;
        }
        boolean kept = holdsWhatWasSaved(extractor);
        String facts = held(extractor);
        MatterExtractorPassGameTests.clear(level, List.of(RESTART_SPOT));
        helper.assertTrue(kept, "after the restart it held " + facts);
        helper.succeed();
    }

    /**
     * A {@code MatterExtractedEvent} listener, one pass each, held alone at the inner band's edge of a {@code test_hole}: the first
     * extractor's pass is cancelled, so it earns no dust and no items, but its power is spent and its thirtieth of a roll carries on; the
     * second's roll is swapped for three diamonds and its dust taken away. The event names the kind, the black hole and the share.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aMatterExtractedListenerCancelsOrChangesWhatAnExtractorEarns(GameTestHelper helper) {
        BlockPos refusedAt = new BlockPos(465_800, 80, 2_400);
        BlockPos swappedAt = refusedAt.south(8);
        TestAreas.inLoadedArea(helper, refusedAt, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            TestEventListeners.EXTRACT_REFUSED.add(refusedAt);
            TestEventListeners.EXTRACT_SWAPPED.add(swappedAt);
            TestEventListeners.EXTRACTED.put(refusedAt, new java.util.concurrent.CopyOnWriteArrayList<>());
            try {
                MatterExtractorBlockEntity refused = MatterExtractorPassGameTests.formed(level, refusedAt);
                MatterExtractorBlockEntity swapped = MatterExtractorPassGameTests.formed(level, swappedAt);
                passHeld(level, refused, TEST, 31L);
                passHeld(level, swapped, TEST, 32L);
                List<String> seen = TestEventListeners.EXTRACTED.get(refusedAt);
                helper.assertTrue(seen.size() == 1 && seen.get(0).startsWith(TEST + " 31 1.0 0 ") && seen.get(0).contains(PLASMA + "=0.5"),
                        "the event did not name the kind, the black hole, a whole share and the pass's dust: " + seen);
                String refusedFacts = "dust " + refused.dust().amounts() + ", carried " + refused.carriedRolls() + ", energy "
                        + refused.energy().getEnergyStored() + ", items " + (count(refused.inventory(), Items.AMETHYST_SHARD) + waiting(refused));
                helper.assertTrue(refused.dust().amounts().isEmpty() && refused.energy().getEnergyStored() == 0
                        && Math.abs(refused.carriedRolls() - 1.0 / 30.0) < 1e-9, "a cancelled pass did not earn nothing, spend its power and carry its roll: "
                        + refusedFacts);
                String swappedFacts = "diamonds " + count(swapped.inventory(), Items.DIAMOND) + ", shards " + count(swapped.inventory(), Items.AMETHYST_SHARD)
                        + ", dust " + swapped.dust().amounts() + ", carried " + swapped.carriedRolls();
                helper.assertTrue(count(swapped.inventory(), Items.DIAMOND) == 3 && count(swapped.inventory(), Items.AMETHYST_SHARD) == 0
                        && swapped.dust().amounts().isEmpty() && Math.abs(swapped.carriedRolls() - 1.0 / 30.0) < 1e-9,
                        "a changed pass did not take in what the listener left: " + swappedFacts);
                helper.succeed();
            } finally {
                TestEventListeners.EXTRACT_REFUSED.remove(refusedAt);
                TestEventListeners.EXTRACT_SWAPPED.remove(swappedAt);
                TestEventListeners.EXTRACTED.remove(refusedAt);
                MatterExtractorPassGameTests.clear(level, List.of(refusedAt, swappedAt));
            }
        });
    }

    /**
     * {@code debug extractor} lists an extractor once its own tick has run (once a second) and not once it is broken: its list holds only
     * extractors still loaded ({@code MatterExtractors.loaded}).
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void debugExtractorListsAnExtractorOnceItTicksAndNotOnceBroken(GameTestHelper helper) {
        BlockPos pos = new BlockPos(465_200, 80, 2_400);
        String at = "extractor at " + pos.toShortString() + ",";
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            MatterExtractorPassGameTests.formed(level, pos);
            helper.runAfterDelay(45, () -> {
                try {
                    List<String> seen = com.voidreclaimer.debug.ExtractorsReadout.lines(level, net.minecraft.world.phys.Vec3.atCenterOf(pos), 20);
                    helper.assertTrue(seen.stream().anyMatch(line -> line.contains(at) && line.contains(" 0 blocks away, formed")),
                            "debug extractor did not list the formed extractor after two seconds: " + seen);
                    MatterExtractorPassGameTests.clear(level, List.of(pos));
                    List<String> gone = com.voidreclaimer.debug.ExtractorsReadout.lines(level, net.minecraft.world.phys.Vec3.atCenterOf(pos), 20);
                    helper.assertTrue(gone.stream().noneMatch(line -> line.contains(at)), "debug extractor still lists the broken extractor: " + gone);
                    helper.succeed();
                } finally {
                    MatterExtractorPassGameTests.clear(level, List.of(pos));
                }
            });
        });
    }

    /**
     * A save made with more output slots than this build's (12 against 9): the first nine stacks fill the output and the other three join
     * what already waited, so nothing is lost.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aMatterExtractorSavedWithMoreSlotsKeepsTheRestWaiting(GameTestHelper helper) {
        BlockPos pos = new BlockPos(465_600, 80, 2_800);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            try {
                MatterExtractorBlockEntity extractor = MatterExtractorPassGameTests.formed(level, pos);
                net.minecraft.nbt.CompoundTag saved = extractor.saveWithFullMetadata(level.registryAccess());
                net.neoforged.neoforge.items.ItemStackHandler bigger = new net.neoforged.neoforge.items.ItemStackHandler(12);
                for (int slot = 0; slot < 12; slot++) {
                    bigger.setStackInSlot(slot, new ItemStack(Items.COBBLESTONE, slot + 1));
                }
                saved.put("output", bigger.serializeNBT(level.registryAccess()));
                net.minecraft.nbt.ListTag waited = new net.minecraft.nbt.ListTag();
                waited.add(new ItemStack(Items.DIAMOND, 2).save(level.registryAccess()));
                saved.put("waiting", waited);
                extractor.loadWithComponents(saved, level.registryAccess());
                int inOutput = count(extractor.inventory(), Items.COBBLESTONE);
                int cobbleWaiting = extractor.waiting().stream().filter(stack -> stack.is(Items.COBBLESTONE)).mapToInt(ItemStack::getCount).sum();
                int diamondsWaiting = extractor.waiting().stream().filter(stack -> stack.is(Items.DIAMOND)).mapToInt(ItemStack::getCount).sum();
                helper.assertTrue(extractor.inventory().getSlots() == 9 && inOutput == 45 && cobbleWaiting == 33 && diamondsWaiting == 2,
                        "a 12-slot save read as " + extractor.inventory().getSlots() + " slots holding " + inOutput + " cobblestone, with "
                                + cobbleWaiting + " cobblestone and " + diamondsWaiting + " diamonds waiting");
                helper.succeed();
            } finally {
                MatterExtractorPassGameTests.clear(level, List.of(pos));
            }
        });
    }

    /** The translation keys of {@code lines}, and of the first argument of each that has a translatable one, as "key(arg)". */
    private static List<String> keys(List<Component> lines) {
        return lines.stream().map(line -> {
            if (!(line.getContents() instanceof TranslatableContents contents)) {
                return line.getString();
            }
            Object first = contents.getArgs().length == 0 ? null : contents.getArgs()[0];
            return first instanceof Component said && said.getContents() instanceof TranslatableContents inner
                    ? contents.getKey() + "(" + inner.getKey() + ")" : contents.getKey();
        }).toList();
    }

    private static List<String> goggles(MatterExtractorBlockEntity extractor) {
        List<Component> lines = new java.util.ArrayList<>();
        extractor.addMachineLines(lines);
        return keys(lines);
    }

    /**
     * Its goggle and Jade lines (black holes Phase 6, 9a): not formed, it says so; formed and not yet read, that its first pass is coming;
     * working, its share and standing, and its dust store kind by kind; full, that its output is full and how many items wait. The client
     * is sent what they need: a copy loaded from its update tag reads the same, its dust and the count of what waits included.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aMatterExtractorsGoggleLinesSayWhatItReadsAndTheClientIsSentThem(GameTestHelper helper) {
        BlockPos pos = new BlockPos(465_800, 80, 2_800);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            try {
                level.setBlock(pos, com.voidreclaimer.registry.ModBlocks.MATTER_EXTRACTOR.get().defaultBlockState()
                        .setValue(MatterExtractorBlock.FACING, Direction.NORTH), 3);
                MatterExtractorBlockEntity bare = (MatterExtractorBlockEntity) level.getBlockEntity(pos);
                List<String> unformed = goggles(bare);
                helper.assertTrue(unformed.contains("goggles.void_reclaimer.matter_extractor.stopped(message.void_reclaimer.matter_extractor.why.not_formed)"),
                        "an extractor with no casing did not say so: " + unformed);
                MatterExtractorBlockEntity extractor = MatterExtractorPassGameTests.formed(level, pos);
                List<String> unread = goggles(extractor);
                helper.assertTrue(unread.contains("goggles.void_reclaimer.matter_extractor.unread"), "a formed extractor not yet read did not say so: " + unread);
                passHeld(level, extractor, TEST, 51L);
                List<String> working = goggles(extractor);
                helper.assertTrue(working.contains("goggles.void_reclaimer.matter_extractor.working")
                        && working.stream().filter(key -> key.startsWith("goggles.void_reclaimer.dust_tank.kind")).count() == 2
                        && working.stream().noneMatch(key -> key.startsWith("goggles.void_reclaimer.matter_extractor.waiting")),
                        "a working extractor's lines were " + working);
                passHeld(level, extractor, RICH, 52L);
                passHeld(level, extractor, RICH, 52L);
                List<String> full = goggles(extractor);
                helper.assertTrue(full.contains("goggles.void_reclaimer.matter_extractor.stopped(message.void_reclaimer.matter_extractor.why.full)")
                        && full.contains("goggles.void_reclaimer.matter_extractor.waiting"), "a full extractor's lines were " + full);
                net.minecraft.nbt.CompoundTag sent = extractor.getUpdateTag(level.registryAccess());
                MatterExtractorBlockEntity client = new MatterExtractorBlockEntity(pos, extractor.getBlockState());
                client.loadWithComponents(sent, level.registryAccess());
                helper.assertTrue(client.reading().equals(extractor.reading()) && client.dust().equals(extractor.dust()) && client.formed()
                        && sent.getInt("waiting_shown") == 704 && extractor.waitingCount() == 704,
                        "the client was sent " + sent + " for " + extractor.reading() + ", " + extractor.dust().amounts() + ", " + extractor.waitingCount() + " waiting");
                helper.succeed();
            } finally {
                MatterExtractorPassGameTests.clear(level, List.of(pos));
            }
        });
    }
}
