package com.voidreclaimer.compat.cc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.BodyStats;
import com.voidreclaimer.api.body.FlightStats;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.dust.DustKinds;
import com.voidreclaimer.energy.EnergyData;
import java.util.List;
import java.util.Map;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class CortexReadingsTest {
    private static final List<net.minecraft.resources.ResourceLocation> ORDER =
            List.of(DustKinds.METALLIC, DustKinds.SILICATE, DustKinds.ICE, DustKinds.CARBON);

    private static BodyStats stats(float mass, float massBudget, FlightStats flight) {
        return new BodyStats(BuiltinBodies.SHIP_SIZE, 2.0, 3, mass, massBudget, 2, flight, 1f, 500f, 0f, 24f, 0f, 1f, 2, 40f, 0f, 0f, 0f, 0f);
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
        assertEquals("void_reclaimer:ship", out.get("size"));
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
}
