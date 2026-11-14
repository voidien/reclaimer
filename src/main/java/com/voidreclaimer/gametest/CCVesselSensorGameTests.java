package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.cc.VesselSensorPeripheral;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.Ships;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.PeripheralCapability;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/**
 * CC track, item 10: the Vessel Sensor, a plain block, is a peripheral CC finds through the block capability; its {@code scan()} lists the
 * vessels around it, nearest first, with their name, place, speed, size and mass, and leaves out the vessel it is built into.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CCVesselSensorGameTests {
    private CCVesselSensorGameTests() {}

    private static Map<String, Object> contact(List<Map<String, Object>> scan, String id) {
        return scan.stream().filter(table -> id.equals(table.get("id"))).findFirst().orElse(null);
    }

    private static boolean near(Object value, double expected) {
        return value instanceof Double d && Math.abs(d - expected) < 1e-6;
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = "cc_vessel_sensor")
    public static void aVesselSensorListsTheVesselsAroundItNearestFirst(GameTestHelper helper) {
        BlockPos sensorPos = new BlockPos(521_400, 80, 0);
        NaniteGameTests.inEntityTickingArea(helper, sensorPos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            // Three small decks: one 6 blocks west with a sensor of its own on top, one 12 east, one 24 south.
            HeldDecks.Deck own = HeldDecks.build(level, sensorPos.west(6), 1, new Quaterniond(),
                    (l, top) -> l.setBlock(top, ModBlocks.VESSEL_SENSOR.get().defaultBlockState(), 3));
            HeldDecks.Deck nearDeck = HeldDecks.build(level, sensorPos.east(12), 1, new Quaterniond(), (l, top) -> {});
            HeldDecks.Deck farDeck = HeldDecks.build(level, sensorPos.south(24), 2, new Quaterniond(), (l, top) -> {});
            level.setBlock(sensorPos, ModBlocks.VESSEL_SENSOR.get().defaultBlockState(), 3);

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
                List<Map<String, Object>> scan = sensor.scan();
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
                List<Map<String, Object>> seen = new VesselSensorPeripheral(level, aboard).scan();
                helper.assertTrue(seen.size() == 2 && contact(seen, own.ship().getUniqueId().toString()) == null,
                        "a sensor aboard a vessel lists it, or not the other two: " + seen);
                var nearAt = nearDeck.ship().logicalPose().position();
                Map<String, Object> nearSeen = contact(seen, nearDeck.ship().getUniqueId().toString());
                helper.assertTrue(nearSeen != null && near(nearSeen.get("x"), nearAt.x() - aboardFrom.x) && seen.get(0) == nearSeen,
                        "from aboard, the near deck is " + nearSeen + ", not at " + (nearAt.x() - aboardFrom.x) + " east and first: " + seen);

                level.removeBlock(sensorPos, false);
                helper.succeed();
            });
        });
    }
}
