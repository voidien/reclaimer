package com.voidreclaimer.asteroid;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.space.NaturalGravity;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/**
 * {@link DriftingRocks}: a rock's blocks are the generator's, its push and tumble stay within the page's numbers, and a rock big enough to
 * pull never drifts.
 */
class DriftingRocksTest {
    @Test
    void aRocksBlocksAreTheOnesTheGeneratorPlaces() {
        for (double radius : new double[] {3.0, 5.5, 8.0}) {
            var body = new AsteroidBody(new Vec3(1_000.3, 120.7, -40.2), radius, radius * 0.8, radius * 0.9,
                    ResourceLocation.fromNamespaceAndPath("void_reclaimer", "silicate"), 42L, AsteroidBody.Size.SMALL);
            List<BlockPos> blocks = DriftingRocks.blocksOf(body);
            Set<BlockPos> set = new HashSet<>(blocks);
            assertEquals(blocks.size(), set.size(), "a block listed twice");
            assertTrue(blocks.size() > 20, "a rock of radius " + radius + " has only " + blocks.size() + " blocks");
            double extent = body.maxExtent() + 2;
            int inside = 0;
            for (int x = Mth.floor(body.center().x - extent); x <= Mth.ceil(body.center().x + extent); x++) {
                for (int y = Mth.floor(body.center().y - extent); y <= Mth.ceil(body.center().y + extent); y++) {
                    for (int z = Mth.floor(body.center().z - extent); z <= Mth.ceil(body.center().z + extent); z++) {
                        boolean held = body.contains(x + 0.5, y + 0.5, z + 0.5);
                        inside += held ? 1 : 0;
                        assertEquals(held, set.contains(new BlockPos(x, y, z)), "the block at " + x + " " + y + " " + z);
                    }
                }
            }
            assertEquals(inside, blocks.size());
        }
    }

    @Test
    void aPushAndATumbleStayWithinThePagesNumbers() {
        RandomSource random = RandomSource.create(7L);
        double slowest = Double.MAX_VALUE;
        double fastest = 0.0;
        double mostTumble = 0.0;
        for (int i = 0; i < 2_000; i++) {
            DriftingRocks.Motion motion = DriftingRocks.motion(random);
            double speed = motion.velocity().length();
            double tumble = motion.spin().length();
            assertTrue(speed >= DriftingRocks.SLOWEST - 1.0E-9 && speed <= DriftingRocks.FASTEST + 1.0E-9, "a push of " + speed + " b/s");
            assertTrue(tumble <= DriftingRocks.MOST_TUMBLE + 1.0E-9, "a tumble of " + tumble + " rad/s");
            slowest = Math.min(slowest, speed);
            fastest = Math.max(fastest, speed);
            mostTumble = Math.max(mostTumble, tumble);
        }
        assertTrue(slowest < 0.25 && fastest > 0.95, "pushes from " + slowest + " to " + fastest + " b/s: not the whole range");
        assertTrue(mostTumble > DriftingRocks.MOST_TUMBLE * 0.95, "the fastest tumble was " + mostTumble);
        assertEquals(2.0 * Math.PI / 60.0, DriftingRocks.MOST_TUMBLE, 1.0E-12, "one turn a minute");
    }

    private static final NaturalGravity.Rules PULLS = new NaturalGravity.Rules(500, 0.2, 1.5);
    private static final NaturalGravity.Rules OFF = new NaturalGravity.Rules(0, 0, 0);

    @Test
    void aRockBigEnoughToPullNeverDrifts() {
        var small = new AsteroidBody(new Vec3(0, 100, 0), 3, 3, 3, ResourceLocation.fromNamespaceAndPath("void_reclaimer", "silicate"), 1L, AsteroidBody.Size.SMALL);
        var big = new AsteroidBody(new Vec3(0, 100, 0), 6, 6, 6, ResourceLocation.fromNamespaceAndPath("void_reclaimer", "silicate"), 1L, AsteroidBody.Size.SMALL);
        assertTrue(NaturalGravity.blocks(small) < 500 && NaturalGravity.blocks(big) >= 500, "the test rocks straddle 500 blocks");
        assertTrue(DriftingRocks.mayDrift(small, PULLS), "a rock too small to pull may drift");
        assertFalse(DriftingRocks.mayDrift(big, PULLS), "a rock that pulls, with its field and Dense Core where it was generated, may drift");
        assertTrue(DriftingRocks.mayDrift(big, OFF), "with natural gravity off, every rock may drift");
    }

    @Test
    void theSmallRocksNearPassOverTheOnesThatPull() {
        AsteroidField field = new AsteroidField(20261119L, new Vec3(0.5, 64, 0.5), 300);
        int fields = 0;
        for (int cx = -4; cx <= 4; cx++) {
            for (int cz = -4; cz <= 4; cz++) {
                // The middle of a cell, and as far as its corners: every rock of it and some of its neighbours'.
                Vec3 at = new Vec3((cx + 0.5) * AsteroidField.CELL, 0.5 * AsteroidField.CELL, (cz + 0.5) * AsteroidField.CELL);
                List<AsteroidBody> every = DriftingRocks.smallNear(field, -2032, 2032, at, AsteroidField.CELL, OFF);
                long pulling = every.stream().filter(body -> NaturalGravity.blocks(body) >= 500).count();
                if (pulling == 0 || pulling == every.size()) {
                    continue;
                }
                fields++;
                List<AsteroidBody> mayDrift = DriftingRocks.smallNear(field, -2032, 2032, at, AsteroidField.CELL, PULLS);
                assertEquals(every.stream().filter(body -> NaturalGravity.blocks(body) < 500).toList(), mayDrift,
                        "near " + at + ", the rocks that may drift are not the small ones that do not pull");
            }
        }
        assertTrue(fields >= 3, "only " + fields + " places had small rocks that pull and ones that do not: the test needs more");
    }
}
