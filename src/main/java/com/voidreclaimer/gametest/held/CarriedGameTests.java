package com.voidreclaimer.gametest.held;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.CarriedEntities;
import com.voidreclaimer.compat.hypertube.HypertubeTrips;
import com.voidreclaimer.flight.ThrusterFlight;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.space.hold.Holds;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/**
 * Entities another mod carries ({@link CarriedEntities}): a Hypertubes trip, the generic flag and a stand-in addon's test keep a body out
 * of a vessel's frame and let a held one go, and a carried player is off thrusters and never pulled back by the speed check.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CarriedGameTests {
    private CarriedGameTests() {}

    private static ServerLevel space(GameTestHelper helper) {
        return helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
    }

    private static Entity pig(ServerLevel level, HeldDecks.Deck deck, double x, double z) {
        Mob pig = EntityType.PIG.create(level);
        Vec3 world = deck.world(deck.local(x, 2.0, z));
        pig.moveTo(world.x, world.y, world.z, 0f, 0f);
        pig.goalSelector.removeAllGoals(goal -> true);
        level.addFreshEntity(pig);
        return pig;
    }

    /**
     * On a deck with a generator, a pig on a Hypertubes trip, one carried by a stand-in addon and one whose addon test throws: only the
     * last, with a plain pig, is held. Then the plain pig, given the generic flag, is let go, and the trip's pig, its trip over, is held.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "carried_held")
    public static void aCarriedBodyIsNotHeldAndAHeldOneIsLetGo(GameTestHelper helper) {
        BlockPos pos = new BlockPos(319_000, 230, 3_000);
        ServerLevel space = space(helper);
        Config.HOLD_BODIES.set(true);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond().rotateX(Math.toRadians(30)),
                    (level, top) -> HeldDecks.generatorOn(level, top, new BlockPos(-3, 0, -3), 8));
            helper.runAfterDelay(5, () -> {
                Entity plain = pig(space, deck, 1.5, 1.5);
                Entity trip = pig(space, deck, -1.5, 1.5);
                trip.getPersistentData().putBoolean(HypertubeTrips.TRIP, true);
                Entity tagged = pig(space, deck, 1.5, -1.5);
                tagged.addTag(TestEventListeners.CARRIED);
                Entity broken = pig(space, deck, -1.5, -1.5);
                broken.addTag(TestEventListeners.CARRIED_BROKEN);
                helper.runAfterDelay(60, () -> {
                    String facts = String.format(Locale.ROOT, "held: plain %s, on a trip %s, carried by the addon %s, broken test %s",
                            Holds.isHeld(plain), Holds.isHeld(trip), Holds.isHeld(tagged), Holds.isHeld(broken));
                    helper.assertTrue(Holds.isHeld(plain) && Holds.isHeld(broken), "a pig nobody carries was not held: " + facts);
                    helper.assertTrue(!Holds.isHeld(trip), "a pig on a Hypertubes trip was held: " + facts);
                    helper.assertTrue(!Holds.isHeld(tagged), "a pig an addon carries was held: " + facts);
                    plain.getPersistentData().putBoolean(CarriedEntities.FLAG, true);
                    trip.getPersistentData().putBoolean(HypertubeTrips.TRIP, false);
                    helper.runAfterDelay(60, () -> {
                        helper.assertTrue(!Holds.isHeld(plain), "a held pig given the carried flag was not let go");
                        helper.assertTrue(Holds.isHeld(trip), "a pig whose trip is over was not held");
                        Config.HOLD_BODIES.set(Config.HOLD_BODIES.getDefault());
                        for (Entity pig : new Entity[] {plain, trip, tagged, broken}) {
                            pig.discard();
                        }
                        deck.remove(space);
                        helper.succeed();
                    });
                });
            });
        });
    }

    /**
     * A player on a Hypertubes trip is off thrusters, and the server's speed check lets the tube move it far faster than its top speed.
     * Its trip over, the same moves are pulled back, so the check was there to stand down.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aPlayerOnATripIsNotPulledBack(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 319_500.5, 200, 3_000.5);
        helper.assertTrue(ThrusterFlight.isActive(player), "a player in deep space is not on thrusters to begin with");
        player.getPersistentData().putBoolean(HypertubeTrips.TRIP, true);
        helper.assertTrue(!ThrusterFlight.isActive(player), "a player on a trip is on thrusters");
        TestPlayers.acceptTeleports(player);
        Vec3 end = ride(player, 25);
        helper.assertTrue(!TestPlayers.pulledBack(player) && player.position().distanceTo(end) < 1.0e-6,
                "the server pulled back a player on a trip, to " + player.position() + " from " + end);
        player.getPersistentData().putBoolean(HypertubeTrips.TRIP, false);
        helper.assertTrue(ThrusterFlight.isActive(player), "a player whose trip is over is not on thrusters");
        ride(player, 25);
        helper.assertTrue(TestPlayers.pulledBack(player), "the speed check never pulled back a player going 2 blocks a tick off a trip");
        player.discard();
        helper.succeed();
    }

    /** Moves {@code player} 2 blocks along x a tick, as a tube does, for {@code ticks} ticks, and returns where it ends. */
    private static Vec3 ride(ServerPlayer player, int ticks) {
        for (int tick = 0; tick < ticks; tick++) {
            player.moveTo(player.getX() + 2.0, player.getY(), player.getZ());
            player.doTick();
            if (TestPlayers.pulledBack(player)) {
                break;
            }
        }
        return player.position();
    }

    /** A pig waiting for a vessel that isn't loaded (its saved hold) stops waiting once another mod carries it, so it isn't held still. */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "carried_waiting")
    public static void aWaitingBodyThatIsCarriedStopsWaiting(GameTestHelper helper) {
        BlockPos pos = new BlockPos(320_000, 230, 3_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            Mob pig = EntityType.PIG.create(space);
            pig.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0f, 0f);
            pig.goalSelector.removeAllGoals(goal -> true);
            pig.setData(com.voidreclaimer.registry.ModAttachments.SAVED_HOLD, new com.voidreclaimer.space.hold.SavedHold(new java.util.UUID(23L, 23L),
                    net.minecraft.core.Direction.UP, 0.08, Vec3.ZERO, Vec3.ZERO, true, true, 0.0, false));
            space.addFreshEntity(pig);
            helper.runAfterDelay(10, () -> {
                boolean waited = pig.hasData(com.voidreclaimer.registry.ModAttachments.SAVED_HOLD);
                pig.addTag(TestEventListeners.CARRIED);
                helper.runAfterDelay(3, () -> {
                    boolean stillWaits = pig.hasData(com.voidreclaimer.registry.ModAttachments.SAVED_HOLD);
                    pig.discard();
                    helper.assertTrue(waited, "the pig did not wait for its vessel");
                    helper.assertTrue(!stillWaits, "the carried pig still waits for its vessel");
                    helper.succeed();
                });
            });
        });
    }
}
