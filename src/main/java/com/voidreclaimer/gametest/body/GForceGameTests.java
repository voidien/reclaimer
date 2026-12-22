package com.voidreclaimer.gametest.body;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyCrash;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.GForceBodyHarm;
import com.voidreclaimer.body.Parts;
import com.voidreclaimer.body.Wear;
import com.voidreclaimer.flight.GForce;
import com.voidreclaimer.flight.GForceMeter;
import com.voidreclaimer.flight.GForceTrack;
import com.voidreclaimer.flight.Handling;
import com.voidreclaimer.flight.ThrusterFlight;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestBodies;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.helper.HelperDrone;
import com.voidreclaimer.network.GForceStatePayload;
import com.voidreclaimer.network.HeldMovePayload;
import com.voidreclaimer.registry.ModEntities;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.space.hold.Holds;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.vehicle.Minecart;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/**
 * The G-force meter (G-force, step 2): what it reads for a mob, a crash and an entity type in the tag; and what it does to a player's body
 * over a limit (step 3a): the frame wears first, then the other sections, then health.
 */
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
        TestAreas.inEntityTickingArea(helper, pos, 2, () -> {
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

    /**
     * A gentle hit, under the speed whose spike is the instant limit (5 blocks a second), harms nothing and still reads on the meter as
     * its speed lost over a twentieth of a tick.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aCrashReadsOnTheMeter(GameTestHelper helper) {
        BlockPos pos = new BlockPos(481_000, 300, 0);
        TestAreas.inLoadedArea(helper, pos, 3, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            TestBodies.wear(helper, player, TestBodies.FREIGHTER);
            player.setHealth(player.getMaxHealth());
            TestPlayers.endSpawnProtection(player);
            float health = player.getHealth();
            GForceMeter.tick(player);
            BodyCrash.heard(player, new Vec3(0.0, 0.0, 0.1));
            GForceMeter.tick(player);
            GForceTrack track = GForceMeter.track(player);
            double reading = track.reading();
            double motion = track.motion();
            boolean measured = track.measured();
            GForceMeter.tick(player);
            double after = track.reading();
            float frame = com.voidreclaimer.body.Wear.condition(Bodies.data(player).section(Bodies.data(player).coreSocket()));
            TestPlayers.remove(player);
            helper.assertTrue(player.getHealth() == health && frame == 1f, "a hit at 2 blocks a second harmed: health " + player.getHealth() + ", frame " + frame);
            helper.assertTrue(motion == 0.0, "a hit read " + motion + " g as motion: the harm would charge a crash twice");
            helper.assertTrue(Math.abs(reading - GForce.impact(0.1)) < 1e-6, "a hit at 2 blocks a second read " + reading + " g, not " + GForce.impact(0.1));
            helper.assertTrue(!measured, "a body its client flies was measured on the server");
            helper.assertTrue(after == 0.0, "the hit read again the tick after: " + after + " g");
            helper.succeed();
        });
    }

    /** An entity type in the tag feels G-force (the GameTest pack adds minecarts); one that is neither alive nor in the tag does not. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void anEntityTypeInTheTagFeelsGForce(GameTestHelper helper) {
        BlockPos pos = new BlockPos(482_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, pos, 2, () -> {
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
        TestAreas.inLoadedArea(helper, pos, 3, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            try {
                TestBodies.wear(helper, player, TestBodies.FREIGHTER);
                TestPlayers.endSpawnProtection(player);
                GForceMeter.tick(player);
                GForceTrack track = GForceMeter.track(player);
                double most = GForce.mostReported(Handling.of(player), GForceMeter.pull(player).length(), ThrusterFlight.weight(player),
                        Config.CLOUD_DRAG.get());
                helper.assertTrue(most > GForce.REPORT_ROOM && most < 500.0, "the bound for a freighter was " + most + " g");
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
        TestAreas.inEntityTickingArea(helper, pos, 2, () -> {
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
        TestAreas.inLoadedArea(helper, pos, 3, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            TestBodies.wear(helper, player, TestBodies.FREIGHTER);
            TestPlayers.Recorder told = TestPlayers.record(player, GForceStatePayload.TYPE);
            GForceMeter.tick(player);
            int first = told.count(GForceStatePayload.class);
            GForceMeter.tick(player);
            int still = told.count(GForceStatePayload.class);
            GForceMeter.heard(player, 2.0);
            GForceMeter.tick(player);
            int pulled = told.count(GForceStatePayload.class);
            // The load climbs about 0.05 g a tick toward 2 g, so it shows on the HUD's 0.1 g steps within a few ticks.
            for (int i = 0; i < 5; i++) {
                GForceMeter.tick(player);
            }
            List<GForceStatePayload> all = told.all(GForceStatePayload.class);
            TestPlayers.stopRecording(player);
            TestPlayers.remove(player);
            helper.assertTrue(first <= 1, "one tick told the HUD " + first + " times");
            helper.assertTrue(still == first, "a tick that changed nothing told the HUD again");
            helper.assertTrue(pulled == still + 1, "a reading of 2 g was not told once: " + all);
            GForceStatePayload pull = all.get(pulled - 1);
            helper.assertTrue(pull.reading() == 2.0f, "the HUD was told " + pull.reading() + " g, not 2");
            helper.assertTrue(pull.heldLimit() == Config.GFORCE_HELD_LIMIT.get().floatValue()
                    && pull.instantLimit() == Config.GFORCE_INSTANT_LIMIT.get().floatValue(), "the HUD was told other limits: " + pull);
            helper.assertTrue(all.size() > pulled, "a climbing load was not told");
            GForceStatePayload last = all.get(all.size() - 1);
            helper.assertTrue(last.load() > 0f && last.load() < 2.0f, "the HUD was told a load of " + last.load() + " g after six ticks at 2");
            helper.succeed();
        });
    }

    /** {@code ticks} hits of 40 g in a row: the held load climbs past the 10 g limit in about 12 ticks. Nothing moves the body. */
    private static GForceTrack overload(ServerPlayer player, int ticks) {
        for (int tick = 0; tick < ticks; tick++) {
            GForceMeter.impact(player, GForce.speedForImpact(40.0));
            GForceMeter.tick(player);
        }
        return GForceMeter.track(player);
    }

    /** A survival freighter (the test pack's big body) at full health in deep space, its spawn grace over. */
    private static ServerPlayer freighter(GameTestHelper helper, BlockPos pos) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        TestBodies.wear(helper, player, TestBodies.FREIGHTER);
        player.setHealth(player.getMaxHealth());
        TestPlayers.endSpawnProtection(player);
        player.invulnerableTime = 0;
        return player;
    }

    /**
     * A held load over the limit wears the body's frame, its core section, while it has room, and nothing else: no other section, no health.
     * 30 ticks at 40 g take about 0.29 of its health in all, under the frame's room of half its condition.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aLoadOverTheHeldLimitWearsTheFrameFirst(GameTestHelper helper) {
        BlockPos pos = new BlockPos(486_000, 300, 0);
        TestAreas.inLoadedArea(helper, pos, 3, () -> {
            ServerPlayer player = freighter(helper, pos);
            try {
                float health = player.getHealth();
                GForceTrack track = overload(player, 30);
                BodyData body = Bodies.data(player);
                helper.assertTrue(track.load() > Config.GFORCE_HELD_LIMIT.get(), "30 ticks of 40 g left a load of only " + track.load() + " g");
                float frame = Wear.condition(body.core());
                helper.assertTrue(frame < 0.9f, "a load of " + track.load() + " g wore the frame only to " + frame);
                body.sections().forEach((socket, section) -> helper.assertTrue(socket.equals(body.coreSocket()) || Wear.condition(section) == 1f,
                        "the frame had room, yet " + socket + " wore to " + Wear.condition(section)));
                helper.assertTrue(!body.modules().isEmpty(), "the freighter has no modules to leave unworn");
                body.modules().forEach((mount, module) -> helper.assertTrue(Wear.condition(module) == 1f,
                        "the frame had room, yet the module on " + mount + " wore to " + Wear.condition(module)));
                helper.assertTrue(player.getHealth() == health, "the frame had room, yet health went from " + health + " to " + player.getHealth());
            } finally {
                TestPlayers.remove(player);
            }
            helper.succeed();
        });
    }

    /**
     * Harm past what the frame has room for goes to the other sections and the modules, and past theirs to health, as a share of it under
     * the plating. No section or module wears below half its condition, where it would start to lose effect and the body health without a hurt.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void harmPastTheFrameWearsTheOtherSectionsThenHurts(GameTestHelper helper) {
        BlockPos pos = new BlockPos(487_000, 300, 0);
        TestAreas.inLoadedArea(helper, pos, 3, () -> {
            ServerPlayer player = freighter(helper, pos);
            try {
                BodyData body = Bodies.data(player);
                BodyData worn = body;
                for (String socket : body.sections().keySet()) {
                    worn = worn.withSection(socket, Wear.withCondition(body.section(socket), 0.8f));
                }
                helper.assertTrue(!body.modules().isEmpty(), "the freighter has no modules to wear");
                for (BodyData.Mount mount : body.modules().keySet()) {
                    worn = worn.withModule(mount, Wear.withCondition(body.module(mount), 0.8f));
                }
                Bodies.store(player, worn);
                GForceMeter.tick(player);
                GForceTrack track = GForceMeter.track(player);
                GForceBodyHarm.harm(player, track, 0.1);
                BodyData first = Bodies.data(player);
                helper.assertTrue(Wear.condition(first.core()) < 0.8f, "a tenth of harm did not wear the frame: " + Wear.condition(first.core()));
                first.sections().forEach((socket, section) -> helper.assertTrue(socket.equals(first.coreSocket()) || Wear.condition(section) == 0.8f,
                        "the frame had room, yet " + socket + " wore to " + Wear.condition(section)));
                first.modules().forEach((mount, module) -> helper.assertTrue(Wear.condition(module) == 0.8f,
                        "the frame had room, yet the module on " + mount + " wore to " + Wear.condition(module)));
                // What the frame took of a tenth says how much of each amount it takes: its room is then what takes it down to half.
                float frameNow = Wear.condition(first.core());
                double rate = (0.8f - frameNow) / 0.1;
                double frameRoom = Wear.room(player, first.coreSocket());
                helper.assertTrue(Math.abs(frameRoom - (frameNow - Wear.FULL_EFFECT) / rate) < 0.01,
                        "a frame at " + frameNow + " that takes " + rate + " of each amount has room for " + frameRoom + ", not what takes it to half");
                double rooms = 0.0;
                for (String socket : first.sections().keySet()) {
                    rooms += Wear.room(player, socket);
                }
                int light = 0;
                for (BodyData.Mount mount : first.modules().keySet()) {
                    double room = Wear.room(player, mount);
                    helper.assertTrue(room > 0.0, "a module at 0.8 has no room on " + mount);
                    // By its mass against its section's (the owner's answer of 2026-11-14, row n1114b-module-room); a preset carries no relic.
                    float weight = Wear.moduleWeight(Parts.module(first.module(mount)).mass(), Parts.section(first.section(mount.socket())).mass(),
                            Config.GFORCE_MODULE_ROOM_FLOOR.get().floatValue());
                    double whole = Wear.condition(first.module(mount)) - Wear.FULL_EFFECT;
                    helper.assertTrue(Math.abs(room - whole * weight) < 1e-4, "the module on " + mount + " of weight " + weight + " has room for " + room
                            + ", not " + whole * weight);
                    if (weight < 1f) {
                        light++;
                    }
                    rooms += room;
                }
                helper.assertTrue(light > 0, "the freighter has no module lighter than its section: nothing here weighs a module's room");
                float health = player.getHealth();
                float spared = Bodies.healthUnderPlating(player);
                GForceBodyHarm.harm(player, track, rooms + 0.25);
                GForceBodyHarm.pay(player, track);
                BodyData after = Bodies.data(player);
                after.sections().forEach((socket, section) -> helper.assertTrue(Math.abs(Wear.condition(section) - Wear.FULL_EFFECT) < 0.01f,
                        "harm past every section's room left " + socket + " at " + Wear.condition(section) + ", not " + Wear.FULL_EFFECT));
                after.modules().forEach((mount, module) -> helper.assertTrue(Math.abs(Wear.condition(module) - Wear.FULL_EFFECT) < 0.01f,
                        "harm past every part's room left the module on " + mount + " at " + Wear.condition(module) + ", not " + Wear.FULL_EFFECT));
                float expected = health - 0.25f * spared;
                helper.assertTrue(Math.abs(player.getHealth() - expected) < 0.01f,
                        "harm a quarter past every section's room left health at " + player.getHealth() + ", not " + expected);
            } finally {
                TestPlayers.remove(player);
            }
            helper.succeed();
        });
    }

    /**
     * A hurt that something refuses (here an invulnerable body; in the game a respawn's grace or an addon) is lost, not kept to be charged when
     * the body can be hurt again: {@code GForceBodyHarm.pay} clears what is owed as it takes it. The same owed hurts a body that can take it.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aRefusedGForceHurtIsLostNotChargedLater(GameTestHelper helper) {
        BlockPos pos = new BlockPos(501_000, 300, 0);
        TestAreas.inLoadedArea(helper, pos, 3, () -> {
            ServerPlayer player = freighter(helper, pos);
            float full;
            float spared;
            float refused;
            double owedAfterRefusal;
            float later;
            float hurt;
            try {
                GForceMeter.tick(player);
                GForceTrack track = GForceMeter.track(player);
                full = player.getHealth();
                spared = Bodies.healthUnderPlating(player);
                // Three health points of harm: over the least that hurts (1), and well under what the body has.
                double share = 3.0 / spared;
                track.paid();
                track.owe(share);
                player.setInvulnerable(true);
                GForceBodyHarm.pay(player, track);
                refused = player.getHealth();
                owedAfterRefusal = track.owe(0.0);
                player.setInvulnerable(false);
                player.invulnerableTime = 0;
                GForceBodyHarm.pay(player, track);
                later = player.getHealth();
                track.owe(share);
                GForceBodyHarm.pay(player, track);
                hurt = player.getHealth();
            } finally {
                player.setInvulnerable(false);
                TestPlayers.remove(player);
            }
            String facts = String.format(java.util.Locale.ROOT, "health %.2f of the body's %.2f under its plating: %.2f after the refused hurt, %.2f once it could be hurt, %.2f after "
                    + "the same owed again; still owed after the refusal %.4f", full, spared, refused, later, hurt, owedAfterRefusal);
            helper.assertTrue(spared > 4f, "the freighter has too little health to try this on: " + facts);
            helper.assertTrue(refused == full, "an invulnerable body was hurt: " + facts);
            helper.assertTrue(owedAfterRefusal == 0.0, "the refused hurt is still owed: " + facts);
            helper.assertTrue(later == full, "the refused hurt was charged when the body could be hurt: " + facts);
            helper.assertTrue(Math.abs((full - hurt) - 3.0f) < 0.05f, "the same owed did not hurt a body that can take it by 3: " + facts);
            helper.succeed();
        });
    }

    /** A listener of GForceEvent can spare a body (the GameTest listener cancels it for a tagged player): nothing wears, nothing hurts. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aGForceEventCanSpareABody(GameTestHelper helper) {
        BlockPos pos = new BlockPos(488_000, 300, 0);
        TestAreas.inLoadedArea(helper, pos, 3, () -> {
            ServerPlayer player = freighter(helper, pos);
            try {
                player.addTag(TestEventListeners.NO_G_FORCE);
                float health = player.getHealth();
                GForceTrack track = overload(player, 40);
                float frame = Wear.condition(Bodies.data(player).core());
                helper.assertTrue(track.load() > Config.GFORCE_HELD_LIMIT.get(), "40 ticks of 40 g left a load of only " + track.load() + " g");
                helper.assertTrue(frame == 1f, "a cancelled GForceEvent still wore the frame to " + frame);
                helper.assertTrue(player.getHealth() == health, "a cancelled GForceEvent still hurt");
            } finally {
                TestPlayers.remove(player);
            }
            helper.succeed();
        });
    }

    /**
     * A seated body flung 15 blocks in one tick (187.5 g) is harmed at once, over the instant limit, and wears its frame; a crash's spike as
     * big is not, as a crash still hurts by its own rule until it is folded in (G-force, step 3a).
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aSeatedBodyFlungPastTheInstantLimitWearsItsFrame(GameTestHelper helper) {
        BlockPos pos = new BlockPos(489_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = freighter(helper, pos);
            ArmorStand seat = new ArmorStand(EntityType.ARMOR_STAND, level);
            try {
                seat.setNoGravity(true);
                seat.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
                level.addFreshEntity(seat);
                helper.assertTrue(player.startRiding(seat, true), "the body should sit on the stand");
                for (int tick = 0; tick < 3; tick++) {
                    GForceMeter.tick(player);
                }
                GForceMeter.impact(player, GForce.speedForImpact(187.5));
                GForceMeter.tick(player);
                GForceTrack track = GForceMeter.track(player);
                float afterHit = Wear.condition(Bodies.data(player).core());
                helper.assertTrue(track.reading() > 180.0, "the crash's spike read " + track.reading() + " g");
                helper.assertTrue(afterHit == 1f, "a crash's spike wore the frame to " + afterHit + ": a crash would be charged twice");
                player.setPos(player.getX() + 15.0, player.getY(), player.getZ());
                GForceMeter.tick(player);
                float flung = Wear.condition(Bodies.data(player).core());
                helper.assertTrue(track.motion() > 180.0, "a fling of 15 blocks in a tick read " + track.motion() + " g");
                helper.assertTrue(flung < 1f, "a fling at " + track.motion() + " g did not wear the frame");
            } finally {
                seat.discard();
                TestPlayers.remove(player);
            }
            helper.succeed();
        });
    }
    /** A listener of GForceEvent can change the harm (the GameTest listener sets a tenth for a tagged player): a fling takes just that. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aGForceEventCanSetTheHarm(GameTestHelper helper) {
        BlockPos pos = new BlockPos(490_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = freighter(helper, pos);
            ArmorStand seat = new ArmorStand(EntityType.ARMOR_STAND, level);
            try {
                player.addTag(TestEventListeners.G_FORCE_TENTH);
                seat.setNoGravity(true);
                seat.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
                level.addFreshEntity(seat);
                helper.assertTrue(player.startRiding(seat, true), "the body should sit on the stand");
                for (int tick = 0; tick < 3; tick++) {
                    GForceMeter.tick(player);
                }
                String frame = Bodies.data(player).coreSocket();
                float before = Wear.room(player, frame);
                player.setPos(player.getX() + 15.0, player.getY(), player.getZ());
                GForceMeter.tick(player);
                GForceTrack track = GForceMeter.track(player);
                float took = before - Wear.room(player, frame);
                helper.assertTrue(track.motion() > 180.0, "a fling of 15 blocks in a tick read " + track.motion() + " g");
                helper.assertTrue(Math.abs(took - 0.1f) < 0.005f, "a harm set to a tenth took " + took + " of the frame's room");
            } finally {
                seat.discard();
                TestPlayers.remove(player);
            }
            helper.succeed();
        });
    }
    /**
     * A held player's moves come from its client, one a tick; after a server hitch they come bunched, two in one tick and none in the next,
     * which read as a jolt of several g that never happened. The meter reads nothing across such ticks, and reads again after.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "gforce_held")
    public static void aHeldPlayersBunchedMovesReadAsNoJolt(GameTestHelper helper) {
        BlockPos pos = new BlockPos(491_000, 230, 0);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                Vec3 start = deck.world(deck.local(-1.5, 0.0, -3.5));
                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, start.x, start.y, start.z);
                try {
                    Holds.hold(player, deck.ship(), Direction.UP, HeldDecks.PULL);
                    Holds.takeMoves(player);
                    Vec3 along = new Vec3(0.0, 0.0, 0.175);
                    int[] step = {0};
                    Runnable move = () -> {
                        step[0]++;
                        Holds.acceptMove(player, new HeldMovePayload(deck.ship().getUniqueId(), Direction.UP, deck.local(-1.5, 0.0, -3.5 + step[0] * 0.175), along));
                    };
                    GForceTrack track = GForceMeter.track(player);
                    for (int tick = 0; tick < 6; tick++) {
                        move.run();
                        GForceMeter.tick(player);
                    }
                    double steady = track.reading();
                    boolean measured = track.measured();
                    // Two moves in one tick, none in the next, then one a tick again.
                    move.run();
                    move.run();
                    GForceMeter.tick(player);
                    double bunched = track.reading();
                    GForceMeter.tick(player);
                    double gap = track.reading();
                    double after = 0.0;
                    for (int tick = 0; tick < 3; tick++) {
                        move.run();
                        GForceMeter.tick(player);
                        after = Math.max(after, track.reading());
                    }
                    // It stops dead: 0.175 blocks a tick lost in one tick, 2.19 g, read as ever.
                    Holds.acceptMove(player, new HeldMovePayload(deck.ship().getUniqueId(), Direction.UP, deck.local(-1.5, 0.0, -3.5 + step[0] * 0.175), Vec3.ZERO));
                    GForceMeter.tick(player);
                    double stop = track.reading();
                    String facts = String.format(java.util.Locale.ROOT, "walking %.3f g (measured %s), two moves in a tick %.3f g, none %.3f g, after %.3f g, a stop %.3f g",
                            steady, measured, bunched, gap, after, stop);
                    helper.assertTrue(measured && steady < 0.5, "a steady walk did not read steady: " + facts);
                    helper.assertTrue(bunched < 0.5 && gap < 0.5 && after < 0.5, "bunched moves read as a jolt: " + facts);
                    helper.assertTrue(Math.abs(stop - 0.175 / GForce.G) < 0.1, "the meter did not read again after the bunch: " + facts);
                } finally {
                    Holds.release(player);
                    TestPlayers.remove(player);
                    deck.remove(space);
                }
                helper.succeed();
            });
        });
    }
    /**
     * A debris rock that strikes a still body (BodyCrash.struck) reads on the meter as its speed spent over a twentieth of a tick, as a
     * crash does; one a listener calls off (BodyCrashEvent, the GameTest listener for a tagged player) reads nothing.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aRockThatStrikesABodyReadsOnTheMeter(GameTestHelper helper) {
        BlockPos pos = new BlockPos(500_000, 300, 0);
        TestAreas.inEntityTickingArea(helper, pos, 2, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            ServerPlayer player = freighter(helper, pos);
            try {
                GForceMeter.tick(player);
                Vec3 speed = new Vec3(0.0, 0.0, -0.5);
                com.voidreclaimer.weather.DebrisRock rock = strike(space, player, speed);
                GForceMeter.tick(player);
                GForceTrack track = GForceMeter.track(player);
                double struck = track.reading();
                helper.assertTrue(rock.isRemoved(), "the rock flew past the body");
                player.addTag(TestEventListeners.NO_CRASH);
                GForceMeter.tick(player);
                com.voidreclaimer.weather.DebrisRock second = strike(space, player, speed);
                GForceMeter.tick(player);
                double calledOff = track.reading();
                helper.assertTrue(second.isRemoved(), "the second rock flew past the body");
                helper.assertTrue(Math.abs(struck - GForce.impact(0.5)) < 1e-6, "a rock striking at 10 blocks a second read " + struck + " g, not " + GForce.impact(0.5));
                helper.assertTrue(calledOff == 0.0, "a strike at 10 blocks a second that was called off read " + calledOff + " g");
            } finally {
                TestPlayers.remove(player);
            }
            helper.succeed();
        });
    }

    /** A debris rock launched at {@code player}'s middle from eight blocks along {@code speed}'s other way, flown until it ends. */
    private static com.voidreclaimer.weather.DebrisRock strike(ServerLevel space, ServerPlayer player, Vec3 speed) {
        Vec3 middle = player.getBoundingBox().getCenter();
        com.voidreclaimer.weather.DebrisRock rock = com.voidreclaimer.weather.DebrisRock.launch(space, middle.subtract(speed.normalize().scale(8.0)), speed);
        for (int tick = 0; tick < 60 && !rock.isRemoved(); tick++) {
            rock.tickCount++;
            rock.tick();
        }
        return rock;
    }

    /**
     * A crash a listener calls off (BodyCrashEvent; the GameTest listener cancels it for a tagged player) reads nothing on the meter, so
     * it builds no load that would harm the body after; the same crash let through reads as ever.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aCrashCalledOffReadsNothing(GameTestHelper helper) {
        BlockPos pos = new BlockPos(492_000, 300, 0);
        TestAreas.inLoadedArea(helper, pos, 3, () -> {
            ServerPlayer player = freighter(helper, pos);
            try {
                player.addTag(TestEventListeners.NO_CRASH);
                GForceMeter.tick(player);
                BodyCrash.heard(player, new Vec3(0.0, 0.0, 0.5));
                GForceMeter.tick(player);
                GForceTrack track = GForceMeter.track(player);
                double calledOff = track.reading();
                player.removeTag(TestEventListeners.NO_CRASH);
                BodyCrash.heard(player, new Vec3(0.0, 0.0, 0.5));
                GForceMeter.tick(player);
                double letThrough = track.reading();
                helper.assertTrue(calledOff == 0.0, "a crash at 10 blocks a second that was called off read " + calledOff + " g");
                helper.assertTrue(Math.abs(letThrough - GForce.impact(0.5)) < 1e-6, "the same crash let through read " + letThrough + " g, not " + GForce.impact(0.5));
            } finally {
                TestPlayers.remove(player);
            }
            helper.succeed();
        });
    }

    /** A pig in deep space, read twice where it is (so the next read has a speed to change from), and the level it is in. */
    private static Pig stillPig(GameTestHelper helper, BlockPos pos) {
        ServerLevel level = TestPlayers.deepSpace(helper);
        Pig pig = EntityType.PIG.create(level);
        pig.moveTo(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
        pig.setNoAi(true);
        level.addFreshEntity(pig);
        pig.invulnerableTime = 0;
        GForceMeter.tick(pig);
        GForceMeter.tick(pig);
        return pig;
    }

    /** A move in one tick from still that reads 93.75 g, half again the 62.5 g instant limit. */
    private static final double FLING = 7.5;

    /** Moves {@code entity} {@code blocks} along x since the meter's last read, and reads it: a move of {@link #FLING} from still is 93.75 g. */
    private static void moveAndRead(net.minecraft.world.entity.Entity entity, double blocks) {
        entity.setPos(entity.getX() + blocks, entity.getY(), entity.getZ());
        GForceMeter.tick(entity);
    }

    /**
     * A mob is harmed plainly (G-force, step 3b): a pig flung 7.5 blocks a tick from still (93.75 g, half again the 62.5 g instant limit) loses a
     * quarter of {@code crash.atTopSpeed} of its health, as a mob's own top is the limit, so twice the limit takes that share of it.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aMobFlungPastTheInstantLimitIsHurt(GameTestHelper helper) {
        BlockPos pos = new BlockPos(493_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, pos, 3, () -> {
            Pig pig = stillPig(helper, pos);
            float before = pig.getHealth();
            moveAndRead(pig, FLING);
            float after = pig.getHealth();
            pig.discard();
            float expected = 0.25f * Config.CRASH_AT_TOP_SPEED.get().floatValue() * pig.getMaxHealth();
            helper.assertTrue(Math.abs(before - after - expected) < 0.05f, "a pig flung at 93.75 g lost " + (before - after) + " health, not " + expected);
            helper.succeed();
        });
    }

    /**
     * A landing is vanilla's fall to charge: the tick a mob lands in (LivingFallEvent) and the next read no harm at once, though the
     * landing moved it 93.75 g and the next tick stopped it as hard; the tick after, the same fling hurts.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aMobsLandingIsLeftToItsFall(GameTestHelper helper) {
        BlockPos pos = new BlockPos(494_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, pos, 3, () -> {
            Pig pig = stillPig(helper, pos);
            float before = pig.getHealth();
            NeoForge.EVENT_BUS.post(new LivingFallEvent(pig, 4.0f, 1.0f));
            moveAndRead(pig, FLING);
            float afterLanding = pig.getHealth();
            moveAndRead(pig, 0.0);
            float afterStop = pig.getHealth();
            moveAndRead(pig, -FLING);
            float afterFling = pig.getHealth();
            pig.discard();
            helper.assertTrue(afterLanding == before, "the tick a pig landed in hurt it by " + (before - afterLanding));
            helper.assertTrue(afterStop == before, "the tick after a pig landed hurt it by " + (before - afterStop));
            helper.assertTrue(afterFling < before - 1.0f, "a fling two ticks after a landing did not hurt: " + before + " to " + afterFling);
            helper.succeed();
        });
    }

    /**
     * A horse, a llama and a camel have falls of their own that never fire LivingFallEvent ({@code mixin/HorseFallMixin}): each one's real
     * {@code causeFallDamage} covers the landing as a pig's event does, and the same fling two ticks later hurts.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aHorsesLandingIsLeftToItsFallToo(GameTestHelper helper) {
        BlockPos pos = new BlockPos(499_600, 80, 0);
        TestAreas.inEntityTickingArea(helper, pos, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            List<String> problems = new ArrayList<>();
            for (EntityType<? extends net.minecraft.world.entity.animal.horse.AbstractHorse> type : List.of(EntityType.HORSE, EntityType.LLAMA, EntityType.CAMEL)) {
                net.minecraft.world.entity.animal.horse.AbstractHorse mob = type.create(level);
                mob.moveTo(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
                mob.setNoAi(true);
                level.addFreshEntity(mob);
                mob.invulnerableTime = 0;
                GForceMeter.tick(mob);
                GForceMeter.tick(mob);
                float before = mob.getHealth();
                // A fall of 4 blocks: under what hurts a horse, so only the G-force reading could harm it.
                mob.causeFallDamage(4.0f, 1.0f, level.damageSources().fall());
                moveAndRead(mob, FLING);
                float afterLanding = mob.getHealth();
                moveAndRead(mob, 0.0);
                float afterStop = mob.getHealth();
                moveAndRead(mob, -FLING);
                float afterFling = mob.getHealth();
                mob.discard();
                String name = EntityType.getKey(type).getPath();
                if (afterLanding != before) {
                    problems.add("the tick a " + name + " landed in hurt it by " + (before - afterLanding));
                }
                if (afterStop != before) {
                    problems.add("the tick after a " + name + " landed hurt it by " + (before - afterStop));
                }
                if (!(afterFling < before - 1.0f)) {
                    problems.add("a fling two ticks after a " + name + "'s landing did not hurt: " + before + " to " + afterFling);
                }
            }
            helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
            helper.succeed();
        });
    }

    /**
     * A helper drone, which has no health, counts as one point: moved 2 blocks a tick (25 g, under the limit) and stopped it is unharmed;
     * flung 13 blocks a tick (162.5 g, where half the share over the 62.5 g limit passes its one point) it breaks and drops as its item.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aHelperDroneFlungHardBreaksToItsItem(GameTestHelper helper) {
        BlockPos pos = new BlockPos(495_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, pos, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            HelperDrone drone = new HelperDrone(ModEntities.HELPER_DRONE.get(), level);
            drone.moveTo(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
            level.addFreshEntity(drone);
            GForceMeter.tick(drone);
            GForceMeter.tick(drone);
            moveAndRead(drone, 2.0);
            moveAndRead(drone, 0.0);
            boolean gentleBroke = drone.isRemoved();
            moveAndRead(drone, -13.0);
            boolean broke = drone.isRemoved();
            drone.discard();
            List<ItemEntity> drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(12.0),
                    item -> item.getItem().is(ModItems.HELPER_DRONE.get()));
            drops.forEach(ItemEntity::discard);
            helper.assertTrue(!gentleBroke, "a drone moved at 25 g broke");
            helper.assertTrue(broke, "a drone flung at 162.5 g did not break");
            helper.assertTrue(drops.size() == 1, "a broken drone dropped " + drops.size() + " drone items, not 1");
            helper.succeed();
        });
    }

    /** A GForceEvent cancelled for a mob (the GameTest listener, for a tagged entity) spares it. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aGForceEventCanSpareAMob(GameTestHelper helper) {
        BlockPos pos = new BlockPos(496_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, pos, 3, () -> {
            Pig pig = stillPig(helper, pos);
            pig.addTag(TestEventListeners.NO_G_FORCE);
            float before = pig.getHealth();
            moveAndRead(pig, FLING);
            float after = pig.getHealth();
            pig.discard();
            helper.assertTrue(after == before, "a pig whose G-force was called off lost " + (before - after) + " health");
            helper.succeed();
        });
    }

    /**
     * A teleport is no flight (EntityTeleportEvent): a pig that hops 8 blocks reads nothing and is unharmed, where 8 blocks in a tick read
     * as flight would be 100 g, past the limit.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aTeleportReadsNothing(GameTestHelper helper) {
        BlockPos pos = new BlockPos(497_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, pos, 3, () -> {
            Pig pig = stillPig(helper, pos);
            float before = pig.getHealth();
            EntityTeleportEvent.TeleportCommand hop = new EntityTeleportEvent.TeleportCommand(pig, pig.getX() + 8.0, pig.getY(), pig.getZ());
            boolean called = NeoForge.EVENT_BUS.post(hop).isCanceled();
            pig.teleportTo(hop.getTargetX(), hop.getTargetY(), hop.getTargetZ());
            GForceMeter.tick(pig);
            GForceTrack track = GForceMeter.track(pig);
            double landed = track.reading();
            GForceMeter.tick(pig);
            double after = track.reading();
            float health = pig.getHealth();
            pig.discard();
            helper.assertTrue(!called, "a listener called the teleport off");
            helper.assertTrue(landed < 0.5 && after < 0.5, "a teleport of 8 blocks read " + landed + " g, then " + after + " g");
            helper.assertTrue(health == before, "a teleport of 8 blocks hurt a pig by " + (before - health));
            helper.succeed();
        });
    }

    /**
     * What a player's client steers, a saddled horse, and the player on it are moved by that client, so the server, which hears those moves
     * in bunches, measures neither: the horse moved 7.5 blocks in a tick under its rider reads nothing and is unharmed. Once the rider is
     * off, the horse is measured here again.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aMountAPlayerSteersIsLeftToItsClient(GameTestHelper helper) {
        BlockPos pos = new BlockPos(498_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, pos, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            Horse horse = EntityType.HORSE.create(level);
            try {
                TestPlayers.endSpawnProtection(player);
                horse.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
                horse.setNoAi(true);
                horse.setTamed(true);
                level.addFreshEntity(horse);
                horse.equipSaddle(new ItemStack(Items.SADDLE), null);
                helper.assertTrue(player.startRiding(horse, true), "the body should ride the horse");
                boolean horseHere = GForceMeter.movedHere(horse);
                boolean riderHere = GForceMeter.movedHere(player);
                horse.invulnerableTime = 0;
                float before = horse.getHealth();
                GForceMeter.tick(horse);
                GForceMeter.tick(horse);
                moveAndRead(horse, FLING);
                double reading = GForceMeter.track(horse).reading();
                float after = horse.getHealth();
                player.stopRiding();
                boolean freeHere = GForceMeter.movedHere(horse);
                helper.assertTrue(!horseHere, "the server measures a horse its rider steers");
                helper.assertTrue(!riderHere, "the server measures a body on a horse it steers");
                helper.assertTrue(reading == 0.0, "a horse its rider steers read " + reading + " g");
                helper.assertTrue(after == before, "a horse its rider steers was hurt by " + (before - after));
                helper.assertTrue(freeHere, "a horse with no rider is not measured here");
            } finally {
                TestPlayers.remove(player);
                horse.discard();
            }
            helper.succeed();
        });
    }
}
