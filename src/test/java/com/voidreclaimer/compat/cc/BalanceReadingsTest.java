package com.voidreclaimer.compat.cc;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.voidreclaimer.ship.balance.ShipBalance;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The Helm's {@code getBalance()} table ({@link BalanceReadings}): every field from the {@link ShipBalance} it reads, in Lua's plain types. */
class BalanceReadingsTest {
    private static final double EPS = 1.0e-9;
    private static final UUID SHIP = new UUID(5L, 6L);

    @SuppressWarnings("unchecked")
    private static Map<String, Object> map(Object value) {
        return (Map<String, Object>) value;
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> list(Object value) {
        return (List<Map<String, Object>>) value;
    }

    private static void assertPoint(double x, double y, double z, Object point, String what) {
        Map<String, Object> at = map(point);
        assertEquals(x, ((Number) at.get("x")).doubleValue(), EPS, what + " x");
        assertEquals(y, ((Number) at.get("y")).doubleValue(), EPS, what + " y");
        assertEquals(z, ((Number) at.get("z")).doubleValue(), EPS, what + " z");
    }

    /**
     * Two thrusters pushing south (+z) from 2 blocks east and west of the centre, at its height: each misses by 2 (off centre, amber), but
     * their combined line runs through the centre (not red). One pushing up from 3 blocks east: its line and the combined up line miss by
     * 3 (red).
     */
    @Test
    void theTableCarriesTheShipEachThrusterAndEachCombinedLine() {
        Vec3 centre = new Vec3(0.5, 0.5, 0.5);
        ShipBalance balance = ShipBalance.of(SHIP, 420.0, centre, new Vec3(1000.5, 80.5, -9.5), List.of(
                ShipBalance.Read.ofBlock(new BlockPos(2, 0, 0), new Vec3(0, 0, 1), 10.0, 40.0),
                ShipBalance.Read.ofBlock(new BlockPos(-2, 0, 0), new Vec3(0, 0, 2), 0.0, 40.0),
                ShipBalance.Read.ofBlock(new BlockPos(3, 0, 0), new Vec3(0, 1, 0), 5.0, 25.0)));
        Map<String, Object> table = BalanceReadings.table(balance);
        assertEquals(SHIP.toString(), table.get("ship"));
        assertEquals(420.0, (Double) table.get("mass"), EPS);
        assertPoint(0.5, 0.5, 0.5, table.get("centre"), "centre");
        assertPoint(1000.5, 80.5, -9.5, table.get("centreWorld"), "centreWorld");
        assertEquals(ShipBalance.OFF_CENTRE, (Double) table.get("offCentreLimit"), EPS);

        List<Map<String, Object>> thrusters = list(table.get("thrusters"));
        assertEquals(3, thrusters.size());
        Map<String, Object> east = thrusters.get(0);
        assertEquals(Map.of("x", 2, "y", 0, "z", 0), east.get("pos"), "a block is whole numbers");
        assertPoint(2.5, 0.5, 0.5, east.get("at"), "east at");
        assertPoint(0, 0, 1, east.get("push"), "east push");
        assertEquals(10.0, (Double) east.get("force"), EPS);
        assertEquals(40.0, (Double) east.get("maxForce"), EPS);
        assertEquals(2.0, (Double) east.get("miss"), EPS);
        assertEquals(Boolean.TRUE, east.get("offCentre"));
        assertPoint(0, 0, 1, thrusters.get(1).get("push"), "a push of length 2 comes as a unit way");
        assertEquals(0.0, (Double) thrusters.get(1).get("force"), EPS);

        List<Map<String, Object>> combined = list(table.get("combined"));
        assertEquals(List.of("up", "south"), combined.stream().map(row -> row.get("way")).toList(), "the ways, in Direction's order");
        Map<String, Object> up = combined.get(0);
        assertPoint(3.5, 0.5, 0.5, up.get("at"), "up at");
        assertEquals(25.0, (Double) up.get("maxForce"), EPS);
        assertEquals(3.0, (Double) up.get("miss"), EPS);
        assertEquals(Boolean.TRUE, up.get("offCentre"), "a lone thruster off centre makes its way red");
        Map<String, Object> south = combined.get(1);
        assertPoint(0.5, 0.5, 0.5, south.get("at"), "south at");
        assertEquals(80.0, (Double) south.get("maxForce"), EPS);
        assertEquals(0.0, (Double) south.get("miss"), EPS);
        assertEquals(Boolean.FALSE, south.get("offCentre"), "two off-centre thrusters balanced about the centre make their way red");
    }
}
