package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.asteroid.AsteroidBody;
import com.voidreclaimer.asteroid.AsteroidChunkGenerator;
import com.voidreclaimer.asteroid.AsteroidField;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.space.GravityField;
import com.voidreclaimer.space.GravityFields;
import com.voidreclaimer.space.NaturalFields;
import com.voidreclaimer.space.NaturalGravity;
import com.voidreclaimer.space.SpawnHandler;
import com.voidreclaimer.space.ZeroGravity;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Held bodies plan step 3.4: the gravity of big asteroids. Natural gravity is paused on the GameTest server ({@code TestEventListeners});
 * a test here turns it on for its own run, in a batch of its own, and pauses it again.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class NaturalGravityGameTests {
    private NaturalGravityGameTests() {}

    /** The first rock near the origin that {@code wanted} takes. */
    private static AsteroidBody firstBody(AsteroidField field, Predicate<AsteroidBody> wanted) {
        for (int r = 0; r < 8; r++) {
            for (int cx = -r; cx <= r; cx++) {
                for (int cz = -r; cz <= r; cz++) {
                    for (int cy = -1; cy <= 0; cy++) {
                        for (AsteroidBody body : field.bodiesIn(cx, cy, cz)) {
                            if (wanted.test(body)) {
                                return body;
                            }
                        }
                    }
                }
            }
        }
        throw new IllegalStateException("no such rock near the origin");
    }

    private static Vec3 above(AsteroidBody body) {
        return body.center().add(0.0, body.maxExtent() + 4.0, 0.0);
    }

    /** Beside {@code body}, {@code by} blocks past its field's edge (inside it when negative). */
    private static Vec3 beside(AsteroidBody body, NaturalGravity.Rules rules, double by) {
        return body.center().add(body.maxExtent() * rules.reach() + by, 0.0, 0.0);
    }

    /**
     * A large rock of the real world pulls toward its middle at the configured strength, out to its reach and no further; a small rock
     * pulls nothing; and an item let go above the large one falls to it, where before it hung still.
     */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "natural_gravity")
    public static void aBigAsteroidPullsAndASmallOneDoesNot(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        Long seed = space.getExistingDataOrNull(ModAttachments.ASTEROID_SEED);
        helper.assertTrue(seed != null && seed == space.getSeed(), "deep space carries no seed for its clients: " + seed);
        AsteroidField field = new AsteroidField(space.getSeed(), SpawnHandler.spawnPosition(), AsteroidChunkGenerator.SPAWN_CLEARANCE);
        NaturalGravity.Rules rules = NaturalFields.rules();
        // A rock with no other rock's field at the places measured (a satellite's can lie over its parent's), whatever the seed.
        NaturalGravity.Cells cells = (cx, cy, cz) -> NaturalGravity.fieldsIn(field, cx, cy, cz, rules);
        AsteroidBody big = firstBody(field, body -> body.size() == AsteroidBody.Size.LARGE
                && NaturalGravity.at(above(body), cells).size() == 1 && NaturalGravity.at(beside(body, rules, -1.0), cells).size() == 1
                && NaturalGravity.at(beside(body, rules, 1.0), cells).isEmpty());
        AsteroidBody small = firstBody(field, body -> NaturalGravity.blocks(body) < rules.minBlocks() * 0.8
                && NaturalGravity.at(body.center().add(0.0, body.maxExtent() + 1.0, 0.0), cells).isEmpty());
        double strength = rules.strength() * GravityField.NORMAL;
        Vec3 above = above(big);
        Vec3 beside = beside(big, rules, -1.0);
        Vec3 past = beside(big, rules, 1.0);
        Vec3 onSmall = small.center().add(0.0, small.maxExtent() + 1.0, 0.0);
        helper.assertTrue(GravityFields.pull(space, above).lengthSqr() == 0.0, "natural gravity is not paused on the test server");
        NaturalFields.pause(false);
        try {
            Vec3 down = GravityFields.pull(space, above);
            helper.assertTrue(down.distanceTo(new Vec3(0.0, -strength, 0.0)) < 1.0E-9, "above the rock at " + big.center() + " the pull is " + down);
            helper.assertTrue(!ZeroGravity.isZeroG(space, BlockPos.containing(above)), "on top of a big rock things stand as on a planet");
            Vec3 across = GravityFields.pull(space, beside);
            helper.assertTrue(across.distanceTo(new Vec3(-strength, 0.0, 0.0)) < 1.0E-9, "beside it, near its reach, the pull is " + across);
            helper.assertTrue(ZeroGravity.isZeroG(space, BlockPos.containing(beside)), "a sideways pull let things stand");
            helper.assertTrue(GravityFields.pull(space, past).lengthSqr() == 0.0, "past its reach it pulls " + GravityFields.pull(space, past));
            helper.assertTrue(GravityFields.pull(space, onSmall).lengthSqr() == 0.0,
                    "a rock of " + (int) NaturalGravity.blocks(small) + " blocks pulls " + GravityFields.pull(space, onSmall));
        } catch (RuntimeException failed) {
            NaturalFields.pause(true);
            throw failed;
        }
        BlockPos where = BlockPos.containing(above);
        ItemEntity[] item = new ItemEntity[1];
        double[] hung = new double[1];
        NaturalFields.pause(true);
        NaniteGameTests.inEntityTickingArea(helper, space, where, 1, () -> {
            item[0] = new ItemEntity(space, above.x, above.y, above.z, new ItemStack(Items.COBBLESTONE), 0.0, 0.0, 0.0);
            space.addFreshEntity(item[0]);
            helper.startSequence()
                    .thenIdle(20)
                    .thenExecute(() -> {
                        hung[0] = item[0].getY();
                        helper.assertTrue(Math.abs(hung[0] - above.y) < 0.05, "with natural gravity paused the item moved to " + item[0].position());
                        NaturalFields.pause(false);
                    })
                    .thenIdle(20)
                    .thenExecute(() -> {
                        NaturalFields.pause(true);
                        double fell = hung[0] - item[0].getY();
                        VoidReclaimer.LOGGER.info("Natural gravity: an item {} blocks above a rock of {} blocks fell {} in a second",
                                4, (int) NaturalGravity.blocks(big), String.format(java.util.Locale.ROOT, "%.2f", fell));
                        item[0].discard();
                        helper.assertTrue(fell > 1.0, "an item above a big rock fell " + fell + " blocks in a second");
                    })
                    .thenSucceed();
        });
    }
}
