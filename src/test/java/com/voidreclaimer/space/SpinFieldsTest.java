package com.voidreclaimer.space;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.util.List;
import java.util.UUID;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** {@link SpinFields#total}: spinning vessels' pulls at one place add up in the order of their ids, not in the order Sable lists them. */
class SpinFieldsTest {
    private static final double N = GravityField.NORMAL;
    private static final UUID FIRST = UUID.fromString("6f1c2a5e-0000-4000-8000-000000000001");
    private static final UUID SECOND = UUID.fromString("6f1c2a5e-0000-4000-8000-000000000002");
    private static final UUID THIRD = UUID.fromString("6f1c2a5e-0000-4000-8000-000000000003");

    // A turning ring pulls out along x, a small centrifuge inside it along y, and another vessel back along -x.
    private static final SpinFields.Spun RING = new SpinFields.Spun(FIRST, new Vec3(0.9 * N, 0.0, 0.0));
    private static final SpinFields.Spun CENTRIFUGE = new SpinFields.Spun(SECOND, new Vec3(0.0, 0.9 * N, 0.0));
    private static final SpinFields.Spun BACK = new SpinFields.Spun(THIRD, new Vec3(-0.9 * N, 0.0, 0.0));

    @Test
    void theOrderSableListsThemInChangesTheCappedSum() {
        // Why the order is fixed: capped after each, the same three pulls add up differently by order.
        Vec3 ringFirst = GravityField.add(GravityField.add(RING.pull(), CENTRIFUGE.pull()), BACK.pull());
        Vec3 backBeforeTheCentrifuge = GravityField.add(GravityField.add(RING.pull(), BACK.pull()), CENTRIFUGE.pull());
        assertNotEquals(ringFirst.length(), backBeforeTheCentrifuge.length(), 1.0E-9, "the capped sum should depend on the order");
    }

    @Test
    void everyOrderAddsUpAsTheShipsIdsDo() {
        Vec3 byIds = GravityField.add(GravityField.add(RING.pull(), CENTRIFUGE.pull()), BACK.pull());
        for (List<SpinFields.Spun> listed : List.of(
                List.of(RING, CENTRIFUGE, BACK), List.of(RING, BACK, CENTRIFUGE), List.of(CENTRIFUGE, RING, BACK),
                List.of(CENTRIFUGE, BACK, RING), List.of(BACK, RING, CENTRIFUGE), List.of(BACK, CENTRIFUGE, RING))) {
            Vec3 total = SpinFields.total(listed);
            assertEquals(byIds.x, total.x, 1.0E-12, "x, listed as " + names(listed));
            assertEquals(byIds.y, total.y, 1.0E-12, "y, listed as " + names(listed));
            assertEquals(byIds.z, total.z, 1.0E-12, "z, listed as " + names(listed));
        }
    }

    @Test
    void noShipsPullNothingAndOneIsItsOwnPull() {
        assertEquals(Vec3.ZERO, SpinFields.total(List.of()));
        assertEquals(RING.pull(), SpinFields.total(List.of(RING)));
        assertEquals(N, SpinFields.total(List.of(new SpinFields.Spun(FIRST, new Vec3(3.0 * N, 0.0, 0.0)))).length(), 1.0E-12, "one pull is still capped");
    }

    private static String names(List<SpinFields.Spun> listed) {
        return listed.stream().map(spun -> spun == RING ? "ring" : spun == CENTRIFUGE ? "centrifuge" : "back").toList().toString();
    }
}
