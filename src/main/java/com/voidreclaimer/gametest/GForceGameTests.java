package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyCrash;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.flight.GForce;
import com.voidreclaimer.flight.GForceMeter;
import com.voidreclaimer.flight.GForceTrack;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.vehicle.Minecart;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The G-force meter (G-force, step 2): what it reads for a mob, a crash and an entity type in the tag. Nothing is hurt yet. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class GForceGameTests {
    private GForceGameTests() {}

    /** A mob standing on the ground under vanilla's gravity feels 1 g, as an accelerometer on a table does. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aMobStandingOnTheGroundFeelsOneG(GameTestHelper helper) {
        helper.setBlock(new BlockPos(1, 1, 1), Blocks.STONE);
        ArmorStand stand = helper.spawn(EntityType.ARMOR_STAND, new Vec3(1.5, 2.0, 1.5));
        helper.runAfterDelay(10, () -> {
            GForceTrack track = GForceMeter.track(stand);
            helper.assertTrue(track != null && track.measured(), "the meter did not measure a mob");
            helper.assertTrue(Math.abs(track.reading() - 1.0) < 0.05, "a standing mob read " + track.reading() + " g, not 1");
            stand.discard();
            helper.succeed();
        });
    }

    /** In zero-G a still mob feels nothing, and one pushed to 0.8 blocks a tick in one tick feels the push: 10 g. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aStillMobInZeroGFeelsNothingAndAPushReadsAsItsChange(GameTestHelper helper) {
        BlockPos pos = new BlockPos(480_000, 80, 0);
        NaniteGameTests.inEntityTickingArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ArmorStand stand = new ArmorStand(EntityType.ARMOR_STAND, level);
            stand.moveTo(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
            level.addFreshEntity(stand);
            helper.runAfterDelay(10, () -> {
                GForceTrack track = GForceMeter.track(stand);
                helper.assertTrue(track != null && track.measured(), "the meter did not measure a mob in deep space");
                helper.assertTrue(track.reading() < 0.05, "a still mob in zero-G read " + track.reading() + " g");
                stand.setDeltaMovement(0.8, 0.0, 0.0);
                helper.runAfterDelay(3, () -> {
                    stand.discard();
                    helper.assertTrue(track.peak() > 9.0 && track.peak() < 11.0, "a push to 0.8 blocks a tick peaked at " + track.peak() + " g, not 10");
                    helper.succeed();
                });
            });
        });
    }

    /** A gentle hit, under the safe speed, hurts nothing and still reads on the meter as its speed lost over a twentieth of a tick. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aCrashReadsOnTheMeter(GameTestHelper helper) {
        BlockPos pos = new BlockPos(481_000, 300, 0);
        NaniteGameTests.inLoadedArea(helper, pos, 3, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            Bodies.store(player, Bodies.preset(BuiltinBodies.SHIP));
            player.setHealth(player.getMaxHealth());
            TestPlayers.endSpawnProtection(player);
            float health = player.getHealth();
            GForceMeter.tick(player);
            BodyCrash.heard(player, new Vec3(0.0, 0.0, 0.2));
            GForceMeter.tick(player);
            GForceTrack track = GForceMeter.track(player);
            double reading = track.reading();
            boolean measured = track.measured();
            GForceMeter.tick(player);
            double after = track.reading();
            TestPlayers.remove(player);
            helper.assertTrue(player.getHealth() == health, "a hit at 4 blocks a second hurt");
            helper.assertTrue(Math.abs(reading - GForce.impact(0.2)) < 1e-6, "a hit at 4 blocks a second read " + reading + " g, not " + GForce.impact(0.2));
            helper.assertTrue(!measured, "a body its client flies was measured on the server");
            helper.assertTrue(after == 0.0, "the hit read again the tick after: " + after + " g");
            helper.succeed();
        });
    }

    /** An entity type in the tag feels G-force (the GameTest pack adds minecarts); one that is neither alive nor in the tag does not. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void anEntityTypeInTheTagFeelsGForce(GameTestHelper helper) {
        BlockPos pos = new BlockPos(482_000, 80, 0);
        NaniteGameTests.inEntityTickingArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            Minecart cart = new Minecart(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
            level.addFreshEntity(cart);
            ItemEntity item = new ItemEntity(level, pos.getX() + 2.5, pos.getY() + 0.5, pos.getZ() + 0.5, new ItemStack(Items.STICK));
            level.addFreshEntity(item);
            helper.runAfterDelay(5, () -> {
                GForceTrack track = GForceMeter.track(cart);
                boolean itemFeels = GForceMeter.track(item) != null;
                cart.discard();
                item.discard();
                helper.assertTrue(track != null && track.measured(), "a minecart in #void_reclaimer:feels_g_force was not measured");
                helper.assertTrue(!itemFeels, "an item, neither alive nor in the tag, felt G-force");
                helper.succeed();
            });
        });
    }
}
