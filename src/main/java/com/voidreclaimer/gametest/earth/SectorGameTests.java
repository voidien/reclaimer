package com.voidreclaimer.gametest.earth;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.earth.EarthRestoration;
import com.voidreclaimer.earth.RuinedEarth;
import com.voidreclaimer.earth.SectorMap;
import com.voidreclaimer.earth.Sectors;
import com.voidreclaimer.earth.SkyEra;
import com.voidreclaimer.earth.SkyLook;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.cc.CCPeripheralGameTests;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.replicator.Milestones;
import com.voidreclaimer.replicator.Replicator;
import com.voidreclaimer.terraform.SpireBlockEntity;
import com.voidreclaimer.terraform.SpireTower;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The planet's sectors: a tower's pulse stays inside its sector and restores it, and the sky follows. The sector map is one
 * value for the whole test world, so each test leaves it as it found it, apart from its own sector. Sectors in use here:
 * 12 and 13, and 8 for the two Spires of the CC event test. Sector 3 belongs to the CC test, which needs it unrestored.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SectorGameTests {
    private SectorGameTests() {}

    /** The last sector is the end: the planet's event once, and the milestone for a player anywhere. Its own batch, since it fills the planet's map. */
    @GameTest(template = "empty", batch = "planetRestored")
    public static void theLastSectorRestoresThePlanet(GameTestHelper helper) {
        ServerLevel earth = helper.getLevel().getServer().getLevel(RuinedEarth.DIMENSION);
        SectorMap before = SectorMap.of(earth);
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 67_000.5, 80, 0.5);
        try {
            EarthRestoration.set(earth, SectorMap.NONE);
            int events = TestEventListeners.PLANETS_RESTORED.get();
            for (int sector = 0; sector < Sectors.COUNT - 1; sector++) {
                EarthRestoration.restore(earth, sector);
            }
            Replicator.checkMilestones(player);
            helper.assertFalse(Replicator.data(player).isUnlocked(Milestones.RESTORATION), "reached with a sector still ruined");
            helper.assertTrue(TestEventListeners.PLANETS_RESTORED.get() == events, "the planet's event fired early");

            helper.assertTrue(EarthRestoration.restore(earth, Sectors.COUNT - 1), "the last sector did not count");
            Replicator.checkMilestones(player);
            helper.assertTrue(Replicator.data(player).isUnlocked(Milestones.RESTORATION), "not reached with every sector restored");
            helper.assertTrue(TestEventListeners.PLANETS_RESTORED.get() == events + 1, "the event fired " + (TestEventListeners.PLANETS_RESTORED.get() - events) + " times");

            helper.assertFalse(EarthRestoration.restore(earth, 0), "a restored sector counted again");
            helper.assertTrue(TestEventListeners.PLANETS_RESTORED.get() == events + 1, "the event fired again for a sector already restored");
            helper.succeed();
        } finally {
            EarthRestoration.set(earth, before);
            TestPlayers.remove(player);
        }
    }

    /**
     * The first sector restored is First Green (the owner's answer of 2026-11-12, i043), by anyone, and the Bio Engine's recipe waits on it: not on Earthfall
     * and not on the whole planet. Its own batch, since it sets the planet's map.
     */
    @GameTest(template = "empty", batch = "firstGreen")
    public static void theFirstSectorRestoredIsFirstGreenAndOpensTheBioEngine(GameTestHelper helper) {
        ServerLevel earth = helper.getLevel().getServer().getLevel(RuinedEarth.DIMENSION);
        SectorMap before = SectorMap.of(earth);
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 67_100.5, 80, 0.5);
        try {
            EarthRestoration.set(earth, SectorMap.NONE);
            Replicator.checkMilestones(player);
            helper.assertFalse(Replicator.data(player).isUnlocked(Milestones.FIRST_GREEN), "reached with no sector restored");
            helper.assertTrue(EarthRestoration.restore(earth, 0), "the first sector did not count");
            Replicator.checkMilestones(player);
            helper.assertTrue(Replicator.data(player).isUnlocked(Milestones.FIRST_GREEN), "not reached with a sector restored");
            helper.assertFalse(Replicator.data(player).isUnlocked(Milestones.RESTORATION), "one sector is not the planet");
            var bio = helper.getLevel().getRecipeManager().byKey(VoidReclaimer.id("replicator/bio_engine")).orElse(null);
            helper.assertTrue(bio != null && bio.value() instanceof com.voidreclaimer.replicator.ReplicatorRecipe recipe && recipe.milestone().equals(Milestones.FIRST_GREEN),
                    "the Bio Engine's recipe should wait on First Green: " + bio);
            helper.succeed();
        } finally {
            EarthRestoration.set(earth, before);
            TestPlayers.remove(player);
        }
    }

    /**
     * CC events, PR 5: every Spire a computer listens to gets vr_sector_restored when any sector is restored, with the sector and the
     * planet's count; a listened-to block that is no Spire gets nothing, and a sector already restored tells nothing. The map changes
     * and goes back within one tick, so no other test sees it.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void listeningSpiresHearASectorRestored(GameTestHelper helper) {
        ServerLevel earth = helper.getLevel().getServer().getLevel(RuinedEarth.DIMENSION);
        BlockPos first = new BlockPos(Sectors.minX(8) + 96, 200, Sectors.minZ(8) + 96);
        BlockPos second = first.east(8);
        BlockPos other = first.east(4);
        SpireGameTests.forceChunks(earth, first, 12, true);
        helper.runAfterDelay(10, () -> {
            SectorMap before = SectorMap.of(earth);
            var atFirst = new CCPeripheralGameTests.TestComputer("left");
            var atSecond = new CCPeripheralGameTests.TestComputer("spire_1");
            var atOther = new CCPeripheralGameTests.TestComputer("back");
            var silent = new CCPeripheralGameTests.TestComputer("right");
            try {
                for (BlockPos pos : java.util.List.of(first, second, other)) {
                    earth.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                }
                earth.setBlock(first, ModBlocks.TERRAFORMING_SPIRE.get().defaultBlockState(), 3);
                earth.setBlock(second, ModBlocks.TERRAFORMING_SPIRE.get().defaultBlockState(), 3);
                helper.assertTrue(Boolean.TRUE.equals(CCPeripheralGameTests.Lookup.whole(earth, first).call(atFirst, "listen")[0])
                        && Boolean.TRUE.equals(CCPeripheralGameTests.Lookup.whole(earth, second).call(atSecond, "listen")[0]), "listen() answered wrongly");
                // A listened-to place on the planet with no Spire in it: the event is the Spires' alone.
                com.voidreclaimer.compat.cc.ListeningComputers.listen(earth, other, atOther);

                EarthRestoration.set(earth, SectorMap.NONE.with(1));
                helper.assertTrue(atFirst.events.isEmpty(), "setting the map told " + CCPeripheralGameTests.describe(atFirst));
                helper.assertTrue(EarthRestoration.restore(earth, 6), "the sector did not count");
                for (var computer : java.util.List.of(atFirst, atSecond)) {
                    helper.assertTrue(computer.events.size() == 1, computer.name + " got " + CCPeripheralGameTests.describe(computer));
                    Object[] restored = computer.events.get(0);
                    helper.assertTrue(restored.length == 4 && com.voidreclaimer.compat.cc.CCEventBridge.SECTOR_RESTORED.equals(restored[0]) && "vr_sector_restored".equals(restored[0])
                            && computer.name.equals(restored[1]) && Integer.valueOf(6).equals(restored[2]) && Integer.valueOf(2).equals(restored[3]),
                            "the event reads " + CCPeripheralGameTests.describe(computer));
                }
                helper.assertTrue(atOther.events.isEmpty() && silent.events.isEmpty(), "others heard " + CCPeripheralGameTests.describe(atOther) + CCPeripheralGameTests.describe(silent));
                helper.assertFalse(EarthRestoration.restore(earth, 6), "a restored sector counted again");
                helper.assertTrue(atFirst.events.size() == 1 && atSecond.events.size() == 1, "a sector already restored was told again");

                helper.assertTrue(Boolean.TRUE.equals(CCPeripheralGameTests.Lookup.whole(earth, first).call(atFirst, "stopListening")[0]), "stopListening() did not answer true");
                EarthRestoration.restore(earth, 7);
                helper.assertTrue(atFirst.events.size() == 1 && atSecond.events.size() == 2, "after one stopped: " + CCPeripheralGameTests.describe(atFirst) + CCPeripheralGameTests.describe(atSecond));
                helper.succeed();
            } catch (dan200.computercraft.api.lua.LuaException e) {
                helper.fail("Lua error: " + e.getMessage());
            } finally {
                EarthRestoration.set(earth, before);
                com.voidreclaimer.compat.cc.ListeningComputers.stop(earth, first, atFirst);
                com.voidreclaimer.compat.cc.ListeningComputers.stop(earth, second, atSecond);
                com.voidreclaimer.compat.cc.ListeningComputers.stop(earth, other, atOther);
                earth.setBlock(first, Blocks.AIR.defaultBlockState(), 3);
                earth.setBlock(second, Blocks.AIR.defaultBlockState(), 3);
                SpireGameTests.forceChunks(earth, first, 12, false);
            }
        });
    }

    private static boolean ruinedAt(ServerLevel earth, int x, int y, int z) {
        return earth.getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(y), QuartPos.fromBlock(z)).is(RuinedEarth.BIOME);
    }

    /** A loaded spot on Earth, with a ticket for the whole test. */
    private static void onEarth(GameTestHelper helper, ServerLevel earth, BlockPos pos, Runnable body) {
        SpireGameTests.forceChunks(earth, pos, 8, true);
        helper.runAfterDelay(5, () -> {
            try {
                SpireTowerGameTests.clear(earth, pos);
                body.run();
            } finally {
                SpireTowerGameTests.clear(earth, pos);
                SpireGameTests.forceChunks(earth, pos, 8, false);
            }
        });
    }

    /**
     * A tower in a restored sector, asked for a pulse by hand, says where the nearest ground not yet restored lies: its distance and
     * its way by the compass, past a neighbour that is restored too, and that none is left once every sector is (the owner's answer
     * of 2026-11-23, n1123n-sector-edge-shown). The test sets the whole sector map and puts it back in the same tick.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aTowerInARestoredSectorSaysWhereTheRuinBegins(GameTestHelper helper) {
        ServerLevel earth = SpireGameTests.earth(helper);
        // Sector 13 covers x -256 to -1, z 256 to 511; sector 14 begins at x 0 and sector 9 ends at z 255.
        BlockPos spirePos = new BlockPos(-30, 200, 400);
        onEarth(helper, earth, spirePos, () -> {
            SectorMap before = SectorMap.of(earth);
            ServerPlayer player = TestPlayers.survivalOnRuinedEarth(helper, spirePos.getX() + 0.5, spirePos.getY() - 6, spirePos.getZ() + 0.5);
            try {
                // The player hangs under the tower, clear of its frame; the click is the block's own, which asks no distance.
                SpireBlockEntity spire = SpireTowerGameTests.build(helper, earth, spirePos);
                BlockPos centre = SpireTower.centre(spirePos, spire.facing());
                java.util.List<net.minecraft.network.protocol.Packet<?>> said = TestPlayers.recordPackets(player,
                        net.minecraft.network.protocol.game.ClientboundSystemChatPacket.class);
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY);
                net.minecraft.world.phys.BlockHitResult hit = new net.minecraft.world.phys.BlockHitResult(
                        net.minecraft.world.phys.Vec3.atCenterOf(spirePos), net.minecraft.core.Direction.UP, spirePos, false);

                EarthRestoration.set(earth, new SectorMap(1 << 13));
                earth.getBlockState(spirePos).useWithoutItem(earth, player, hit);
                String east = "[message.void_reclaimer.spire.sector_restored_near " + -centre.getX() + " direction.void_reclaimer.east]";
                helper.assertTrue(told(said).equals(east), "with sector 14 unrestored the tower said " + told(said) + ", not " + east);

                said.clear();
                EarthRestoration.set(earth, new SectorMap(1 << 13 | 1 << 14));
                earth.getBlockState(spirePos).useWithoutItem(earth, player, hit);
                String north = "[message.void_reclaimer.spire.sector_restored_near " + (centre.getZ() - 255) + " direction.void_reclaimer.north]";
                helper.assertTrue(told(said).equals(north), "with sector 14 restored too the tower said " + told(said) + ", not " + north);

                said.clear();
                EarthRestoration.set(earth, new SectorMap(-1));
                earth.getBlockState(spirePos).useWithoutItem(earth, player, hit);
                helper.assertTrue(told(said).equals("[message.void_reclaimer.spire.all_restored]"), "with every sector restored the tower said " + told(said));

                said.clear();
                EarthRestoration.set(earth, new SectorMap(0));
                earth.getBlockState(spirePos).useWithoutItem(earth, player, hit);
                helper.assertTrue(told(said).equals("[message.void_reclaimer.spire.no_catalyst]"), "over unrestored ground the tower said " + told(said));
                helper.succeed();
            } finally {
                EarthRestoration.set(earth, before);
                TestPlayers.remove(player);
                SpireTowerGameTests.clear(earth, spirePos);
            }
        });
    }

    /** The action bar lines in {@code packets}, each as its lang key and its arguments (a line within a line by its key). */
    private static String told(java.util.List<net.minecraft.network.protocol.Packet<?>> packets) {
        return packets.stream().map(packet -> {
            net.minecraft.network.protocol.game.ClientboundSystemChatPacket line = (net.minecraft.network.protocol.game.ClientboundSystemChatPacket) packet;
            if (!line.overlay() || !(line.content().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents words)) {
                return "(not an action bar line) " + line.content().getString();
            }
            return words.getKey() + java.util.Arrays.stream(words.getArgs()).map(arg -> " " + (arg instanceof net.minecraft.network.chat.Component part
                    && part.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents inner ? inner.getKey() : String.valueOf(arg)))
                    .collect(java.util.stream.Collectors.joining());
        }).toList().toString();
    }

    private static void forget(ServerLevel earth, int sector) {
        EarthRestoration.set(earth, SectorMap.of(earth).without(sector));
    }

    /** Three blocks from the east edge of sector 12, with a radius of eight: the wave meets the edge on that side only. */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aPulseRestoresItsSectorAndStopsAtItsEdge(GameTestHelper helper) {
        ServerLevel earth = SpireGameTests.earth(helper);
        BlockPos center = new BlockPos(-260, 120, 300);
        int sector = Sectors.at(center.getX(), center.getZ());
        helper.assertTrue(sector == 12, "the test's sector moved: " + sector);
        BlockPos spirePos = center.above(3).north(SpireTower.HALF);
        SpireGameTests.forceChunks(earth, center, SpireGameTests.PLATFORM + 4, true);
        Runnable cleanup = () -> {
            SpireTowerGameTests.clear(earth, spirePos);
            SpireGameTests.clearPlatform(earth, center);
            SpireGameTests.forceChunks(earth, center, SpireGameTests.PLATFORM + 4, false);
            forget(earth, sector);
        };
        helper.runAfterDelay(5, () -> {
            try {
                forget(earth, sector);
                SpireGameTests.buildPlatform(earth, center);
                var ruined = earth.registryAccess().registryOrThrow(Registries.BIOME).getHolderOrThrow(RuinedEarth.BIOME);
                SpireGameTests.resetBiomes(earth, center, ruined);
                SpireTowerGameTests.clear(earth, spirePos);
                SpireBlockEntity spire = SpireTowerGameTests.build(helper, earth, spirePos);
                helper.assertTrue(spire.sector() == sector, "the tower is in sector " + spire.sector());
                TestEventListeners.SECTORS_RESTORED.remove(Integer.valueOf(sector));
                spire.start(8, 20, sector);
                helper.assertFalse(SectorMap.of(earth).isRestored(sector), "restored before the pulse ended");
                helper.assertTrue(com.voidreclaimer.terraform.Spires.claims(earth).holder(sector).filter(spirePos::equals).isPresent(),
                        "the pulse did not claim its sector: " + com.voidreclaimer.terraform.Spires.claims(earth));
                SpireGameTests.until(helper, 400, () -> !spire.running(), () -> {
                    try {
                        int edge = Sectors.minX(sector) + Sectors.SIZE - 1;
                        helper.assertTrue(earth.getBlockState(new BlockPos(edge, 122, center.getZ())).is(Blocks.GRASS_BLOCK), "the sector's last column was not rewritten");
                        helper.assertTrue(earth.getBlockState(new BlockPos(edge + 1, 122, center.getZ())).is(ModBlocks.ASHEN_SLAG.get()), "the wave crossed into the next sector");
                        helper.assertTrue(earth.getBlockState(center.offset(-8, 2, 0)).is(Blocks.GRASS_BLOCK), "the far side was not rewritten");
                        helper.assertFalse(ruinedAt(earth, edge - 1, 122, center.getZ()), "the biome inside the sector is still ruined");
                        helper.assertTrue(ruinedAt(earth, edge + 3, 122, center.getZ()), "the biome crossed into the next sector");
                        SectorMap map = SectorMap.of(earth);
                        helper.assertTrue(map.isRestored(sector), "the sector was not restored");
                        helper.assertTrue(com.voidreclaimer.terraform.Spires.claims(earth).holder(sector).isEmpty(),
                                "the pulse ended and still holds its sector: " + com.voidreclaimer.terraform.Spires.claims(earth));
                        helper.assertTrue(SkyEra.of(earth) == SkyEra.forSectors(map.count()), "the era did not follow: " + SkyEra.of(earth));
                        helper.assertTrue(TestEventListeners.SECTORS_RESTORED.contains(sector), "no SectorRestoredEvent");
                        helper.succeed();
                    } finally {
                        cleanup.run();
                    }
                }, cleanup);
            } catch (RuntimeException e) {
                cleanup.run();
                throw e;
            }
        });
    }

    /** A pulse that names no sector, as an old save's does, restores none. */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aPulseWithNoSectorRestoresNone(GameTestHelper helper) {
        ServerLevel earth = SpireGameTests.earth(helper);
        BlockPos center = new BlockPos(-460, 200, 460);
        int sector = Sectors.at(center.getX(), center.getZ());
        BlockPos spirePos = center;
        SpireGameTests.forceChunks(earth, center, 8, true);
        Runnable cleanup = () -> {
            SpireTowerGameTests.clear(earth, spirePos);
            SpireGameTests.forceChunks(earth, center, 8, false);
        };
        helper.runAfterDelay(5, () -> {
            try {
                forget(earth, sector);
                SpireTowerGameTests.clear(earth, spirePos);
                SpireBlockEntity spire = SpireTowerGameTests.place(earth, spirePos);
                spire.start(1, 2);
                SpireGameTests.until(helper, 100, () -> !spire.running(), () -> {
                    try {
                        helper.assertFalse(SectorMap.of(earth).isRestored(sector), "a sectorless pulse restored a sector");
                        helper.succeed();
                    } finally {
                        cleanup.run();
                    }
                }, cleanup);
            } catch (RuntimeException e) {
                cleanup.run();
                throw e;
            }
        });
    }

    /** One tower's real start: it covers its sector from where it stands, and only there. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aTowerStartsOnlyOverAnUnrestoredSector(GameTestHelper helper) {
        ServerLevel earth = SpireGameTests.earth(helper);
        // Sector 13 covers x -256 to -1, z 256 to 511.
        BlockPos spirePos = new BlockPos(-100, 200, 300);
        onEarth(helper, earth, spirePos, () -> {
            int sector = Sectors.at(spirePos.getX(), spirePos.getZ() + SpireTower.HALF);
            helper.assertTrue(sector == 13, "the test's sector moved: " + sector);
            try {
                SpireBlockEntity spire = SpireTowerGameTests.build(helper, earth, spirePos);
                EarthRestoration.set(earth, SectorMap.of(earth).with(sector));
                helper.assertTrue(spire.tryStart() == SpireBlockEntity.Start.SECTOR_RESTORED, "a pulse over a restored sector");
                helper.assertFalse(spire.running(), "running over a restored sector");

                forget(earth, sector);
                helper.assertTrue(spire.tryStart() == SpireBlockEntity.Start.NO_CATALYST, "over an unrestored sector it only wants its cost");
                int reach = Sectors.reach(sector, spirePos.getX(), spirePos.getZ() + SpireTower.HALF);
                helper.assertTrue(spire.radius() == reach, "radius " + spire.radius() + ", the sector's far edge is " + reach);
                helper.succeed();
            } finally {
                SpireTowerGameTests.clear(earth, spirePos);
                forget(earth, sector);
            }
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aTowerOffThePlanetRefuses(GameTestHelper helper) {
        ServerLevel earth = SpireGameTests.earth(helper);
        BlockPos spirePos = new BlockPos(700, 200, 700);
        onEarth(helper, earth, spirePos, () -> {
            SpireBlockEntity spire = SpireTowerGameTests.build(helper, earth, spirePos);
            helper.assertTrue(spire.sector() == Sectors.NONE && spire.radius() == 0, "a sector off the planet: " + spire.sector());
            helper.assertTrue(spire.tryStart() == SpireBlockEntity.Start.OFF_PLANET, "fired off the planet");
            helper.succeed();
        });
    }

    /** The sky blends with the sectors; an era a debug command sets stands until the next sector. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void theSkyFollowsTheSectors(GameTestHelper helper) {
        ServerLevel earth = SpireGameTests.earth(helper);
        SectorMap before = SectorMap.of(earth);
        SkyEra eraBefore = SkyEra.of(earth);
        try {
            EarthRestoration.set(earth, new SectorMap(0xFF));
            helper.assertTrue(SkyEra.of(earth) == SkyEra.HEALING, "era at 8 sectors: " + SkyEra.of(earth));
            helper.assertTrue(SkyLook.in(earth).equals(SkyLook.of(SkyEra.HEALING)), "half the planet is the healing look");
            EarthRestoration.set(earth, new SectorMap(0xF));
            helper.assertTrue(SkyLook.in(earth).equals(SkyLook.blend(0.25f)), "a quarter of the planet: " + SkyLook.in(earth));
            var saved = earth.serializeAttachments(earth.registryAccess());
            helper.assertTrue(saved != null && saved.getInt("void_reclaimer:earth_sectors") == 0xF, "the map is not saved with the level: " + saved);

            earth.setData(com.voidreclaimer.registry.ModAttachments.EARTH_SKY_ERA, SkyEra.RESTORED);
            helper.assertTrue(SkyLook.in(earth).equals(SkyLook.of(SkyEra.RESTORED)), "the debug era was ignored");

            EarthRestoration.set(earth, new SectorMap(0xFFFF));
            helper.assertTrue(SkyEra.of(earth) == SkyEra.RESTORED, "era at 16 sectors: " + SkyEra.of(earth));
            EarthRestoration.set(earth, SectorMap.NONE);
            helper.assertTrue(SkyEra.of(earth) == SkyEra.RUINED && SkyLook.in(earth).equals(SkyLook.of(SkyEra.RUINED)), "era at none");
            helper.succeed();
        } finally {
            EarthRestoration.set(earth, before);
            earth.setData(com.voidreclaimer.registry.ModAttachments.EARTH_SKY_ERA, eraBefore);
        }
    }
}
