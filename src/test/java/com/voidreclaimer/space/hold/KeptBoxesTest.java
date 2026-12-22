package com.voidreclaimer.space.hold;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.api.body.Chassis;
import com.voidreclaimer.api.body.HitBox;
import com.voidreclaimer.api.body.Socket;
import com.voidreclaimer.body.BodyBoxes.Box;
import com.voidreclaimer.body.TestBigBodies;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/**
 * A parked big body's kept boxes (n1201e-perf-held-client-tick): given back while nothing they are built from changes, and otherwise
 * exactly what {@link BigBoxes#stand} builds, after any change of any of its inputs.
 */
class KeptBoxesTest {
    private static final Chassis THREE = chassis();
    private static final Vec3 FEET = new Vec3(20_481_032.5, 1.0, 20_487_176.5);

    private static Chassis chassis() {
        return new Chassis(TestBigBodies.FREIGHTER.chassis.sizeClass(), "hull", List.of(
                socket("hull", new HitBox(new Vec3(0, 0.5, 0), new Vec3(2, 1, 2))),
                socket("nose", new HitBox(new Vec3(0, 0.5, 4), new Vec3(2, 1, 2))),
                socket("wing", new HitBox(new Vec3(3, 0.5, 1), new Vec3(2, 0.5, 3)), new HitBox(new Vec3(-3, 0.5, 1), new Vec3(2, 0.5, 3)))));
    }

    private static Socket socket(String id, HitBox... boxes) {
        return new Socket(id, List.of(), false, Optional.empty(), Vec3.ZERO, "body").withBoxes(boxes);
    }

    /** One call of each: the kept boxes must be what a build of the same gives, box for box. */
    private static List<Box> both(KeptBoxes kept, Chassis chassis, Set<String> fitted, Direction face, Vec3 feet, float yaw, double scale) {
        List<Box> given = kept.stand(chassis, fitted::contains, FrameLook.basis(face), feet, yaw, scale);
        assertEquals(BigBoxes.stand(chassis, fitted::contains, FrameLook.basis(face), feet, yaw, scale), given);
        return given;
    }

    @Test
    void theSameAskedAgainIsGivenBackNotBuilt() {
        KeptBoxes kept = new KeptBoxes();
        Set<String> all = Set.of("hull", "nose", "wing");
        List<Box> first = both(kept, THREE, all, Direction.UP, FEET, 3.8f, 2.5);
        assertTrue(kept.built());
        // Equal inputs that are other objects: the feet and the basis made again, the fitted sockets asked again.
        List<Box> again = both(kept, THREE, new HashSet<>(all), Direction.UP, new Vec3(FEET.x, FEET.y, FEET.z), 3.8f, 2.5);
        assertFalse(kept.built());
        assertSame(first, again);
        assertThrows(UnsupportedOperationException.class, () -> again.add(again.get(0)));
    }

    @Test
    void anyChangeBuildsThemAgain() {
        KeptBoxes kept = new KeptBoxes();
        Set<String> all = Set.of("hull", "nose", "wing");
        both(kept, THREE, all, Direction.UP, FEET, 3.8f, 2.5);
        // Each input changed alone, then put back: built anew both times, never the old boxes for the new body.
        both(kept, THREE, all, Direction.UP, FEET.add(1.0E-8, 0.0, 0.0), 3.8f, 2.5);
        assertTrue(kept.built());
        both(kept, THREE, all, Direction.UP, FEET.add(0.0, -1.0E-7, 0.0), 3.8f, 2.5);
        assertTrue(kept.built());
        both(kept, THREE, all, Direction.UP, FEET.add(0.0, 0.0, 0.25), 3.8f, 2.5);
        assertTrue(kept.built());
        both(kept, THREE, all, Direction.UP, FEET, 3.8f, 2.5);
        assertTrue(kept.built());
        both(kept, THREE, all, Direction.UP, FEET, 3.9f, 2.5);
        assertTrue(kept.built());
        both(kept, THREE, all, Direction.UP, FEET, 3.9f, 2.0);
        assertTrue(kept.built());
        both(kept, THREE, all, Direction.NORTH, FEET, 3.9f, 2.0);
        assertTrue(kept.built());
        // A section taken off, then another in its place: as many sockets fitted, but not the same ones.
        both(kept, THREE, Set.of("hull", "nose"), Direction.NORTH, FEET, 3.9f, 2.0);
        assertTrue(kept.built());
        both(kept, THREE, Set.of("hull", "wing"), Direction.NORTH, FEET, 3.9f, 2.0);
        assertTrue(kept.built());
        both(kept, THREE, Set.of("hull", "wing"), Direction.NORTH, FEET, 3.9f, 2.0);
        assertFalse(kept.built());
        // An equal chassis that is another object (a datapack reload): built again.
        both(kept, chassis(), Set.of("hull", "wing"), Direction.NORTH, FEET, 3.9f, 2.0);
        assertTrue(kept.built());
    }

    @Test
    void aWalkAcrossTheDeckIsBuiltAtEveryStep() {
        // A body crept across its deck, a little each tick, and turned once: every tick's boxes are that tick's.
        KeptBoxes kept = new KeptBoxes();
        Set<String> all = Set.of("hull", "nose", "wing");
        Vec3 feet = FEET;
        for (int tick = 0; tick < 40; tick++) {
            feet = feet.add(0.003 * Math.sin(tick), 0.0, 0.002);
            both(kept, THREE, all, Direction.UP, feet, tick < 20 ? 1.3f : 91.3f, 3.0);
            assertTrue(kept.built());
            both(kept, THREE, all, Direction.UP, feet, tick < 20 ? 1.3f : 91.3f, 3.0);
            assertFalse(kept.built());
        }
    }
}
