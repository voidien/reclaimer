package com.voidreclaimer.asteroid;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.dust.DustKinds;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** {@link HollowLocator} (locate-hollow): the crack's mouth and the nearest hollow giant of a kind. */
class HollowLocatorTest {
    private static final Vec3 SPAWN = new Vec3(0.5, 64, 0.5);

    @Test
    void theMouthIsJustOutsideTheGiantAtTheEndOfAnOpenCrack() {
        for (long seed = 1; seed < 60; seed++) {
            AsteroidBody body = new AsteroidBody(new Vec3(5000.0, 100.0, -3000.0), 120.0, 100.0, 140.0, DustKinds.SILICATE, seed * 13L,
                    AsteroidBody.Size.GIANT);
            AsteroidHollows.Hollow hollow = AsteroidHollows.of(body, 1.0);
            Vec3 mouth = HollowLocator.mouth(body, hollow);
            assertFalse(body.contains(mouth.x, mouth.y, mouth.z), "seed " + seed + ": the mouth is outside the giant");
            Vec3 in = mouth.add(mouth.subtract(hollow.cavern(body)).normalize().scale(-1.0));
            assertTrue(body.contains(in.x, in.y, in.z), "seed " + seed + ": a block back is inside");
            assertTrue(hollow.carves(body, in.x, in.y, in.z), "seed " + seed + ": a block back is the open crack");
            assertTrue(mouth.distanceTo(hollow.cavern(body)) > 10, "seed " + seed + ": the mouth is the surface, not the cavern");
        }
    }

    @Test
    void theNearestOfEachKindIsTheClosestHollowGiantOfThatKind() {
        AsteroidField field = new AsteroidField(42L, SPAWN, 64);
        Vec3 from = new Vec3(30_000, 64, -20_000);
        HollowLocator.Found any = HollowLocator.nearest(field, from, HollowLocator.RINGS, 0.25, 1.0, null, -64, 319);
        HollowLocator.Found ice = HollowLocator.nearest(field, from, HollowLocator.RINGS, 0.25, 1.0, true, -64, 319);
        HollowLocator.Found geode = HollowLocator.nearest(field, from, HollowLocator.RINGS, 0.25, 1.0, false, -64, 319);
        assertNotNull(any);
        assertNotNull(ice);
        assertNotNull(geode);
        assertTrue(ice.hollow().iceCave(), "an ice cave");
        assertFalse(geode.hollow().iceCave(), "a geode");
        assertEquals(Math.min(ice.cavern().distanceTo(from), geode.cavern().distanceTo(from)), any.cavern().distanceTo(from), 1e-9,
                "any kind: the nearer of the two");
        for (HollowLocator.Found found : new HollowLocator.Found[] {any, ice, geode}) {
            assertEquals(AsteroidBody.Size.GIANT, found.body().size());
            assertTrue(found.body().center().y >= -64 && found.body().center().y < 320, "a giant the world builds");
            assertTrue(found.hollow().carves(found.body(), found.cavern().x, found.cavern().y, found.cavern().z), "the cavern is open");
        }
        assertNotNull(ice.cache(), "an ice cave at a cache share of 1 holds a cache");
        assertEquals(IceCaches.cacheOf(ice.body(), 0.25, 1.0), ice.cache());
        assertNull(geode.cache(), "a geode holds no cache");
        assertNull(HollowLocator.nearest(field, from, HollowLocator.RINGS, 0.0, 1.0, null, -64, 319), "none at a hollow share of 0");
        // Every hollow giant of the search is no nearer than the one found.
        int cx0 = Math.floorDiv(30_000, AsteroidField.CELL);
        int cz0 = Math.floorDiv(-20_000, AsteroidField.CELL);
        for (int cx = cx0 - 3; cx <= cx0 + 3; cx++) {
            for (int cz = cz0 - 3; cz <= cz0 + 3; cz++) {
                for (int cy = -1; cy <= 0; cy++) {
                    for (AsteroidBody body : field.bodiesIn(cx, cy, cz)) {
                        AsteroidHollows.Hollow hollow = AsteroidHollows.of(body, 0.25);
                        if (hollow != null && body.center().y >= -64 && body.center().y < 320) {
                            assertTrue(hollow.cavern(body).distanceTo(from) >= any.cavern().distanceTo(from) - 1e-9, "a nearer hollow giant was missed");
                        }
                    }
                }
            }
        }
    }
}
