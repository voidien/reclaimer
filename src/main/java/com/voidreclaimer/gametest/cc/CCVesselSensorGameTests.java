package com.voidreclaimer.gametest.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.cc.CCEventBridge;
import com.voidreclaimer.compat.cc.VesselSensorPeripheral;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.station.VesselSensorBlockEntity;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.PeripheralCapability;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/**
 * CC track, item 10: the Vessel Sensor is a peripheral CC finds through the block capability; its {@code scan()} lists the vessels around it,
 * nearest first, with their name, place, speed, size and mass, and leaves out the vessel it is built into. Each scan takes Forge Energy.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CCVesselSensorGameTests {
    private CCVesselSensorGameTests() {}

    /** Where {@link #aVesselSensorListsTheVesselsAroundItNearestFirst} lays its sensor, with its three decks around it. */
    private static final BlockPos LISTING_SPOT = new BlockPos(521_400, 80, 0);
    /** Where {@link #aListeningVesselSensorTellsOfVesselsComingAndGoing} lays its sensor, with its two decks around it. */
    private static final BlockPos COMING_SPOT = new BlockPos(526_000, 80, 0);
    /** How far from its sensor a test of this class looks for the decks it left: its farthest deck is 24 blocks away. */
    private static final double DECKS_REACH = 40;

    /**
     * Removes the decks a test of the batch did not get to remove, after a failure: left loaded, they stayed for the rest of the run
     * (three "Held deck" ships in the 11-30 batch log).
     */
    @AfterBatch(batch = "cc_vessel_sensor")
    public static void afterVesselSensors(ServerLevel level) {
        ServerLevel space = level.getServer().getLevel(ModDimensions.DEEP_SPACE);
        HeldDecks.removeShipsNear(space, LISTING_SPOT, DECKS_REACH);
        HeldDecks.removeShipsNear(space, COMING_SPOT, DECKS_REACH);
    }

    /** Fails the test if a ship is still loaded within {@link #DECKS_REACH} of {@code sensorPos}, naming each one. */
    private static void assertNoDecksLeft(GameTestHelper helper, ServerLevel level, BlockPos sensorPos) {
        var left = HeldDecks.shipsNear(level, sensorPos, DECKS_REACH);
        helper.assertTrue(left.isEmpty(), "the test left " + left.size() + " ships by its sensor: " + left.stream().map(ServerSubLevel::getName).toList());
    }

    private static Map<String, Object> contact(List<Map<String, Object>> scan, String id) {
        return scan.stream().filter(table -> id.equals(table.get("id"))).findFirst().orElse(null);
    }

    private static boolean near(Object value, double expected) {
        return value instanceof Double d && Math.abs(d - expected) < 1e-6;
    }

    /** Fills the Vessel Sensor at {@code pos} through the Forge Energy capability, as any energy mod would; false with no capability there. */
    public static boolean charge(Level level, BlockPos pos) {
        IEnergyStorage energy = level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, null);
        if (energy == null) {
            return false;
        }
        energy.receiveEnergy(Integer.MAX_VALUE, false);
        return true;
    }

    /** A scan that should not be refused; a refusal fails the test. */
    private static List<Map<String, Object>> scan(GameTestHelper helper, VesselSensorPeripheral sensor) {
        try {
            return sensor.scan();
        } catch (LuaException e) {
            helper.fail("the scan was refused: " + e.getMessage());
            return List.of();
        }
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = "cc_vessel_sensor")
    public static void aVesselSensorListsTheVesselsAroundItNearestFirst(GameTestHelper helper) {
        BlockPos sensorPos = LISTING_SPOT;
        TestAreas.inEntityTickingArea(helper, sensorPos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            // Three small decks: one 6 blocks west with a sensor of its own on top, one 12 east, one 24 south.
            HeldDecks.Deck own = HeldDecks.build(level, sensorPos.west(6), 1, new Quaterniond(),
                    (l, top) -> l.setBlock(top, ModBlocks.VESSEL_SENSOR.get().defaultBlockState(), 3));
            HeldDecks.Deck nearDeck = HeldDecks.build(level, sensorPos.east(12), 1, new Quaterniond(), (l, top) -> {});
            HeldDecks.Deck farDeck = HeldDecks.build(level, sensorPos.south(24), 2, new Quaterniond(), (l, top) -> {});
            level.setBlock(sensorPos, ModBlocks.VESSEL_SENSOR.get().defaultBlockState(), 3);
            helper.assertTrue(charge(level, sensorPos), "the Vessel Sensor takes no Forge Energy");

            helper.runAfterDelay(20, () -> {
                var found = level.getCapability(PeripheralCapability.get(), sensorPos, Direction.UP);
                helper.assertTrue(found instanceof VesselSensorPeripheral && "void_reclaimer:vessel_sensor".equals(found.getType()),
                        "CC finds no Vessel Sensor peripheral at " + sensorPos + ": " + found);
                for (String name : new String[] {"scan", "getRange"}) {
                    helper.assertTrue(Arrays.stream(VesselSensorPeripheral.class.getMethods()).anyMatch(m -> m.getName().equals(name) && m.isAnnotationPresent(LuaFunction.class)),
                            "the Vessel Sensor's " + name + " is not a Lua function");
                }
                VesselSensorPeripheral sensor = (VesselSensorPeripheral) found;
                helper.assertTrue(sensor.getRange() >= 24, "the sensor reaches " + sensor.getRange() + " blocks, less than the test's farthest deck");

                // From the world: the three decks, nearest first, each at the right offset.
                Vec3 from = Vec3.atCenterOf(sensorPos);
                List<Map<String, Object>> scan = scan(helper, sensor);
                helper.assertTrue(scan.size() == 3, "the scan lists " + scan.size() + " vessels, not the 3 decks: " + scan);
                helper.assertTrue(scan.get(0).get("id").equals(own.ship().getUniqueId().toString())
                                && scan.get(1).get("id").equals(nearDeck.ship().getUniqueId().toString())
                                && scan.get(2).get("id").equals(farDeck.ship().getUniqueId().toString()),
                        "the scan is not nearest first: " + scan);
                for (HeldDecks.Deck deck : new HeldDecks.Deck[] {own, nearDeck, farDeck}) {
                    Map<String, Object> table = contact(scan, deck.ship().getUniqueId().toString());
                    var at = deck.ship().logicalPose().position();
                    helper.assertTrue(near(table.get("x"), at.x() - from.x) && near(table.get("y"), at.y() - from.y) && near(table.get("z"), at.z() - from.z),
                            "the offset of " + table.get("name") + " is " + table.get("x") + ", " + table.get("y") + ", " + table.get("z") + " (x east, y up, z south), not "
                                    + (at.x() - from.x) + ", " + (at.y() - from.y) + ", " + (at.z() - from.z));
                    helper.assertTrue(near(table.get("distance"), Math.sqrt(Math.pow(at.x() - from.x, 2) + Math.pow(at.y() - from.y, 2) + Math.pow(at.z() - from.z, 2))),
                            "the distance of " + table.get("name") + " is " + table.get("distance"));
                    helper.assertTrue(deck.ship().getName().equals(table.get("name")), "the name is " + table.get("name") + ", not " + deck.ship().getName());
                    helper.assertTrue(table.get("speed") instanceof Double speed && speed < 0.5, "a deck at rest has speed " + table.get("speed"));
                    helper.assertTrue(table.get("mass") instanceof Double mass && mass > 0, "mass is " + table.get("mass"));
                }
                // The bigger deck is bigger: 5 across to the others' 3.
                Map<String, Object> big = contact(scan, farDeck.ship().getUniqueId().toString());
                Map<String, Object> small = contact(scan, nearDeck.ship().getUniqueId().toString());
                helper.assertTrue(big.get("sizeX") instanceof Double bigX && small.get("sizeX") instanceof Double smallX && bigX > smallX, "sizes: " + big.get("sizeX") + " and " + small.get("sizeX"));

                // From a sensor on a vessel: that vessel is left out, and the offsets are from where the vessel is.
                BlockPos aboard = BlockPos.containing(own.top().add(0, 0.5, 0));
                helper.assertTrue(level.getBlockState(aboard).is(ModBlocks.VESSEL_SENSOR.get()), "the test cannot find the sensor aboard the deck at " + aboard);
                Vec3 aboardFrom = Ships.worldCentre(level, aboard);
                helper.assertTrue(charge(level, aboard), "the Vessel Sensor aboard the deck takes no Forge Energy");
                List<Map<String, Object>> seen = scan(helper, new VesselSensorPeripheral(level, aboard));
                helper.assertTrue(seen.size() == 2 && contact(seen, own.ship().getUniqueId().toString()) == null,
                        "a sensor aboard a vessel lists it, or not the other two: " + seen);
                var nearAt = nearDeck.ship().logicalPose().position();
                Map<String, Object> nearSeen = contact(seen, nearDeck.ship().getUniqueId().toString());
                helper.assertTrue(nearSeen != null && near(nearSeen.get("x"), nearAt.x() - aboardFrom.x) && seen.get(0) == nearSeen,
                        "from aboard, the near deck is " + nearSeen + ", not at " + (nearAt.x() - aboardFrom.x) + " east and first: " + seen);

                level.removeBlock(sensorPos, false);
                for (HeldDecks.Deck deck : new HeldDecks.Deck[] {own, nearDeck, farDeck}) {
                    deck.remove(level);
                }
                assertNoDecksLeft(helper, level, sensorPos);
                helper.succeed();
            });
        });
    }

    /**
     * The owner's answer of 2026-11-14, "the Vessel Sensor needs power": a sensor without energy refuses a scan and says what it needs; fed
     * through the standard capability it takes energy up to its buffer and gives none back; each scan takes the config's cost, all or nothing;
     * and the energy is saved with the block.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "cc_vessel_sensor")
    public static void aVesselSensorNeedsPowerForEachScan(GameTestHelper helper) {
        BlockPos sensorPos = new BlockPos(523_400, 80, 0);
        TestAreas.inLoadedArea(helper, sensorPos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(sensorPos, ModBlocks.VESSEL_SENSOR.get().defaultBlockState(), 3);
            for (String name : new String[] {"getEnergy", "getEnergyCapacity", "getScanCost"}) {
                helper.assertTrue(Arrays.stream(VesselSensorPeripheral.class.getMethods()).anyMatch(m -> m.getName().equals(name) && m.isAnnotationPresent(LuaFunction.class)),
                        "the Vessel Sensor's " + name + " is not a Lua function");
            }
            VesselSensorPeripheral sensor = new VesselSensorPeripheral(level, sensorPos);
            int cost = sensor.getScanCost();
            int capacity = sensor.getEnergyCapacity();
            helper.assertTrue(cost > 0 && capacity >= 2 * cost, "the test needs a scan cost and room for two scans: " + cost + " of " + capacity);
            String refused = refusal(sensor);
            helper.assertTrue(("Out of power: a scan takes " + cost + " FE, 0 stored").equals(refused), "a sensor with no energy: " + refused);

            IEnergyStorage energy = level.getCapability(Capabilities.EnergyStorage.BLOCK, sensorPos, null);
            helper.assertTrue(energy != null && energy.canReceive() && !energy.canExtract(), "the sensor's Forge Energy capability: " + energy);
            int fed = energy.receiveEnergy(cost + cost / 2, false);
            helper.assertTrue(fed == cost + cost / 2 && sensor.getEnergy() == fed, "fed " + fed + ", the sensor holds " + sensor.getEnergy());
            helper.assertTrue(energy.extractEnergy(cost, false) == 0 && sensor.getEnergy() == fed, "energy came back out of the sensor");
            helper.assertTrue(refusal(sensor) == null, "a sensor with the energy for a scan refused it: " + refusal(sensor));
            helper.assertTrue(sensor.getEnergy() == cost / 2, "after one scan the sensor holds " + sensor.getEnergy() + ", not " + (cost / 2));
            String short1 = refusal(sensor);
            helper.assertTrue(("Out of power: a scan takes " + cost + " FE, " + (cost / 2) + " stored").equals(short1) && sensor.getEnergy() == cost / 2,
                    "a sensor with less than a scan's energy: " + short1 + ", holding " + sensor.getEnergy());

            helper.assertTrue(energy.receiveEnergy(Integer.MAX_VALUE, false) == capacity - cost / 2 && sensor.getEnergy() == capacity,
                    "the sensor took more than its buffer: " + sensor.getEnergy() + " of " + capacity);
            VesselSensorBlockEntity block = (VesselSensorBlockEntity) level.getBlockEntity(sensorPos);
            CompoundTag saved = block.saveWithoutMetadata(level.registryAccess());
            VesselSensorBlockEntity loaded = new VesselSensorBlockEntity(sensorPos, block.getBlockState());
            loaded.loadWithComponents(saved, level.registryAccess());
            helper.assertTrue(loaded.storedEnergy() == capacity, "the saved sensor came back with " + loaded.storedEnergy() + " FE, not " + capacity);

            level.removeBlock(sensorPos, false);
            helper.succeed();
        });
    }

    /** The message a refused scan gives, or null when the scan ran. */
    private static String refusal(VesselSensorPeripheral sensor) {
        try {
            sensor.scan();
            return null;
        } catch (LuaException e) {
            return e.getMessage();
        }
    }

    /** The events {@code computer} was given about the vessel {@code id}, each {@code {event, side, id, ...}}. */
    private static List<Object[]> about(CCPeripheralGameTests.TestComputer computer, String id) {
        return computer.events.stream().filter(event -> event.length > 2 && id.equals(event[2])).toList();
    }

    /**
     * The owner's answer of 2026-11-14, "a {@code listen()} event for vessels coming into range": a listening sensor checks once a second for a
     * scan's energy and tells its computer of a vessel that came into reach (its id, name and distance) and of one that is gone (id and name),
     * not of the one that was there when it began to listen; a computer that stopped listening is told nothing; and a sensor without the
     * energy for a check says so once, not at every check.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "cc_vessel_sensor")
    public static void aListeningVesselSensorTellsOfVesselsComingAndGoing(GameTestHelper helper) {
        BlockPos sensorPos = COMING_SPOT;
        TestAreas.inEntityTickingArea(helper, sensorPos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            HeldDecks.Deck there = HeldDecks.build(level, sensorPos.west(8), 1, new Quaterniond(), (l, top) -> {});
            level.setBlock(sensorPos, ModBlocks.VESSEL_SENSOR.get().defaultBlockState(), 3);
            helper.assertTrue(charge(level, sensorPos), "the Vessel Sensor takes no Forge Energy");
            BlockPos emptyPos = sensorPos.north(3);
            level.setBlock(emptyPos, ModBlocks.VESSEL_SENSOR.get().defaultBlockState(), 3);
            VesselSensorPeripheral sensor = new VesselSensorPeripheral(level, sensorPos);
            VesselSensorPeripheral empty = new VesselSensorPeripheral(level, emptyPos);
            CCPeripheralGameTests.TestComputer computer = new CCPeripheralGameTests.TestComputer("top");
            CCPeripheralGameTests.TestComputer starved = new CCPeripheralGameTests.TestComputer("left");
            int full = sensor.getEnergy();
            helper.assertTrue(sensor.listen(computer) && !sensor.listen(computer), "listen answers true once, then false");
            helper.assertTrue(empty.listen(starved), "listening to a sensor with no energy");
            helper.assertTrue(sensor.getEnergy() == full, "listening took " + (full - sensor.getEnergy()) + " FE: only the checks take energy");
            String thereId = there.ship().getUniqueId().toString();

            helper.runAfterDelay(45, () -> {
                helper.assertTrue(about(computer, thereId).isEmpty(), "the vessel that was in reach when the computer began to listen was told: " + about(computer, thereId).stream().map(Arrays::toString).toList());
                int spent = full - sensor.getEnergy();
                helper.assertTrue(spent >= 2 * sensor.getScanCost() && spent % sensor.getScanCost() == 0,
                        "in 45 ticks the checks took " + spent + " FE, not two or more scans' worth (" + sensor.getScanCost() + " each)");
                helper.assertTrue(starved.events.size() == 1 && CCEventBridge.VESSEL_SENSOR_UNPOWERED.equals(starved.events.get(0)[0])
                                && Integer.valueOf(sensor.getScanCost()).equals(starved.events.get(0)[2]) && Integer.valueOf(0).equals(starved.events.get(0)[3]),
                        "a sensor with no energy tells, once, what a check takes and what it has: " + starved.events.stream().map(Arrays::toString).toList());

                HeldDecks.Deck comes = HeldDecks.build(level, sensorPos.east(12), 1, new Quaterniond(), (l, top) -> {});
                String comesId = comes.ship().getUniqueId().toString();
                helper.runAfterDelay(45, () -> {
                    List<Object[]> entered = about(computer, comesId);
                    var at = comes.ship().logicalPose().position();
                    double away = Vec3.atCenterOf(sensorPos).distanceTo(new Vec3(at.x(), at.y(), at.z()));
                    helper.assertTrue(entered.size() == 1 && CCEventBridge.VESSEL_ENTERED.equals(entered.get(0)[0]) && "top".equals(entered.get(0)[1])
                                    && comes.ship().getName().equals(entered.get(0)[3]) && entered.get(0)[4] instanceof Double d && Math.abs(d - away) < 0.5,
                            "the vessel that came in is told once, with its name and distance (" + away + "): " + entered.stream().map(Arrays::toString).toList());

                    SubLevelContainer.getContainer(level).removeSubLevel(there.ship(), SubLevelRemovalReason.REMOVED);
                    helper.runAfterDelay(45, () -> {
                        List<Object[]> left = about(computer, thereId);
                        helper.assertTrue(left.size() == 1 && CCEventBridge.VESSEL_LEFT.equals(left.get(0)[0]) && there.ship().getName().equals(left.get(0)[3]),
                                "the vessel that is gone is told once, with its name: " + left.stream().map(Arrays::toString).toList());
                        helper.assertTrue(about(computer, comesId).size() == 1, "the vessel that stayed is told again");
                        helper.assertTrue(starved.events.size() == 1, "the sensor with no energy told it again: " + starved.events.size() + " events");

                        helper.assertTrue(sensor.stopListening(computer) && !sensor.stopListening(computer), "stopListening answers true once, then false");
                        int quiet = computer.events.size();
                        int left0 = sensor.getEnergy();
                        SubLevelContainer.getContainer(level).removeSubLevel(comes.ship(), SubLevelRemovalReason.REMOVED);
                        helper.runAfterDelay(45, () -> {
                            helper.assertTrue(computer.events.size() == quiet, "a computer that stopped listening was told " + (computer.events.size() - quiet) + " events");
                            helper.assertTrue(sensor.getEnergy() == left0, "a sensor nobody listens to took " + (left0 - sensor.getEnergy()) + " FE");
                            empty.stopListening(starved);
                            level.removeBlock(sensorPos, false);
                            level.removeBlock(emptyPos, false);
                            assertNoDecksLeft(helper, level, sensorPos);
                            helper.succeed();
                        });
                    });
                });
            });
        });
    }
}
