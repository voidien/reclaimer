package com.voidreclaimer.compat.cc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.station.VesselContacts;
import java.util.List;
import java.util.Map;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class VesselReadingsTest {
    private static final Vec3 SENSOR = new Vec3(100.5, 64.5, -20.5);

    private static VesselContacts.Contact vessel(String id, String name, Vec3 at, Vec3 velocity) {
        return new VesselContacts.Contact(id, name, at, velocity, new Vec3(3, 1, 5), 120.0);
    }

    @Test
    void aContactIsAnOffsetFromTheSensorWithItsSpeedSizeAndMass() {
        Vec3 at = SENSOR.add(30, -4, 10);
        List<Map<String, Object>> out = VesselReadings.contacts(List.of(vessel("a", "Tug", at, new Vec3(3, 0, 4))), SENSOR, 512);
        assertEquals(1, out.size());
        Map<String, Object> tug = out.get(0);
        assertEquals("a", tug.get("id"));
        assertEquals("Tug", tug.get("name"));
        assertEquals(30.0, (Double) tug.get("x"), 1e-9);
        assertEquals(-4.0, (Double) tug.get("y"), 1e-9);
        assertEquals(10.0, (Double) tug.get("z"), 1e-9);
        assertEquals(3.0, (Double) tug.get("vx"), 1e-9);
        assertEquals(4.0, (Double) tug.get("vz"), 1e-9);
        assertEquals(5.0, (Double) tug.get("speed"), 1e-9);
        assertEquals(Math.sqrt(30 * 30 + 16 + 100), (Double) tug.get("distance"), 1e-9);
        assertEquals(3.0, (Double) tug.get("sizeX"), 1e-9);
        assertEquals(1.0, (Double) tug.get("sizeY"), 1e-9);
        assertEquals(5.0, (Double) tug.get("sizeZ"), 1e-9);
        assertEquals(120.0, (Double) tug.get("mass"), 1e-9);
    }

    /** The owner's answer of 2026-11-14, "a docked flag from the clamp": a station tells what is docked at it; a vessel with nothing does not. */
    @Test
    void aContactTellsWhatIsDockedAtIt() {
        VesselContacts.Contact station = new VesselContacts.Contact("s", "Base", SENSOR.add(10, 0, 0), Vec3.ZERO, new Vec3(9, 3, 9), 900.0,
                List.of("Tug", ""));
        List<Map<String, Object>> out = VesselReadings.contacts(List.of(station, vessel("v", "Free", SENSOR.add(20, 0, 0), Vec3.ZERO)), SENSOR, 512);
        assertEquals(2, out.size());
        assertEquals(Boolean.TRUE, out.get(0).get("docked"), "a station with vessels at its clamps is not flagged docked");
        assertEquals(List.of("Tug", ""), out.get(0).get("dockedNames"), "the names of what is docked, an unnamed one as empty");
        assertEquals(Boolean.FALSE, out.get(1).get("docked"), "a vessel with nothing docked is flagged docked");
        assertEquals(List.of(), out.get(1).get("dockedNames"));
    }

    /** The balance view's {@code comX}, {@code comY}, {@code comZ}: the centre of mass as an offset from the sensor, left out when unknown. */
    @Test
    void aContactsCentreOfMassIsAnOffsetFromTheSensorAndLeftOutWhenUnknown() {
        VesselContacts.Contact known = new VesselContacts.Contact("k", "Known", SENSOR.add(10, 0, 0), Vec3.ZERO, new Vec3(3, 1, 5), 120.0,
                List.of(), SENSOR.add(11.25, -2, 3.5));
        List<Map<String, Object>> out = VesselReadings.contacts(List.of(known, vessel("u", "Unknown", SENSOR.add(20, 0, 0), Vec3.ZERO)), SENSOR, 512);
        assertEquals(11.25, (Double) out.get(0).get("comX"), 1e-9);
        assertEquals(-2.0, (Double) out.get(0).get("comY"), 1e-9);
        assertEquals(3.5, (Double) out.get(0).get("comZ"), 1e-9);
        assertTrue(!out.get(1).containsKey("comX") && !out.get(1).containsKey("comY") && !out.get(1).containsKey("comZ"),
                "a vessel with no centre worked out has com fields: " + out.get(1));
    }

    @Test
    void contactsComeNearestFirstAndOnlyThoseInRange() {
        List<VesselContacts.Contact> all = List.of(
                vessel("far", "Far", SENSOR.add(0, 0, 300), Vec3.ZERO),
                vessel("edge", "Edge", SENSOR.add(100, 0, 0), Vec3.ZERO),
                vessel("near", "Near", SENSOR.add(0, 7, 0), Vec3.ZERO),
                vessel("beyond", "Beyond", SENSOR.add(100.01, 0, 0), Vec3.ZERO));
        List<Map<String, Object>> out = VesselReadings.contacts(all, SENSOR, 100);
        assertEquals(List.of("near", "edge"), out.stream().map(table -> table.get("id")).toList());
        assertTrue(VesselReadings.contacts(all, SENSOR, 5).isEmpty());
    }

    @Test
    void twoAtTheSameDistanceKeepAFixedOrderAndAnUnnamedVesselHasAnEmptyName() {
        Vec3 east = SENSOR.add(10, 0, 0);
        Vec3 west = SENSOR.add(-10, 0, 0);
        List<Map<String, Object>> out = VesselReadings.contacts(List.of(vessel("b", "", east, Vec3.ZERO), vessel("a", "", west, Vec3.ZERO)), SENSOR, 50);
        assertEquals(List.of("a", "b"), out.stream().map(table -> table.get("id")).toList());
        assertEquals("", out.get(0).get("name"));
    }

    @Test
    void aListeningSensorTellsWhoCameInNearestFirstAndWhoLeftAndNotWhoStayed() {
        Map<String, String> before = new java.util.LinkedHashMap<>();
        before.put("stays", "Hauler");
        before.put("goes", "Tug");
        before.put("goes too", "");
        Map<String, String> now = new java.util.LinkedHashMap<>();
        now.put("near", "Scout");
        now.put("stays", "Hauler renamed");
        now.put("far", "");
        VesselReadings.Changes changes = VesselReadings.changes(before, now);
        assertEquals(List.of("near", "far"), changes.entered(), "in the new check's order, nearest first");
        assertEquals(List.of("goes", "goes too"), changes.left());
        assertTrue(VesselReadings.changes(now, now).none(), "the same vessels: nothing to tell");
        assertEquals(List.of("near", "stays", "far"), VesselReadings.changes(Map.of(), now).entered(), "from nothing, every vessel came in");
        assertEquals(List.of(), VesselReadings.changes(before, Map.of()).entered());
    }
}
