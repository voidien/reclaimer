package com.voidreclaimer.body;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.body.BodyBoxes.Box;
import java.util.Random;
import net.minecraft.world.phys.AABB;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

/**
 * {@link Box#bounds()} is the smallest box along the world's axes that holds a turned box: every corner inside it, and each of its six
 * faces touched by a corner. {@code Holds.meets} skips a pair whose bounds do not meet, so bounds that left a corner out would let a
 * held body pass through what it should hit (idea n1201d-bounds-encloses-test).
 */
class BoxBoundsTest {
    private static final double EPS = 1e-9;
    private static final long SEED = 1201L;
    private static final int BOXES = 2000;

    private static Quaterniond anyTurn(Random random) {
        // A uniform random turn (Shoemake): four normals, normalised.
        Quaterniond turn = new Quaterniond(random.nextGaussian(), random.nextGaussian(), random.nextGaussian(), random.nextGaussian());
        return turn.lengthSquared() < 1e-12 ? new Quaterniond() : turn.normalize();
    }

    private static Box anyBox(Random random) {
        Vector3d middle = new Vector3d(random.nextDouble() * 2000 - 1000, random.nextDouble() * 400 - 64, random.nextDouble() * 2000 - 1000);
        Vector3d half = new Vector3d(0.05 + random.nextDouble() * 8, 0.05 + random.nextDouble() * 8, 0.05 + random.nextDouble() * 8);
        Quaterniond turn = random.nextInt(8) == 0 ? new Quaterniond() : anyTurn(random);
        return new Box("", middle, half, turn);
    }

    private static Vector3d corner(Box box, int which) {
        Vector3d local = new Vector3d((which & 1) == 0 ? -box.half().x() : box.half().x(), (which & 2) == 0 ? -box.half().y() : box.half().y(),
                (which & 4) == 0 ? -box.half().z() : box.half().z());
        return box.turn().transform(local).add(box.middle());
    }

    @Test
    void boundsHoldEveryCornerOfATurnedBox() {
        Random random = new Random(SEED);
        for (int at = 0; at < BOXES; at++) {
            Box box = anyBox(random);
            AABB bounds = box.bounds();
            for (int which = 0; which < 8; which++) {
                Vector3d c = corner(box, which);
                boolean inside = c.x >= bounds.minX - EPS && c.x <= bounds.maxX + EPS && c.y >= bounds.minY - EPS && c.y <= bounds.maxY + EPS
                        && c.z >= bounds.minZ - EPS && c.z <= bounds.maxZ + EPS;
                assertTrue(inside, "seed " + SEED + ", box " + at + " (" + box + "): corner " + which + " " + c + " is outside its bounds " + bounds);
            }
        }
    }

    @Test
    void boundsAreNoBiggerThanTheCornersNeed() {
        Random random = new Random(SEED + 1);
        for (int at = 0; at < BOXES; at++) {
            Box box = anyBox(random);
            AABB bounds = box.bounds();
            double minX = Double.MAX_VALUE, minY = Double.MAX_VALUE, minZ = Double.MAX_VALUE;
            double maxX = -Double.MAX_VALUE, maxY = -Double.MAX_VALUE, maxZ = -Double.MAX_VALUE;
            for (int which = 0; which < 8; which++) {
                Vector3d c = corner(box, which);
                minX = Math.min(minX, c.x); minY = Math.min(minY, c.y); minZ = Math.min(minZ, c.z);
                maxX = Math.max(maxX, c.x); maxY = Math.max(maxY, c.y); maxZ = Math.max(maxZ, c.z);
            }
            double off = Math.max(Math.max(Math.abs(bounds.minX - minX), Math.abs(bounds.maxX - maxX)),
                    Math.max(Math.max(Math.abs(bounds.minY - minY), Math.abs(bounds.maxY - maxY)), Math.max(Math.abs(bounds.minZ - minZ), Math.abs(bounds.maxZ - maxZ))));
            assertTrue(off < 1e-6, "seed " + (SEED + 1) + ", box " + at + " (" + box + "): bounds " + bounds + " stand " + off + " off its corners");
        }
    }
}
