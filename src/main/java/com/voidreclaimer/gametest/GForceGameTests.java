package com.voidreclaimer.gametest;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyCrash;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.flight.FlightStats;
import com.voidreclaimer.flight.GForce;
import com.voidreclaimer.flight.GForceMeter;
import com.voidreclaimer.flight.GForceTrack;
import com.voidreclaimer.flight.ThrusterFlight;
import com.voidreclaimer.network.GForceStatePayload;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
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

    /**
     * What a flying body's own client read (G-force, step 2b) is the server's reading for it, held to what its flight can do in a tick:
     * a word over that reads as the bound, one under it as itself, and one that is no number as nothing.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aClientsWordIsHeldToWhatItsFlightCanDo(GameTestHelper helper) {
        BlockPos pos = new BlockPos(483_000, 300, 0);
        NaniteGameTests.inLoadedArea(helper, pos, 3, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            try {
                Bodies.store(player, Bodies.preset(BuiltinBodies.SHIP));
                TestPlayers.endSpawnProtection(player);
                GForceMeter.tick(player);
                GForceTrack track = GForceMeter.track(player);
                double most = GForce.mostReported(FlightStats.of(player), GForceMeter.pull(player).length(), ThrusterFlight.weight(player),
                        Config.CLOUD_DRAG.get());
                helper.assertTrue(most > GForce.REPORT_ROOM && most < 500.0, "the bound for a Ship body was " + most + " g");
                double half = most / 2.0;
                GForceMeter.heard(player, 500.0);
                GForceMeter.tick(player);
                double capped = track.reading();
                GForceMeter.heard(player, half);
                GForceMeter.tick(player);
                double believed = track.reading();
                GForceMeter.tick(player);
                double kept = track.reading();
                GForceMeter.heard(player, Double.NaN);
                GForceMeter.tick(player);
                double garbled = track.reading();
                helper.assertTrue(Math.abs(capped - most) < 1e-6, "a client's 500 g read " + capped + " g, not the bound " + most);
                helper.assertTrue(believed == half, "a client's " + half + " g read " + believed + " g");
                helper.assertTrue(kept == half, "the client's last word was lost the tick after: " + kept + " g");
                helper.assertTrue(garbled == 0.0, "a word that is no number read " + garbled + " g");
                helper.assertTrue(!track.measured(), "a body its client flies was measured on the server");
            } finally {
                TestPlayers.remove(player);
            }
            helper.succeed();
        });
    }

    /** A seated body is moved by the server and measured there: what its client says is not heard. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aSeatedBodyIsNotTakenAtItsClientsWord(GameTestHelper helper) {
        BlockPos pos = new BlockPos(484_000, 80, 0);
        NaniteGameTests.inEntityTickingArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            ArmorStand seat = new ArmorStand(EntityType.ARMOR_STAND, level);
            try {
                TestPlayers.endSpawnProtection(player);
                seat.setNoGravity(true);
                seat.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
                level.addFreshEntity(seat);
                helper.assertTrue(player.startRiding(seat, true), "the body should sit on the stand");
                for (int tick = 0; tick < 4; tick++) {
                    GForceMeter.heard(player, 8.0);
                    GForceMeter.tick(player);
                }
                GForceTrack track = GForceMeter.track(player);
                helper.assertTrue(track.measured(), "a seated body was not measured on the server");
                helper.assertTrue(track.reading() < 0.5, "a seated body still in zero-G read " + track.reading() + " g: its client's 8 g was heard");
            } finally {
                seat.discard();
                TestPlayers.remove(player);
            }
            helper.succeed();
        });
    }

    /**
     * A player's HUD is told what its body feels when that changes, rounded as it shows it and with the config's limits, and not again
     * while nothing does (G-force, step 4).
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aPlayersHudIsToldOnlyOfAChange(GameTestHelper helper) {
        BlockPos pos = new BlockPos(485_000, 300, 0);
        NaniteGameTests.inLoadedArea(helper, pos, 3, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            Bodies.store(player, Bodies.preset(BuiltinBodies.SHIP));
            List<CustomPacketPayload> told = TestPlayers.record(player, GForceStatePayload.TYPE);
            GForceMeter.tick(player);
            int first = told.size();
            GForceMeter.tick(player);
            int still = told.size();
            GForceMeter.heard(player, 2.0);
            GForceMeter.tick(player);
            int pulled = told.size();
            // The load climbs about 0.05 g a tick toward 2 g, so it shows on the HUD's 0.1 g steps within a few ticks.
            for (int i = 0; i < 5; i++) {
                GForceMeter.tick(player);
            }
            List<CustomPacketPayload> all = List.copyOf(told);
            TestPlayers.stopRecording(player);
            TestPlayers.remove(player);
            helper.assertTrue(first <= 1, "one tick told the HUD " + first + " times");
            helper.assertTrue(still == first, "a tick that changed nothing told the HUD again");
            helper.assertTrue(pulled == still + 1, "a reading of 2 g was not told once: " + all);
            GForceStatePayload pull = (GForceStatePayload) all.get(pulled - 1);
            helper.assertTrue(pull.reading() == 2.0f, "the HUD was told " + pull.reading() + " g, not 2");
            helper.assertTrue(pull.heldLimit() == Config.GFORCE_HELD_LIMIT.get().floatValue()
                    && pull.instantLimit() == Config.GFORCE_INSTANT_LIMIT.get().floatValue(), "the HUD was told other limits: " + pull);
            helper.assertTrue(all.size() > pulled, "a climbing load was not told");
            GForceStatePayload last = (GForceStatePayload) all.get(all.size() - 1);
            helper.assertTrue(last.load() > 0f && last.load() < 2.0f, "the HUD was told a load of " + last.load() + " g after six ticks at 2");
            helper.succeed();
        });
    }
}
