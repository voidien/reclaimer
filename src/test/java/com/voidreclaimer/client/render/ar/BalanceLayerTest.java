package com.voidreclaimer.client.render.ar;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.marks.ar.ArGroup;
import com.voidreclaimer.marks.ar.ArShape;
import com.voidreclaimer.ship.balance.ShipBalance;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The balance view's drawing ({@link BalanceLayer}) and its key ({@link BalanceView#press}): the colours the owner's answer gives, where. */
class BalanceLayerTest {
    private static final double EPS = 1.0e-9;
    private static final UUID SHIP = new UUID(5L, 6L);
    private static final Vec3 SOUTH = new Vec3(0, 0, 1);
    private static final Vec3 UP = new Vec3(0, 1, 0);
    private static final Vec3 NORTH = new Vec3(0, 0, -1);

    /** A deck far out on its plot, its centre at {@code centre}: a pair pushing south either side, a corner pushing up, a keel pushing north. */
    private static ShipBalance deck(Vec3 centre) {
        BlockPos middle = BlockPos.containing(centre);
        return ShipBalance.of(SHIP, 100.0, centre, Vec3.ZERO, List.of(
                ShipBalance.Read.ofBlock(middle.east(3), SOUTH, 0.0, 50.0),
                ShipBalance.Read.ofBlock(middle.west(3), SOUTH, 0.0, 50.0),
                ShipBalance.Read.ofBlock(middle.offset(3, 0, -3), UP, 0.0, 50.0),
                ShipBalance.Read.ofBlock(middle.south(3), NORTH, 0.0, 50.0)));
    }

    private static ArShape.Line line(ArGroup layer, String name) {
        return (ArShape.Line) layer.shapes().get(name).form();
    }

    @Test
    void eachThrusterIsWhiteOrAmberAndEachWayGreenOrRed() {
        ArGroup layer = BalanceLayer.layer(deck(new Vec3(12_000_000.5, 64.5, -7_000_000.5)));
        // The pair each miss the centre by 3 blocks on their own, but push through it together.
        assertEquals(BalanceLayer.AMBER, layer.shapes().get("thruster_0").colour());
        assertEquals(BalanceLayer.AMBER, layer.shapes().get("thruster_1").colour());
        assertEquals(BalanceLayer.AMBER, layer.shapes().get("thruster_2").colour());
        assertEquals(BalanceLayer.WHITE, layer.shapes().get("thruster_3").colour());
        assertEquals(BalanceLayer.GREEN, layer.shapes().get("combined_south").colour());
        assertEquals(BalanceLayer.GREEN, layer.shapes().get("combined_north").colour());
        assertEquals(BalanceLayer.RED, layer.shapes().get("combined_up").colour());
        assertEquals(BalanceLayer.MARKER, layer.shapes().get("centre").colour());
        assertTrue(layer.shapes().values().stream().allMatch(ArShape::through), "a shape hides behind the hull it lies in");
    }

    @Test
    void theLayerSitsInTheShipsFrameAtItsCentresBlockSoFloatsKeepItsShapes() {
        Vec3 centre = new Vec3(12_000_000.25, 64.75, -7_000_000.5);
        ArGroup layer = BalanceLayer.layer(deck(centre));
        assertEquals(ArGroup.Frame.VESSEL, layer.frame());
        assertEquals(SHIP.toString(), layer.vessel());
        assertEquals(12_000_000.0, layer.x(), EPS);
        assertEquals(64.0, layer.y(), EPS);
        assertEquals(-7_000_001.0, layer.z(), EPS);
        ArShape.Sphere mark = (ArShape.Sphere) layer.shapes().get("centre").form();
        assertEquals(0.25, mark.x(), EPS);
        assertEquals(0.75, mark.y(), EPS);
        assertEquals(0.5, mark.z(), EPS);
        // The east thruster's line starts at its block's middle, in the layer's own blocks.
        ArShape.Line east = line(layer, "thruster_0");
        assertEquals(3.5, east.x(), EPS);
        assertTrue(east.arrow() && east.z2() > east.z(), "the east thruster's line does not point south");
    }

    @Test
    void aLineRunsPastThePointNearestTheCentreAndNeverShort() {
        Vec3 centre = new Vec3(0.5, 0.5, 0.5);
        // From 6 blocks north, pushing south: 6 to the nearest point, then on past it.
        assertEquals(6.0 + BalanceLayer.PAST, BalanceLayer.length(centre, new Vec3(0.5, 0.5, -5.5), SOUTH), EPS);
        // Pushing away from the centre: still drawn, at the shortest.
        assertEquals(BalanceLayer.SHORTEST, BalanceLayer.length(centre, new Vec3(0.5, 0.5, 3.5), SOUTH), EPS);
        // The combined up line runs from below its point to past the centre's height.
        ArGroup layer = BalanceLayer.layer(deck(new Vec3(0.5, 0.5, 0.5)));
        ArShape.Line up = line(layer, "combined_up");
        assertTrue(up.y() < 0.5 && up.y2() >= 0.5 + BalanceLayer.SHORTEST - EPS, "the combined up line does not span its way: " + up);
    }

    @Test
    void theKeyTurnsTheViewOffAlwaysAndOnOnlyWithAR() {
        assertEquals(BalanceView.Press.TURN_OFF, BalanceView.press(true, true));
        assertEquals(BalanceView.Press.TURN_OFF, BalanceView.press(true, false));
        assertEquals(BalanceView.Press.TURN_ON, BalanceView.press(false, true));
        // The lang's "needs a HUD Link Mk II": a body that draws no AR does not turn it on.
        assertEquals(BalanceView.Press.NEEDS_MK2, BalanceView.press(false, false));
    }
}
