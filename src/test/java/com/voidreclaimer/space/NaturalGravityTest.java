package com.voidreclaimer.space;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.asteroid.AsteroidBody;
import com.voidreclaimer.asteroid.AsteroidField;
import com.voidreclaimer.dust.DustKinds;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class NaturalGravityTest {
    private static final NaturalGravity.Rules RULES = new NaturalGravity.Rules(500, 0.2, 1.5);

    private static AsteroidBody rock(Vec3 centre, double r) {
        return new AsteroidBody(centre, r, r, r, DustKinds.SILICATE, 7L, AsteroidBody.Size.SMALL);
    }

    @Test
    void onlyARockOfEnoughBlocksPulls() {
        // A ball of radius 4.9 is 493 blocks, one of 5 is 524.
        assertNull(NaturalGravity.field(rock(Vec3.ZERO, 4.9), RULES), "493 blocks are too few");
        assertNotNull(NaturalGravity.field(rock(Vec3.ZERO, 5.0), RULES), "524 blocks pull");
        assertNull(NaturalGravity.field(new AsteroidBody(Vec3.ZERO, 8, 4, 3.5, DustKinds.ICE, 7L, AsteroidBody.Size.SMALL), RULES),
                "a long thin rock is counted by its blocks, not its length");
        assertNotNull(NaturalGravity.field(new AsteroidBody(Vec3.ZERO, 8, 6, 6, DustKinds.ICE, 7L, AsteroidBody.Size.SMALL), RULES), "ice pulls like rock");
    }

    @Test
    void aBigRockPullsTowardItsMiddleWeaklyOutToItsReach() {
        Vec3 centre = new Vec3(100, -40, 2000);
        AsteroidBody body = new AsteroidBody(centre, 30, 20, 25, DustKinds.METALLIC, 7L, AsteroidBody.Size.LARGE);
        GravityFields.Field field = NaturalGravity.field(body, RULES);
        assertNotNull(field);
        assertEquals(GravityMode.POINT, field.mode());
        assertEquals(centre, field.centre());
        assertNull(field.ship(), "it holds in the world's own frame");
        assertEquals(body.maxExtent() * 1.5, field.radius(), 1.0E-9);
        Vec3 above = centre.add(0, 35, 0);
        Vec3 pull = field.pull(above);
        assertEquals(0.0, pull.distanceTo(new Vec3(0, -0.2 * GravityField.NORMAL, 0)), 1.0E-9, "above it the pull is a fifth of normal, down");
        Vec3 beside = centre.add(-field.radius() + 0.01, 0, 0);
        assertEquals(0.0, field.pull(beside).distanceTo(new Vec3(0.2 * GravityField.NORMAL, 0, 0)), 1.0E-9, "at its edge it still pulls, toward the middle");
        assertEquals(Vec3.ZERO, field.pull(centre.add(-field.radius() - 0.01, 0, 0)), "past its reach nothing pulls");
    }

    @Test
    void noFieldReachesPastTheMostAndNoRulesNoField() {
        AsteroidBody giant = new AsteroidBody(Vec3.ZERO, 150, 150, 150, DustKinds.SILICATE, 7L, AsteroidBody.Size.GIANT);
        assertEquals(giant.maxExtent() * 1.5, NaturalGravity.field(giant, RULES).radius(), 1.0E-9);
        assertTrue(giant.maxExtent() * 1.5 < NaturalGravity.MOST_REACH, "the default reach of the biggest rock is under the most");
        assertEquals(NaturalGravity.MOST_REACH, NaturalGravity.field(giant, new NaturalGravity.Rules(500, 0.2, 4.0)).radius(), 1.0E-9);
        assertNull(NaturalGravity.field(giant, new NaturalGravity.Rules(500, 0.0, 1.5)), "no strength, no field");
        assertEquals(1.0, NaturalGravity.field(giant, new NaturalGravity.Rules(500, 3.0, 1.5)).strength(), 1.0E-9, "never more than normal gravity");
    }

    /** Every field of a real world's rocks is found from any point inside it, across cell walls too, and from none outside. */
    @Test
    void aFieldIsFoundFromEveryPointItReachesAcrossCellWalls() {
        AsteroidField asteroids = new AsteroidField(20261110L, new Vec3(0.5, 64, 0.5), 300);
        // The widest reach the config allows, so fields cross their cells' walls as far as they ever can.
        NaturalGravity.Rules wide = new NaturalGravity.Rules(500, 0.2, 4.0);
        NaturalGravity.Cells cells = (cx, cy, cz) -> NaturalGravity.fieldsIn(asteroids, cx, cy, cz, wide);
        List<GravityFields.Field> all = new ArrayList<>();
        for (int cx = -6; cx <= 6; cx++) {
            for (int cy = -2; cy <= 1; cy++) {
                for (int cz = -6; cz <= 6; cz++) {
                    all.addAll(cells.in(cx, cy, cz));
                }
            }
        }
        assertTrue(all.size() > 50, "the world has big rocks: " + all.size());
        Random random = new Random(11);
        int across = 0;
        for (GravityFields.Field field : all) {
            for (int i = 0; i < 20; i++) {
                Vec3 way = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize();
                Vec3 inside = field.centre().add(way.scale(field.radius() * (i == 0 ? 0.999 : random.nextDouble())));
                assertTrue(NaturalGravity.at(inside, cells).contains(field), "the field at " + field.centre() + " is found from " + inside);
                Vec3 outside = field.centre().add(way.scale(field.radius() * 1.001));
                assertTrue(!NaturalGravity.at(outside, cells).contains(field), "the field at " + field.centre() + " is not found from " + outside);
                if (Math.floorDiv((long) Math.floor(inside.x), AsteroidField.CELL) != Math.floorDiv((long) Math.floor(field.centre().x), AsteroidField.CELL)) {
                    across++;
                }
            }
        }
        assertTrue(across > 3, "some points lay across a cell wall from their rock: " + across);
    }

    @Test
    void aRocksSamplesAreItsOwnBlocksTheSameEveryTimeAndSpreadThroughIt() {
        AsteroidBody body = new AsteroidBody(new Vec3(100.3, -40.7, 2000.1), 30, 20, 25, DustKinds.METALLIC, 99L, AsteroidBody.Size.LARGE);
        List<net.minecraft.core.BlockPos> samples = NaturalGravity.samples(body);
        assertEquals(NaturalGravity.SAMPLES, samples.size());
        assertEquals(samples, NaturalGravity.samples(body), "the same blocks every time");
        int low = 0;
        for (net.minecraft.core.BlockPos pos : samples) {
            assertTrue(body.contains(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5), pos + " is a block of the rock");
            low += pos.getX() + 0.5 < body.center().x ? 1 : 0;
        }
        assertTrue(low > 40 && low < 88, "about half lie on each side of its middle: " + low);
        assertTrue(NaturalGravity.samples(rock(Vec3.ZERO, 5.0)).size() > 100, "a rock just big enough still has its samples");
    }

    @Test
    void whatIsLeftOfARockGoesByItsBlocksAndEndsWithItsCore() {
        assertEquals(1.0f, NaturalGravity.left(128, 128, 128, true, 1.0f), "a whole rock");
        assertEquals(0.5f, NaturalGravity.left(64, 128, 128, true, 1.0f), "half mined");
        assertEquals(0.5f, NaturalGravity.left(40, 80, 128, true, 1.0f), "half of what could be seen");
        assertEquals(0.0f, NaturalGravity.left(127, 128, 128, false, 1.0f), "the core block gone ends it, however much is left");
        assertEquals(0.75f, NaturalGravity.left(10, 60, 128, true, 0.75f), "under half of it loaded: what it had");
        assertEquals(0.75f, NaturalGravity.left(0, 128, 128, null, 0.75f), "its core not loaded: what it had");
        assertEquals(0.0f, NaturalGravity.left(128, 128, 128, null, 0.0f), "a rock ended by its core stays ended while the core is unseen");
        assertEquals(1.0f, NaturalGravity.left(128, 128, 128, true, 0.0f), "a core put back, the rock pulls again");
        assertEquals(0.0f, NaturalGravity.left(0, 128, 128, true, 1.0f), "a bare core holds no field");
        assertEquals(0.0f, NaturalGravity.left(12, 128, 128, true, 1.0f), "under a tenth left, the field ends");
        assertEquals(13 / 128.0f, NaturalGravity.left(13, 128, 128, true, 1.0f), "just over a tenth still pulls");
        assertEquals(0.0f, NaturalGravity.left(30, 60, 128, true, 0.0f), "a rock that ended stays ended on half a look");
    }

    @Test
    void aWornFieldPullsByWhatIsLeft() {
        GravityFields.Field whole = NaturalGravity.field(rock(Vec3.ZERO, 10), RULES);
        assertTrue(NaturalGravity.worn(whole, 1.0f) == whole);
        assertNull(NaturalGravity.worn(whole, 0.0f));
        GravityFields.Field half = NaturalGravity.worn(whole, 0.5f);
        assertEquals(0.1 * GravityField.NORMAL, half.pull(new Vec3(0, 12, 0)).length(), 1.0E-9);
        assertEquals(whole.radius(), half.radius(), "its reach stays");
    }

    @Test
    void rockWearKeepsOnlyMinedRocksAndSurvivesSaving() {
        Vec3 a = new Vec3(10.5, -20.5, 30.5);
        Vec3 b = new Vec3(-3000.2, 500.9, 77.0);
        RockWear wear = RockWear.NONE.with(a, 0.5f).with(b, 0.0f);
        assertEquals(0.5f, wear.left(a));
        assertEquals(0.0f, wear.left(b));
        assertEquals(1.0f, wear.left(new Vec3(1, 2, 3)), "a rock not listed is whole");
        assertTrue(wear.with(a, 0.5f) == wear, "no change, the same object");
        assertEquals(1, wear.with(a, 1.0f).left().size(), "a rock whole again is listed no more");
        var saved = RockWear.CODEC.encodeStart(com.mojang.serialization.JsonOps.INSTANCE, wear).getOrThrow();
        assertEquals(wear, RockWear.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE, saved).getOrThrow());
        // One entry nobody can read costs only itself.
        saved.getAsJsonArray().get(0).getAsJsonObject().addProperty("left", "half");
        RockWear rest = RockWear.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE, saved).getOrThrow();
        assertEquals(1, rest.left().size(), "a bad entry took the others with it, or stayed: " + rest);
        // A key is a whole block position: every bit of it comes back, from the game's own format too.
        RockWear far = RockWear.NONE.with(new Vec3(-29_999_000.5, -2000.5, 29_999_000.5), 0.25f);
        assertEquals(far, RockWear.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, RockWear.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, far).getOrThrow()).getOrThrow());
        io.netty.buffer.ByteBuf buffer = io.netty.buffer.Unpooled.buffer();
        RockWear.STREAM_CODEC.encode(buffer, wear);
        assertEquals(wear, RockWear.STREAM_CODEC.decode(buffer));
        java.util.Map<Long, Float> odd = new java.util.HashMap<>();
        odd.put(1L, Float.NaN);
        odd.put(2L, -4.0f);
        odd.put(3L, 7.0f);
        assertEquals(java.util.Map.of(2L, 0.0f), new RockWear(odd).left(), "what is read is made sound");
    }
}
