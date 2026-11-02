package com.voidreclaimer.body;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.ryanhcode.sable.companion.SubLevelAccess;
import dev.ryanhcode.sable.companion.math.BoundingBox3dc;
import dev.ryanhcode.sable.companion.math.Pose3d;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import java.util.UUID;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

class ShipMotionTest {
    private static final Vec3 POINT = new Vec3(1.0, 2.0, 3.0);

    private static final class Ship implements SubLevelAccess {
        private final UUID id = UUID.randomUUID();
        private Pose3d now = at(0.0);
        private Pose3d last = at(0.0);

        void moveTo(double x) {
            last = now;
            now = at(x);
        }

        private static Pose3d at(double x) {
            return new Pose3d(new Vector3d(x, 0.0, 0.0), new Quaterniond(), new Vector3d(), new Vector3d(1.0, 1.0, 1.0));
        }

        @Override
        public Pose3dc logicalPose() {
            return now;
        }

        @Override
        public Pose3dc lastPose() {
            return last;
        }

        @Override
        public BoundingBox3dc boundingBox() {
            return null;
        }

        @Override
        public UUID getUniqueId() {
            return id;
        }

        @Override
        public String getName() {
            return "test";
        }
    }

    @Test
    void aShipNewlyNearGoesByItsLastTick() {
        Ship ship = new Ship();
        ship.moveTo(0.3);
        assertEquals(0.3, new ShipMotion().perTick(ship, 100L, POINT).x, 1e-9);
    }

    @Test
    void oneBadTickHardlyMovesTheAverage() {
        Ship ship = new Ship();
        ShipMotion motion = new ShipMotion();
        double[] steps = {0.2, 0.2, 0.2, 0.2, 0.0, 0.4};
        double x = 0.0;
        double seen = 0.0;
        motion.perTick(ship, 100L, POINT);
        for (int i = 0; i < steps.length; i++) {
            x += steps[i];
            ship.moveTo(x);
            seen = motion.perTick(ship, 101L + i, POINT).x;
            if (i >= 4) {
                assertEquals(0.2, seen, 0.05, "a stalled tick and its catch-up at tick " + i);
            }
        }
        assertEquals(0.2, seen, 1e-9);
    }

    /** A client's pose can stand still for the tick a body touches. A ship watched from afar still has its average then. */
    @Test
    void aShipWatchedFromAfarKeepsItsSpeedAtTheFirstTouch() {
        Ship ship = new Ship();
        ShipMotion motion = new ShipMotion();
        double x = 0.0;
        for (long tick = 100L; tick < 110L; tick++) {
            motion.see(ship, tick);
            x += 0.2;
            ship.moveTo(x);
        }
        ship.moveTo(x);
        assertEquals(0.2, motion.perTick(ship, 110L, POINT).x, 1e-9);
    }

    @Test
    void itForgetsWhatIsOlderThanItsWindow() {
        Ship ship = new Ship();
        ShipMotion motion = new ShipMotion();
        motion.perTick(ship, 100L, POINT);
        ship.moveTo(50.0);
        ship.moveTo(50.2);
        assertEquals(0.2, motion.perTick(ship, 500L, POINT).x, 1e-9, "a ship seen long ago starts again");
    }
}
