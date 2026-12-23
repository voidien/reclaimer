package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.HudLinks;
import com.voidreclaimer.gametest.GameTestFilter;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.PlotTicks;
import com.voidreclaimer.gametest.RestartTests;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.VesselReloads;
import com.voidreclaimer.network.SensorContactsPayload;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.ship.Aboard;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.station.SensorContacts;
import com.voidreclaimer.station.VesselSensorBlockEntity;
import dev.ryanhcode.sable.api.SubLevelHelper;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.simulated_team.simulated.content.blocks.swivel_bearing.SwivelBearingBlockEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/**
 * A Vessel Sensor aboard widens a HUD Link Mk II's contacts ({@code station/SensorContacts}, docs/design/ui.md, "HUD Link Mk II:
 * navigation"): who is sent what it sees, and what that costs.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SensorContactsGameTests {
    private static final BlockPos SHARED = new BlockPos(1_810_000, 230, 6_100);
    private static final BlockPos DRAINED = new BlockPos(1_811_000, 230, 6_100);
    private static final BlockPos AWAY = new BlockPos(1_823_000, 230, 6_100);
    private static final BlockPos JOINED = new BlockPos(1_819_000, 230, 6_100);
    /** Out of every client's reach, inside the sensor's. */
    private static final int FAR = 420;
    private static final int NEAR = 40;

    private SensorContactsGameTests() {}

    /**
     * A deck with two charged sensors and three players aboard, two of them with a Mk II, a fourth with a Mk II who is on no vessel, a deck
     * their clients hear of and one they don't. Each second one sensor pays one scan, whoever is aboard, and both wearers are sent the far
     * deck alone; the other two are sent nothing.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "sensor_contacts")
    public static void oneSensorPaysOneScanASecondForEveryWearerAboard(GameTestHelper helper) {
        ServerLevel space = space(helper);
        withDecks(helper, space, SHARED, (carrier, far) -> TestAreas.inEntityTickingArea(helper, space, SHARED.south(NEAR), 1, () -> {
            HeldDecks.Deck near = HeldDecks.build(space, SHARED.south(NEAR), 1, new Quaterniond(), (level, top) -> {});
            ServerPlayer one = aboard(helper, space, carrier, -1, true);
            ServerPlayer two = aboard(helper, space, carrier, 1, true);
            ServerPlayer plain = aboard(helper, space, carrier, 0, false);
            ServerPlayer outside = TestPlayers.survivalInDeepSpace(helper, SHARED.getX() + 0.5, SHARED.getY() + 30, SHARED.getZ() + 0.5);
            fit(helper, outside);
            List<ServerPlayer> players = List.of(one, two, plain, outside);
            List<TestPlayers.Recorder> sent = players.stream().map(player -> TestPlayers.record(player, SensorContactsPayload.TYPE)).toList();
            VesselSensorBlockEntity first = sensor(helper, space, carrier, -2);
            VesselSensorBlockEntity second = sensor(helper, space, carrier, 2);
            int[] before = new int[1];
            helper.startSequence()
                    .thenWaitUntil(() -> PlotTicks.assertTicks(helper, space, "the first sensor", first.getBlockPos()))
                    .thenWaitUntil(() -> helper.assertTrue(near.ship().getTrackingPlayers().contains(one.getUUID())
                            && near.ship().getTrackingPlayers().contains(two.getUUID()), "the near deck is not sent to the wearers yet"))
                    .thenExecute(() -> {
                        helper.assertTrue(!far.ship().getTrackingPlayers().contains(one.getUUID()), "the far deck is sent to the wearer anyway: this test proves nothing");
                        charge(first);
                        charge(second);
                        sent.forEach(TestPlayers.Recorder::clear);
                        before[0] = first.storedEnergy() + second.storedEnergy();
                    })
                    .thenIdle(5 * SensorContacts.EVERY_TICKS)
                    .thenExecute(() -> {
                        int scans = sent.get(0).count(SensorContactsPayload.class);
                        int spent = before[0] - first.storedEnergy() - second.storedEnergy();
                        String facts = "sent to the first wearer " + scans + ", the second " + sent.get(1).count(SensorContactsPayload.class) + ", the one with no Mk II "
                                + sent.get(2).count(SensorContactsPayload.class) + ", the one outside " + sent.get(3).count(SensorContactsPayload.class) + "; spent " + spent
                                + " FE; last " + sent.get(0).lastSent(SensorContactsPayload.class);
                        VoidReclaimer.LOGGER.info("SENSORCONTACTS shared {}", facts);
                        helper.assertTrue(scans >= 4 && scans <= 6, "not a scan a second: " + facts);
                        helper.assertTrue(sent.get(1).count(SensorContactsPayload.class) == scans, "the two wearers were not sent the same scans: " + facts);
                        helper.assertTrue(spent == scans * Config.VESSEL_SENSOR_FE_PER_SCAN.get(), "not one scan's price a second: " + facts);
                        helper.assertTrue(sent.get(2).count(SensorContactsPayload.class) == 0, "a player with no Mk II was sent contacts: " + facts);
                        helper.assertTrue(sent.get(3).count(SensorContactsPayload.class) == 0, "a wearer on no vessel was sent contacts: " + facts);
                        for (int wearer = 0; wearer < 2; wearer++) {
                            SensorContactsPayload last = sent.get(wearer).lastSent(SensorContactsPayload.class);
                            helper.assertTrue(last.reach() == Config.VESSEL_SENSOR_RANGE.get(), "the reach sent is not the sensor's: " + facts);
                            helper.assertTrue(last.far().stream().anyMatch(seen -> seen.id().equals(far.ship().getUniqueId())
                                    && seen.at().distanceTo(Vec3.atCenterOf(SHARED.east(FAR))) < 3 && Math.abs(seen.across() - 3) < 1.5 && !seen.rock()),
                                    "the far deck is not among them, at its place and 3 across: " + facts);
                            helper.assertTrue(last.far().stream().noneMatch(seen -> seen.id().equals(near.ship().getUniqueId())),
                                    "the near deck, which the client hears of, was sent too: " + facts);
                            helper.assertTrue(last.far().stream().noneMatch(seen -> seen.id().equals(carrier.ship().getUniqueId())),
                                    "the wearer's own vessel was sent: " + facts);
                        }
                        players.forEach(TestPlayers::remove);
                        near.remove(space);
                        carrier.remove(space);
                        far.remove(space);
                    })
                    .thenSucceed();
        }));
    }

    /**
     * The fuller sensor pays, though the other has the lower place and energy for some scans. Neither has a scan's: nothing is sent and the last energy, less than a scan's, stays.
     * Charged again, but with the Mk II taken off: no scan is made and nothing is paid.
     */
    @GameTest(template = "empty", timeoutTicks = 500, batch = "sensor_contacts")
    public static void aSensorWithoutPowerWidensNothingAndNobodyPaysForNoWearer(GameTestHelper helper) {
        ServerLevel space = space(helper);
        withDecks(helper, space, DRAINED, (carrier, far) -> {
            ServerPlayer wearer = aboard(helper, space, carrier, 0, true);
            TestPlayers.Recorder sent = TestPlayers.record(wearer, SensorContactsPayload.TYPE);
            VesselSensorBlockEntity first = sensor(helper, space, carrier, -2);
            VesselSensorBlockEntity second = sensor(helper, space, carrier, 2);
            int scan = Config.VESSEL_SENSOR_FE_PER_SCAN.get();
            int[] before = new int[1];
            helper.startSequence()
                    .thenWaitUntil(() -> PlotTicks.assertTicks(helper, space, "the first sensor", first.getBlockPos()))
                    .thenExecute(() -> {
                        charge(second);
                        while (first.spendScan()) {}
                        first.energy().receiveEnergy(3 * scan, false);
                        sent.clear();
                        before[0] = first.storedEnergy();
                    })
                    .thenIdle(2 * SensorContacts.EVERY_TICKS + 5)
                    .thenExecute(() -> {
                        helper.assertTrue(sent.count(SensorContactsPayload.class) >= 2 && second.storedEnergy() < second.energyCapacity(),
                                "the fuller sensor did not pay: sent " + sent.count(SensorContactsPayload.class) + ", it holds " + second.storedEnergy());
                        helper.assertTrue(first.storedEnergy() == before[0], "the emptier sensor paid too, or instead: " + first.storedEnergy() + " of " + before[0]);
                        while (first.spendScan()) {}
                        while (second.spendScan()) {}
                        first.energy().receiveEnergy(scan - 1, false);
                        sent.clear();
                    })
                    .thenIdle(2 * SensorContacts.EVERY_TICKS + 5)
                    .thenExecute(() -> {
                        helper.assertTrue(sent.count(SensorContactsPayload.class) == 0, "sensors without power still sent " + sent);
                        charge(first);
                        charge(second);
                    })
                    .thenIdle(SensorContacts.EVERY_TICKS + 5)
                    .thenExecute(() -> {
                        helper.assertTrue(sent.count(SensorContactsPayload.class) >= 1, "with power again nothing is sent");
                        HudLinks.removeToInventory(wearer);
                        helper.assertTrue(!HudLinks.drawsAr(wearer), "the Mk II did not come off");
                        sent.clear();
                        before[0] = first.storedEnergy() + second.storedEnergy();
                    })
                    .thenIdle(2 * SensorContacts.EVERY_TICKS + 5)
                    .thenExecute(() -> {
                        helper.assertTrue(sent.count(SensorContactsPayload.class) == 0 && first.storedEnergy() + second.storedEnergy() == before[0],
                                "with nobody wearing a Mk II a scan was made: sent " + sent + ", paid " + (before[0] - first.storedEnergy() - second.storedEnergy()));
                        TestPlayers.remove(wearer);
                        carrier.remove(space);
                        far.remove(space);
                    })
                    .thenSucceed();
        });
    }

    /**
     * The far deck is put away with its chunks: the wearer is still sent it, marked last seen, standing where it was, as wide as it was,
     * and nothing is loaded for it. Loaded again it is sent as one that is there; removed for good, it is sent no more.
     */
    @GameTest(template = "empty", timeoutTicks = 2400, batch = "sensor_contacts_away")
    public static void aVesselPutAwayIsSentAsLastSeenWhereItWas(GameTestHelper helper) {
        ServerLevel space = space(helper);
        withDecks(helper, space, AWAY, (carrier, far) -> {
            ServerPlayer wearer = aboard(helper, space, carrier, 0, true);
            TestPlayers.Recorder sent = TestPlayers.record(wearer, SensorContactsPayload.TYPE);
            VesselSensorBlockEntity sensor = sensor(helper, space, carrier, -2);
            UUID id = far.ship().getUniqueId();
            ChunkPos middle = new ChunkPos(AWAY.east(FAR));
            List<ChunkPos> chunks = ChunkPos.rangeClosed(middle, 1).toList();
            helper.startSequence()
                    .thenWaitUntil(() -> PlotTicks.assertTicks(helper, space, "the sensor", sensor.getBlockPos()))
                    .thenExecute(() -> charge(sensor))
                    .thenWaitUntil(() -> helper.assertTrue(told(sent, id) != null && !told(sent, id).lastSeen(), "the loaded far deck is not sent as one that is there: " + told(sent, id)))
                    .thenExecute(() -> chunks.forEach(chunk -> {
                        GameTestFilter.keepSaving(chunk.toLong());
                        space.setChunkForced(chunk.x, chunk.z, false);
                    }))
                    .thenWaitUntil(() -> {
                        charge(sensor);
                        helper.assertTrue(VesselReloads.loaded(space, id) == null && RestartTests.unloaded(space, middle), "the far deck is still loaded: " + RestartTests.heldBy(space, middle));
                    })
                    .thenExecute(sent::clear)
                    .thenIdle(2 * SensorContacts.EVERY_TICKS + 5)
                    .thenExecute(() -> {
                        SensorContactsPayload.Far away = told(sent, id);
                        VoidReclaimer.LOGGER.info("SENSORCONTACTS away {}", away);
                        helper.assertTrue(away != null && away.lastSeen(), "the deck that was put away is not sent as last seen: " + away);
                        helper.assertTrue(away.at().distanceTo(Vec3.atCenterOf(AWAY.east(FAR))) < 3 && Math.abs(away.across() - 3) < 1.5 && !away.rock() && away.velocity().equals(Vec3.ZERO),
                                "not where it was, as it was, at rest: " + away);
                        helper.assertTrue(VesselReloads.loaded(space, id) == null && RestartTests.unloaded(space, middle), "the sensor loaded what it saw");
                        chunks.forEach(chunk -> space.setChunkForced(chunk.x, chunk.z, true));
                    })
                    .thenWaitUntil(() -> {
                        charge(sensor);
                        helper.assertTrue(VesselReloads.loaded(space, id) != null, "the far deck has not come back");
                    })
                    .thenExecute(sent::clear)
                    .thenIdle(2 * SensorContacts.EVERY_TICKS + 5)
                    .thenExecute(() -> {
                        helper.assertTrue(told(sent, id) != null && !told(sent, id).lastSeen(), "the deck that came back is not sent as one that is there: " + told(sent, id));
                        helper.assertTrue(sent.lastSent(SensorContactsPayload.class).far().stream().filter(seen -> seen.id().equals(id)).count() == 1, "it is sent twice");
                        far.remove(space);
                        HeldDecks.removeShipsNear(space, AWAY.east(FAR), 12.0);
                    })
                    .thenIdle(SensorContacts.EVERY_TICKS + 5)
                    .thenExecute(sent::clear)
                    .thenIdle(2 * SensorContacts.EVERY_TICKS + 5)
                    .thenExecute(() -> {
                        helper.assertTrue(sent.count(SensorContactsPayload.class) >= 1 && told(sent, id) == null, "a deck removed for good is still sent: " + told(sent, id));
                        TestPlayers.remove(wearer);
                        carrier.remove(space);
                    })
                    .thenSucceed();
        });
    }

    /** What the last scan {@code sent} says of the vessel {@code id}, or null. */
    private static SensorContactsPayload.Far told(TestPlayers.Recorder sent, UUID id) {
        SensorContactsPayload last = sent.lastSent(SensorContactsPayload.class);
        return last == null ? null : last.far().stream().filter(seen -> seen.id().equals(id)).findFirst().orElse(null);
    }

    /** Loads the far deck's chunks, so a deck a failed test left put away is there to remove, and lets go of them. */
    @AfterBatch(batch = "sensor_contacts_away")
    public static void afterAway(ServerLevel level) {
        ServerLevel space = space(level);
        ChunkPos.rangeClosed(new ChunkPos(AWAY.east(FAR)), 1).forEach(chunk -> space.setChunkForced(chunk.x, chunk.z, true));
        afterContacts(level);
        ChunkPos.rangeClosed(new ChunkPos(AWAY.east(FAR)), 1).forEach(chunk -> space.setChunkForced(chunk.x, chunk.z, false));
    }

    /**
     * A wearer on a deck and one on the hull its swivel bearing turns, the only sensor on the deck: both are sent the far deck, and it is
     * one vessel's one scan a second.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "sensor_contacts")
    public static void joinedHullsShareOneSensorAndOneScan(GameTestHelper helper) {
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, JOINED, 1, () -> TestAreas.inEntityTickingArea(helper, space, JOINED.east(FAR), 1, () -> {
            HeldDecks.Deck far = HeldDecks.build(space, JOINED.east(FAR), 1, new Quaterniond(), (level, top) -> {});
            HeldDecks.Deck deck = HeldDecks.build(space, JOINED, 2, new Quaterniond(), (level, top) -> {
                level.setBlock(top.west(2), ModBlocks.VESSEL_SENSOR.get().defaultBlockState(), 3);
                level.setBlock(top, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("simulated", "swivel_bearing")).defaultBlockState()
                        .setValue(BlockStateProperties.FACING, Direction.UP), 3);
                level.setBlock(top.above(), Blocks.GOLD_BLOCK.defaultBlockState(), 3);
            });
            VesselSensorBlockEntity sensor = sensor(helper, space, deck, -2);
            Ships.entitiesOf(space, deck.ship()).stream().filter(SwivelBearingBlockEntity.class::isInstance).map(SwivelBearingBlockEntity.class::cast)
                    .findFirst().orElseThrow().assemble();
            List<ServerPlayer> players = new ArrayList<>();
            List<TestPlayers.Recorder> sent = new ArrayList<>();
            int[] before = new int[1];
            helper.startSequence()
                    .thenWaitUntil(() -> PlotTicks.assertTicks(helper, space, "the sensor", sensor.getBlockPos()))
                    .thenWaitUntil(() -> helper.assertTrue(turned(deck) != null, "the bearing turns no hull yet"))
                    .thenExecute(() -> {
                        players.add(aboard(helper, space, deck, -1, true));
                        ServerSubLevel turret = turned(deck);
                        players.add(aboard(helper, space, new HeldDecks.Deck(turret, turret.logicalPose().transformPositionInverse(Vec3.atCenterOf(JOINED.above(3)))), 0, true));
                        helper.assertTrue(Aboard.shipOf(players.get(0)) == deck.ship() && Aboard.shipOf(players.get(1)) == turret, "the wearers are not on the two hulls");
                        players.forEach(player -> sent.add(TestPlayers.record(player, SensorContactsPayload.TYPE)));
                        charge(sensor);
                        before[0] = sensor.storedEnergy();
                    })
                    .thenIdle(3 * SensorContacts.EVERY_TICKS)
                    .thenExecute(() -> {
                        int scans = sent.get(0).count(SensorContactsPayload.class);
                        int spent = before[0] - sensor.storedEnergy();
                        String facts = "sent to the wearer on the deck " + scans + ", on the turned hull " + sent.get(1).count(SensorContactsPayload.class) + "; spent " + spent
                                + " FE; last " + sent.get(1).lastSent(SensorContactsPayload.class);
                        VoidReclaimer.LOGGER.info("SENSORCONTACTS joined {}", facts);
                        helper.assertTrue(scans >= 2 && sent.get(1).count(SensorContactsPayload.class) == scans, "the two hulls do not share the sensor's scans: " + facts);
                        helper.assertTrue(spent == scans * Config.VESSEL_SENSOR_FE_PER_SCAN.get(), "two joined hulls paid for more than one vessel: " + facts);
                        helper.assertTrue(sent.get(1).lastSent(SensorContactsPayload.class).far().stream().map(SensorContactsPayload.Far::id).toList()
                                .contains(far.ship().getUniqueId()), "the far deck is not among them: " + facts);
                        players.forEach(TestPlayers::remove);
                        HeldDecks.removeShipsNear(space, JOINED, 12.0);
                        far.remove(space);
                    })
                    .thenSucceed();
        }));
    }

    /** The hull {@code deck}'s swivel bearing turns, or null. */
    private static ServerSubLevel turned(HeldDecks.Deck deck) {
        return SubLevelHelper.getConnectedChain(deck.ship()).stream().filter(hull -> hull != deck.ship()).map(ServerSubLevel.class::cast).findFirst().orElse(null);
    }

    /** No deck stays loaded, even after a failure. */
    @AfterBatch(batch = "sensor_contacts")
    public static void afterContacts(ServerLevel level) {
        ServerLevel space = space(level);
        for (BlockPos pos : List.of(SHARED, SHARED.south(NEAR), SHARED.east(FAR), DRAINED, DRAINED.east(FAR), AWAY, AWAY.east(FAR), JOINED, JOINED.east(FAR))) {
            HeldDecks.removeShipsNear(space, pos, 12.0);
        }
    }

    private interface Decks {
        void with(HeldDecks.Deck carrier, HeldDecks.Deck far);
    }

    /** A deck at {@code pos} with an empty Vessel Sensor at each end of its middle row, and a small bare one {@link #FAR} blocks east. */
    private static void withDecks(GameTestHelper helper, ServerLevel space, BlockPos pos, Decks then) {
        BlockPos away = pos.east(FAR);
        TestAreas.inEntityTickingArea(helper, space, pos, 1, () -> TestAreas.inEntityTickingArea(helper, space, away, 1, () -> {
            HeldDecks.Deck far = HeldDecks.build(space, away, 1, new Quaterniond(), (level, top) -> {});
            HeldDecks.Deck carrier = HeldDecks.build(space, pos, 2, new Quaterniond(), (level, top) -> {
                level.setBlock(top.west(2), ModBlocks.VESSEL_SENSOR.get().defaultBlockState(), 3);
                level.setBlock(top.east(2), ModBlocks.VESSEL_SENSOR.get().defaultBlockState(), 3);
            });
            then.with(carrier, far);
        }));
    }

    private static VesselSensorBlockEntity sensor(GameTestHelper helper, ServerLevel space, HeldDecks.Deck deck, int east) {
        BlockPos pos = BlockPos.containing(deck.top().add(0, 0.5, 0)).east(east);
        if (space.getBlockEntity(pos) instanceof VesselSensorBlockEntity sensor) {
            return sensor;
        }
        helper.fail("no Vessel Sensor aboard at " + pos.toShortString());
        throw new IllegalStateException();
    }

    private static ServerPlayer aboard(GameTestHelper helper, ServerLevel space, HeldDecks.Deck deck, double east, boolean mk2) {
        Vec3 at = deck.world(deck.local(east, 0, 0));
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.x, at.y, at.z);
        HeldDecks.heldAt(space, deck, player, deck.local(east, 0, 0));
        if (mk2) {
            fit(helper, player);
        }
        return player;
    }

    private static void fit(GameTestHelper helper, ServerPlayer player) {
        helper.assertTrue(HudLinks.fit(player, new ItemStack(ModItems.HUD_LINK_MK2.get())) == HudLinks.Fit.OK, "the test player's core took no Mk II");
    }

    private static void charge(VesselSensorBlockEntity sensor) {
        sensor.energy().receiveEnergy(Integer.MAX_VALUE, false);
    }

    private static ServerLevel space(GameTestHelper helper) {
        return space(helper.getLevel());
    }

    private static ServerLevel space(ServerLevel level) {
        return level.getServer().getLevel(ModDimensions.DEEP_SPACE);
    }
}
