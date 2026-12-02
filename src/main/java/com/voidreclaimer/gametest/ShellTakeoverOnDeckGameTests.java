package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.body.ShipMotion;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.HostRole;
import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.link.Links;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.space.hold.Hold;
import com.voidreclaimer.space.hold.Holds;
import java.util.Locale;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/**
 * Known issue {@code orbit-scene-aboard}: a shell held on a moving deck by its field, taken over (a link, or a hop from another body),
 * was put down at rest in the world, and the hold rule then took the player into the deck's frame at the deck's speed backwards, so it
 * slid along the deck and off it. Taken over now, the body stands on that ship as the shell stood, held at once, at rest in the frame. A
 * still deck keeps it standing as before. The player's moves are run here as its client would run them ({@code Holds.travel}).
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ShellTakeoverOnDeckGameTests {
    private ShellTakeoverOnDeckGameTests() {}

    /** The deck's drift, blocks a second: the scene's 30 deck goes about 15, this keeps the test in its forced chunks. */
    private static final Vec3 DRIFT = new Vec3(6.0, 0.0, 0.0);
    /** Ticks the shell rides the deck before it is taken over. */
    private static final int SHELL_RIDES = 10;
    /** Ticks the body is watched after the takeover: the slide of the issue went over the edge in 12. */
    private static final int WATCHED = 40;
    /** How far the body's feet may stray on the deck from where the shell stood. */
    private static final double MOST_OFF = 0.3;

    /** A Mech shell held by a field on a deck that drifts at six blocks a second, linked into: it stands where the shell stood, held all along. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aShellTakenOverOnAMovingDeckStandsOnIt(GameTestHelper helper) {
        BlockPos pos = new BlockPos(712_008, 230, 8);
        ServerLevel space = space(helper);
        NaniteGameTests.inEntityTickingArea(helper, space, pos, 2, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 20, pos.getZ() + 0.5);
            takenOver(helper, space, player, pos.offset(-8, 0, 0), DRIFT, helper.startSequence(), shell -> Links.link(player, shell), () -> {
                player.setData(ModAttachments.LINK, LinkState.NONE);
                TestPlayers.remove(player);
            });
        });
    }

    /** The same on a deck that does not move: the body stands where the shell stood, as it always did. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aShellTakenOverOnAStillDeckStandsOnIt(GameTestHelper helper) {
        BlockPos pos = new BlockPos(713_008, 230, 8);
        ServerLevel space = space(helper);
        NaniteGameTests.inEntityTickingArea(helper, space, pos, 2, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 20, pos.getZ() + 0.5);
            takenOver(helper, space, player, pos, Vec3.ZERO, helper.startSequence(), shell -> Links.link(player, shell), () -> {
                player.setData(ModAttachments.LINK, LinkState.NONE);
                TestPlayers.remove(player);
            });
        });
    }

    /** A hop from a Drone shell, linked from a seat at a station, into the Mech shell held on the moving deck: the same, by the hop's way in. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aShellHoppedIntoOnAMovingDeckStandsOnIt(GameTestHelper helper) {
        LinkHopGameTests.linkedAtASeat(helper, new BlockPos(714_008, 80, 8), true, (scene, sequence) ->
                takenOver(helper, scene.level(), scene.player(), scene.seat().offset(-8, 0, 14), DRIFT, sequence, shell -> Links.hop(scene.player(), shell), () -> {
                    for (java.util.UUID id : java.util.List.of(scene.first(), scene.next())) {
                        if (scene.level().getEntity(id) != null) {
                            scene.level().getEntity(id).discard();
                        }
                    }
                    scene.level().removeBlock(scene.seat(), false);
                    scene.level().removeBlock(scene.core(), false);
                    scene.player().setData(ModAttachments.LINK, LinkState.NONE);
                    TestPlayers.remove(scene.player());
                }));
    }

    /**
     * Builds a deck at {@code pos} with a field over it, sets it drifting at {@code drift}, stands a Mech shell of {@code player}'s on it
     * held by the field at rest in its frame (as {@code scene orbit shell} does), lets it ride {@link #SHELL_RIDES} ticks, takes it over
     * by {@code take}, and watches the player for {@link #WATCHED} ticks; then the deck goes, {@code tidy} runs and the checks are made.
     */
    private static void takenOver(GameTestHelper helper, ServerLevel space, ServerPlayer player, BlockPos pos, Vec3 drift, GameTestSequence sequence,
            Function<BodyHost, Links.Result> take, Runnable tidy) {
        HeldDecks.Deck[] deck = new HeldDecks.Deck[1];
        BodyHost[] shell = new BodyHost[1];
        Vec3[] stood = new Vec3[1];
        Vec3[] deckFrom = new Vec3[1];
        Links.Result[] taken = new Links.Result[1];
        boolean[] heldAtOnce = {false};
        int[] notHeld = {0};
        int[] firstLetGo = {-1};
        double[] worst = {0.0};
        int[] watched = {0};
        double[] placedOff = {Double.NaN};
        StringBuilder trace = new StringBuilder();
        Runnable end = () -> {
            Holds.release(player);
            if (shell[0] != null && !shell[0].isRemoved()) {
                shell[0].discard();
            }
            if (deck[0] != null) {
                deck[0].remove(space);
            }
            tidy.run();
        };
        sequence.thenExecute(() -> deck[0] = HeldDecks.build(space, pos, 3, new Quaterniond(),
                        (level, top) -> HeldDecks.generatorOn(level, top.below(), BlockPos.ZERO, 8)))
                .thenIdle(5)
                .thenExecute(() -> {
                    if (drift.lengthSqr() > 0.0) {
                        HeldDecks.setMoving(deck[0], 0.0, drift);
                    }
                })
                // Long enough for the deck's speed as a hold reads it (over the ticks seen) to be its drift.
                .thenIdle(10)
                .thenExecute(() -> {
                    Vec3 at = deck[0].world(deck[0].local(1.0, 0.0, 1.0));
                    shell[0] = BodyHost.spawn(space, at, HostRole.SHELL, Bodies.preset(BuiltinBodies.MECH), player.getUUID());
                    // At the ship's speed there first, so it stands at rest in the frame, as the orbit scene sets one down.
                    shell[0].setDeltaMovement(ShipMotion.speedAt(space, deck[0].ship(), at));
                    Holds.standOn(shell[0], deck[0].ship(), Direction.UP);
                })
                .thenIdle(SHELL_RIDES)
                .thenExecute(() -> {
                    Hold riding = Holds.of(shell[0]);
                    if (riding == null || !riding.ship.equals(deck[0].ship().getUniqueId()) || !riding.grounded) {
                        end.run();
                        helper.fail("the shell does not stand held on the deck before the takeover: " + riding);
                        return;
                    }
                    stood[0] = riding.feet;
                    deckFrom[0] = deck[0].world(deck[0].top());
                    taken[0] = take.apply(shell[0]);
                    heldAtOnce[0] = Holds.of(player) != null && Holds.of(player).ship.equals(deck[0].ship().getUniqueId());
                })
                .thenExecuteFor(WATCHED, () -> {
                    if (taken[0] != Links.Result.LINKED) {
                        return;
                    }
                    var generator = HeldDecks.generatorAboard(space, deck[0]);
                    if (generator != null) {
                        generator.energy().receiveEnergy(generator.energyCapacity(), false);
                    }
                    // The rule runs in the entity tick event, which a test player's own tick doesn't post; its move is its client's, run here.
                    Holds.decide(player);
                    player.doTick();
                    Holds.travel(player);
                    Hold hold = Holds.of(player);
                    int tick = watched[0]++;
                    if (hold == null || !hold.ship.equals(deck[0].ship().getUniqueId())) {
                        notHeld[0]++;
                        if (firstLetGo[0] < 0) {
                            firstLetGo[0] = tick;
                        }
                    } else {
                        worst[0] = Math.max(worst[0], hold.feet.distanceTo(stood[0]));
                        // Read right after the move, before the deck's next step: where the hold places it in the world.
                        placedOff[0] = deck[0].ship().logicalPose().transformPositionInverse(player.position()).distanceTo(hold.feet);
                    }
                    if (tick % 5 == 0) {
                        trace.append(String.format(Locale.ROOT, "%n  t%d held %s%s", tick, hold != null, hold == null ? " at " + player.position()
                                : String.format(Locale.ROOT, " feet %s standing %s along the deck %.4f", hold.feet, hold.grounded, along(hold))));
                    }
                })
                .thenExecute(() -> {
                    Hold hold = Holds.of(player);
                    double went = deck[0].world(deck[0].top()).distanceTo(deckFrom[0]);
                    // Along the deck only: a body standing still keeps the field's pull down in its speed, which the ground takes each tick.
                    double rest = hold == null ? Double.NaN : along(hold);
                    boolean grounded = hold != null && hold.grounded;
                    String facts = String.format(Locale.ROOT, "taken over: %s, held at once %s; over %d ticks the deck went %.2f blocks, the body was not held "
                            + "on it in %d (first at tick %d), its feet strayed at most %.3f from where the shell stood; at the end standing %s, %.4f blocks a tick "
                            + "along the deck, placed %.3f from its hold%s", taken[0], heldAtOnce[0], watched[0], went, notHeld[0], firstLetGo[0], worst[0], grounded,
                            rest, placedOff[0], trace);
                    VoidReclaimer.LOGGER.info("Shell takeover on a deck: {}", facts);
                    end.run();
                    helper.assertTrue(taken[0] == Links.Result.LINKED, "the takeover failed: " + facts);
                    helper.assertTrue(drift.lengthSqr() == 0.0 ? went < 0.1 : went > 3.0, "the deck did not move as the test means: " + facts);
                    helper.assertTrue(notHeld[0] == 0 && worst[0] < MOST_OFF, "the body taken over did not stay standing where the shell stood on the deck: " + facts);
                    helper.assertTrue(heldAtOnce[0], "the body taken over was not held on the deck at once: " + facts);
                    helper.assertTrue(grounded && rest < 0.01, "the body taken over is not standing at rest on the deck: " + facts);
                    helper.assertTrue(placedOff[0] < 0.1, "the body is not placed in the world where its hold has it on the deck: " + facts);
                })
                .thenSucceed();
    }

    /** How fast {@code hold}'s body goes along its deck, blocks a tick: its speed in the frame across the frame's up. */
    private static double along(Hold hold) {
        return new Vec3(hold.velocity.x, 0.0, hold.velocity.z).length();
    }

    private static ServerLevel space(GameTestHelper helper) {
        return helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
    }
}
