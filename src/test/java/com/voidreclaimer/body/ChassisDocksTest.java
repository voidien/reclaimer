package com.voidreclaimer.body;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.voidreclaimer.api.body.Chassis;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/**
 * The modular body's pairs (the Modular Body page, row {@code n1119k-body-pairs}, answered as recommended 2026-11-19): which chassis a
 * body docks into, as data on the bigger chassis.
 */
class ChassisDocksTest {
    @Test
    void theMechTakesTheDroneAndTheBigBodiesTakeTheMech() {
        Map<Chassis, List<ResourceKey<Chassis>>> pairs = Map.of(
                BuiltinBodies.CHASSIS.get(BuiltinBodies.DRONE), List.of(),
                BuiltinBodies.CHASSIS.get(BuiltinBodies.DIVER), List.of(),
                BuiltinBodies.CHASSIS.get(BuiltinBodies.MECH), List.of(BuiltinBodies.DRONE),
                TestBigBodies.FREIGHTER.chassis, List.of(BuiltinBodies.MECH),
                TestBigBodies.SKIFF.chassis, List.of(BuiltinBodies.MECH),
                TestBigBodies.LEVIATHAN.chassis, List.of(BuiltinBodies.MECH),
                BuiltinBodies.CHASSIS.get(BuiltinBodies.COLOSSUS), List.of(BuiltinBodies.MECH));
        pairs.forEach((chassis, docks) -> assertEquals(docks, chassis.docks(), chassis.sizeClass().location().toString()));
        Chassis freighter = TestBigBodies.FREIGHTER.chassis;
        assertTrue(BuiltinBodies.CHASSIS.values().stream().noneMatch(chassis -> chassis.takes(BuiltinBodies.DIVER)), "a Diver rides in no other body");
        assertTrue(freighter.takes(BuiltinBodies.MECH));
        assertFalse(freighter.takes(BuiltinBodies.DRONE), "a Drone docks into a Mech, not straight into a freighter");
        assertFalse(BuiltinBodies.CHASSIS.get(BuiltinBodies.COLOSSUS).takes(BuiltinBodies.DRONE), "a Drone docks into a Mech, not straight into a Colossus");
        assertFalse(BuiltinBodies.CHASSIS.get(BuiltinBodies.DRONE).takes(BuiltinBodies.DRONE), "nothing docks into a Drone");
    }

    @Test
    void thePairsRoundTripAndAFileWithoutThemTakesNone() {
        Chassis freighter = TestBigBodies.FREIGHTER.chassis;
        var json = Chassis.CODEC.encodeStart(JsonOps.INSTANCE, freighter).getOrThrow().getAsJsonObject();
        assertEquals("void_reclaimer:mech", json.getAsJsonArray("docks").get(0).getAsString());
        assertEquals(freighter.docks(), parse(json.toString()).docks());

        var drone = Chassis.CODEC.encodeStart(JsonOps.INSTANCE, BuiltinBodies.CHASSIS.get(BuiltinBodies.DRONE)).getOrThrow().getAsJsonObject();
        assertFalse(drone.has("docks"), "no docks key for a chassis that takes none, so existing files stay as they are");
        assertEquals(List.of(), parse(drone.toString()).docks(), "a chassis file with no docks key takes none");
    }

    @Test
    void aBareIdIsOursAndAnUnknownOneIsKeptAndMatchesNothing() {
        var json = Chassis.CODEC.encodeStart(JsonOps.INSTANCE, BuiltinBodies.CHASSIS.get(BuiltinBodies.DRONE)).getOrThrow().getAsJsonObject();
        var list = new com.google.gson.JsonArray();
        list.add("mech");
        list.add("some_addon:walker");
        json.add("docks", list);
        Chassis parsed = parse(json.toString());
        assertTrue(parsed.takes(BuiltinBodies.MECH), "a bare id is in our namespace");
        ResourceKey<Chassis> walker = ResourceKey.create(VoidReclaimerRegistries.CHASSIS, ResourceLocation.fromNamespaceAndPath("some_addon", "walker"));
        assertEquals(List.of(BuiltinBodies.MECH, walker), parsed.docks(), "an id no chassis has is kept as written");
        assertFalse(parsed.takes(BuiltinBodies.DRONE));
    }

    @Test
    void theOldConstructorTakesNone() {
        Chassis mech = BuiltinBodies.CHASSIS.get(BuiltinBodies.MECH);
        Chassis old = new Chassis(mech.sizeClass(), mech.coreSocket(), mech.sockets(), mech.name(), mech.cockpit(), mech.walks(),
                mech.trim(), mech.basicBody());
        assertEquals(List.of(), old.docks());
        assertEquals(List.of(BuiltinBodies.DRONE), old.withDocks(List.of(BuiltinBodies.DRONE)).withWalks(false).docks(), "a with... keeps the pairs");
    }

    private static Chassis parse(String json) {
        return Chassis.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).getOrThrow();
    }
}
