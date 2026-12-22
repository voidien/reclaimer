package com.voidreclaimer.compat.cc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.BodyStats;
import com.voidreclaimer.api.body.FlightStats;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.TestBigBodies;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.dust.DustKinds;
import com.voidreclaimer.energy.EnergyData;
import com.voidreclaimer.space.GravityAt;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class CortexReadingsTest {
    private static final List<net.minecraft.resources.ResourceLocation> ORDER =
            List.of(DustKinds.METALLIC, DustKinds.SILICATE, DustKinds.ICE, DustKinds.CARBON);

    private static BodyStats stats(float mass, float massBudget, FlightStats flight) {
        return new BodyStats(TestBigBodies.FREIGHTER.chassis.sizeClass(), 2.0, 3, mass, massBudget, 2, flight, 1f, 500f, 0f, 24f, 0f, 1f, 2, 40f, 0f, 0f, 0f, 0f);
    }

    @Test
    void energyReadsWhatTheMeterCountsAndTheFraction() {
        Map<String, Object> out = CortexReadings.energy(new EnergyData(250f, 1000f, false));
        assertEquals(250.0, (Double) out.get("energy"), 1e-9);
        assertEquals(1000.0, (Double) out.get("capacity"), 1e-9);
        assertEquals(0.25, (Double) out.get("fraction"), 1e-9);
        assertEquals(false, out.get("lowPower"));
        assertEquals(true, CortexReadings.energy(new EnergyData(0f, 1000f, true)).get("lowPower"));
    }

    @Test
    void dustReadsEveryKindInOrderAndZeroForOneItHoldsNone() {
        Map<String, Object> out = CortexReadings.dust(DustData.of(30f, 0f, 12.5f, 0f), ORDER, 200f);
        @SuppressWarnings("unchecked")
        Map<String, Object> kinds = (Map<String, Object>) out.get("kinds");
        assertEquals(List.of("void_reclaimer:metallic", "void_reclaimer:silicate", "void_reclaimer:ice", "void_reclaimer:carbon"),
                List.copyOf(kinds.keySet()), "every registered kind is there, in the registry's order");
        assertEquals(30.0, (Double) kinds.get("void_reclaimer:metallic"), 1e-9);
        assertEquals(0.0, (Double) kinds.get("void_reclaimer:silicate"), 1e-9);
        assertEquals(12.5, (Double) kinds.get("void_reclaimer:ice"), 1e-9);
        assertEquals(42.5, (Double) out.get("total"), 1e-9);
        assertEquals(200.0, (Double) out.get("capacity"), 1e-9);
    }

    @Test
    void dustOfAKindThatIsNoLongerRegisteredIsKeptAfterTheOthers() {
        var gone = VoidReclaimer.id("gone_dust");
        DustData held = DustData.of(1f, 0f, 0f, 0f).with(gone, 7f);
        @SuppressWarnings("unchecked")
        Map<String, Object> kinds = (Map<String, Object>) CortexReadings.dust(held, ORDER, 100f).get("kinds");
        assertEquals(7.0, (Double) kinds.get("void_reclaimer:gone_dust"), 1e-9, "an unknown kind is kept, not dropped");
        assertEquals("void_reclaimer:gone_dust", List.copyOf(kinds.keySet()).get(ORDER.size()));
    }

    @Test
    void positionIsThePlainThreeNumbers() {
        Map<String, Object> out = CortexReadings.position(new Vec3(12.5, -40.0, 3.25));
        assertEquals(Map.of("x", 12.5, "y", -40.0, "z", 3.25), out);
    }

    @Test
    void theBodyReadsItsSizeMassAndHandlingInBlocksAndSeconds() {
        // 0.1 blocks/tick top speed is 2 blocks/s; a thrust of 0.01 on mass 5 is 0.002 blocks/tick^2, 0.8 blocks/s^2.
        Map<String, Object> out = CortexReadings.body(stats(5f, 8f, new FlightStats(5.0, 0.01, 0.01, 0.1)));
        assertEquals("void_reclaimer_test:freighter", out.get("size"));
        assertEquals(2.0, (Double) out.get("scale"), 1e-9);
        assertEquals(5.0, (Double) out.get("mass"), 1e-9);
        assertEquals(8.0, (Double) out.get("massBudget"), 1e-9);
        assertEquals(false, out.get("overloaded"));
        assertEquals(2, out.get("coreTier"));
        assertEquals(24.0, (Double) out.get("maxHealth"), 1e-9);
        assertEquals(500.0, (Double) out.get("energyCapacity"), 1e-9);
        assertEquals(40.0, (Double) out.get("dustCapacity"), 1e-9);
        assertEquals(27, out.get("slots"), "two rows beyond the hotbar is 27 slots");
        assertEquals(2.0, (Double) out.get("maxSpeed"), 1e-9);
        assertEquals(0.8, (Double) out.get("acceleration"), 1e-9);
    }

    @Test
    void aFrameWithABodyDockedNamesItsSizeAndOneWithoutLeavesItOut() {
        Map<String, Object> docked = CortexReadings.body(stats(5f, 8f, null), VoidReclaimer.id("drone"));
        assertEquals("void_reclaimer:drone", docked.get("docked"));
        assertFalse(CortexReadings.body(stats(5f, 8f, null)).containsKey("docked"), "a body with nothing docked has no docked key");
    }

    @Test
    void theBodyReadingSaysWhetherACoreCarriesAHudLink() {
        assertEquals(Boolean.TRUE, CortexReadings.body(stats(5f, 8f, null), null, true).get("hudLink"));
        assertEquals(Boolean.FALSE, CortexReadings.body(stats(5f, 8f, null), null, false).get("hudLink"));
        assertEquals(Boolean.FALSE, CortexReadings.body(stats(5f, 8f, null)).get("hudLink"), "with no Link the key is there, false");
    }

    @Test
    void aBodyOverItsMassBudgetSaysSo() {
        assertTrue((Boolean) CortexReadings.body(stats(9f, 8f, new FlightStats(9.0, 0.01, 0.01, 0.1))).get("overloaded"));
        assertFalse((Boolean) CortexReadings.body(stats(8f, 8f, new FlightStats(8.0, 0.01, 0.01, 0.1))).get("overloaded"));
    }

    @Test
    void aBodyWithoutFlightStatsReadsZeroSpeedNotAnError() {
        Map<String, Object> out = CortexReadings.body(stats(5f, 8f, null));
        assertEquals(0.0, (Double) out.get("maxSpeed"), 1e-9);
        assertEquals(0.0, (Double) out.get("acceleration"), 1e-9);
    }

    @Test
    void thePartsAreNamedByItemIdAndSortedSoTwoReadingsOfOneBodyAreTheSame() {
        Map<String, ResourceLocation> sections = new LinkedHashMap<>();
        sections.put("tail", VoidReclaimer.id("tail_section"));
        sections.put("neck", VoidReclaimer.id("core_section"));
        Map<BodyData.Mount, ResourceLocation> modules = new LinkedHashMap<>();
        modules.put(new BodyData.Mount("tail", ModuleKind.THRUSTER, 1), VoidReclaimer.id("thruster_b"));
        modules.put(new BodyData.Mount("neck", ModuleKind.TOOL, 0), VoidReclaimer.id("drill"));
        modules.put(new BodyData.Mount("tail", ModuleKind.THRUSTER, 0), VoidReclaimer.id("thruster_a"));
        modules.put(new BodyData.Mount("neck", ModuleKind.CORE, 0), VoidReclaimer.id("core_mk1"));
        Map<String, Object> out = CortexReadings.parts("neck", sections, modules, 2);
        assertEquals("neck", out.get("coreSocket"));
        assertEquals(2, out.get("activeTool"));
        @SuppressWarnings("unchecked")
        Map<String, Object> shown = (Map<String, Object>) out.get("sections");
        assertEquals(List.of("neck", "tail"), List.copyOf(shown.keySet()), "sections are sorted by socket");
        assertEquals("void_reclaimer:core_section", shown.get("neck"));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> fitted = (List<Map<String, Object>>) out.get("modules");
        assertEquals(List.of(
                Map.of("socket", "neck", "kind", "core", "index", 0, "item", "void_reclaimer:core_mk1"),
                Map.of("socket", "neck", "kind", "tool", "index", 0, "item", "void_reclaimer:drill"),
                Map.of("socket", "tail", "kind", "thruster", "index", 0, "item", "void_reclaimer:thruster_a"),
                Map.of("socket", "tail", "kind", "thruster", "index", 1, "item", "void_reclaimer:thruster_b")), fitted,
                "modules are sorted by socket, then kind, then index");
    }

    @Test
    void anEmptyBodyHasNoSectionsAndNoModulesButTheKeysAreThere() {
        Map<String, Object> out = CortexReadings.parts("", Map.of(), Map.of(), 0);
        assertEquals("", out.get("coreSocket"));
        assertEquals(Map.of(), out.get("sections"));
        assertEquals(List.of(), out.get("modules"));
        assertEquals(0, out.get("activeTool"));
    }

    private static final double G = com.voidreclaimer.space.GravityField.NORMAL;

    @Test
    void nothingPullingReadsZeroAndNoSources() {
        Map<String, Object> table = CortexReadings.gravity(GravityAt.Reading.NONE);
        assertEquals(0.0, table.get("x"));
        assertEquals(0.0, table.get("y"));
        assertEquals(0.0, table.get("z"));
        assertEquals(0.0, table.get("value"));
        assertEquals(List.of(), table.get("sources"));
    }

    @Test
    void theTotalAndEachSourceAreInSharesOfNormalGravity() {
        GravityAt.Reading reading = GravityAt.sum(List.of(new GravityAt.Source(GravityAt.FIELD, "", new Vec3(0.0, -0.3 * G, 0.0)),
                new GravityAt.Source(GravityAt.SPIN, "ship-id", new Vec3(0.4 * G, 0.0, 0.0))));
        Map<String, Object> table = CortexReadings.gravity(reading);
        assertEquals(0.4, (double) table.get("x"), 1.0E-12);
        assertEquals(-0.3, (double) table.get("y"), 1.0E-12);
        assertEquals(0.5, (double) table.get("value"), 1.0E-12);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> sources = (List<Map<String, Object>>) table.get("sources");
        assertEquals(2, sources.size());
        assertEquals("field", sources.get(0).get("kind"));
        assertEquals("", sources.get(0).get("from"));
        assertEquals(0.3, (double) sources.get(0).get("value"), 1.0E-12);
        assertEquals("spin", sources.get(1).get("kind"));
        assertEquals("ship-id", sources.get(1).get("from"));
        assertEquals(0.4, (double) sources.get(1).get("x"), 1.0E-12);
    }
}
