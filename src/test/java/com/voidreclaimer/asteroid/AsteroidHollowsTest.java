package com.voidreclaimer.asteroid;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.dust.DustKinds;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** {@link AsteroidHollows}: which giants are hollow, and the cavern and crack each carves, from the body's seed alone. */
class AsteroidHollowsTest {
    private static AsteroidBody giant(long seed, ResourceLocation kind) {
        return new AsteroidBody(new Vec3(5000.0, 100.0, -3000.0), 120.0, 100.0, 140.0, kind, seed, AsteroidBody.Size.GIANT);
    }

    @Test
    void onlyGiantsAreHollow() {
        for (AsteroidBody.Size size : new AsteroidBody.Size[] {AsteroidBody.Size.SMALL, AsteroidBody.Size.LARGE}) {
            assertNull(AsteroidHollows.of(new AsteroidBody(Vec3.ZERO, 30, 30, 30, DustKinds.SILICATE, 7L, size), 1.0), size.name());
        }
        assertNotNull(AsteroidHollows.of(giant(7L, DustKinds.SILICATE), 1.0));
    }

    @Test
    void theShareOfHollowGiants() {
        int hollow = 0;
        for (long seed = 0; seed < 4000; seed++) {
            if (AsteroidHollows.of(giant(seed * 7919L, DustKinds.SILICATE), 0.25) != null) {
                hollow++;
            }
            assertNull(AsteroidHollows.of(giant(seed * 7919L, DustKinds.SILICATE), 0.0));
        }
        assertEquals(1000, hollow, 100, "a quarter of 4000 giants");
    }

    @Test
    void theSameSeedTheSameHollowAndAnIceGiantsIsACave() {
        AsteroidHollows.Hollow one = AsteroidHollows.of(giant(99L, DustKinds.ICE), 1.0);
        assertEquals(one, AsteroidHollows.of(giant(99L, DustKinds.ICE), 1.0));
        assertTrue(one.iceCave());
        assertFalse(AsteroidHollows.of(giant(99L, DustKinds.CARBON), 1.0).iceCave());
        assertTrue(one.crystalShare() < AsteroidHollows.of(giant(99L, DustKinds.CARBON), 1.0).crystalShare(), "a geode's walls are richer");
        assertEquals(1.0, Math.sqrt(one.dx() * one.dx() + one.dy() * one.dy() + one.dz() * one.dz()), 1e-9, "a unit direction");
    }

    @Test
    void theCavernAndTheCrackAreCarvedAndTheMiddleIsNot() {
        for (long seed = 1; seed < 50; seed++) {
            AsteroidBody body = giant(seed, DustKinds.METALLIC);
            AsteroidHollows.Hollow hollow = AsteroidHollows.of(body, 1.0);
            assertFalse(hollow.carves(body, body.center().x, body.center().y, body.center().z), "the middle, where a Dense Core sits");
            assertTrue(carves(body, hollow, at(body, hollow, AsteroidHollows.OFFSET, 0)), "the cavern's middle");
            assertTrue(carves(body, hollow, at(body, hollow, 0.66, 0)), "the crack under the surface");
            assertTrue(carves(body, hollow, at(body, hollow, 1.2, 2.5)), "the crack's mouth, 2.5 blocks off its line");
            assertFalse(carves(body, hollow, at(body, hollow, 0.66, 4.0)), "beside the crack, 4 blocks off its line");
            assertFalse(carves(body, hollow, at(body, hollow, -0.66, 0)), "the other side of the giant");
            // The cavern stays inside the smooth shape's inner limit, so only the crack opens it.
            assertTrue(AsteroidHollows.OFFSET + AsteroidHollows.CAVERN < 1.0 - 0.22 - 0.10, "the cavern is enclosed");
        }
    }

    /** The block middle {@code share} of the way out along the hollow's direction (in the body's scaled space), {@code off} blocks to one side. */
    private static double[] at(AsteroidBody body, AsteroidHollows.Hollow hollow, double share, double off) {
        Vec3 along = new Vec3(hollow.dx() * body.rx(), hollow.dy() * body.ry(), hollow.dz() * body.rz());
        Vec3 side = along.cross(new Vec3(0, 1, 0)).lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : along.cross(new Vec3(0, 1, 0)).normalize();
        Vec3 point = body.center().add(along.scale(share)).add(side.scale(off));
        return new double[] {point.x, point.y, point.z};
    }

    private static boolean carves(AsteroidBody body, AsteroidHollows.Hollow hollow, double[] at) {
        return hollow.carves(body, at[0], at[1], at[2]);
    }
}
