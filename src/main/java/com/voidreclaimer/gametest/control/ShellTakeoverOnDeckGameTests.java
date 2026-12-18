package com.voidreclaimer.gametest.control;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.body.ShipMotion;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.HostRole;
import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.link.Links;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.space.hold.Hold;
import com.voidreclaimer.space.hold.Holds;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.Locale;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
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
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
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
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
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
     * A hop out of a Mech shell held on the moving deck (into a shell off it) puts the Mech back where it stood moving with the deck: the
     * rule takes it at rest in the deck's frame, and it stays where it was left, not sliding along the deck and off it (known issue
     * {@code shell-takeover-on-deck}).
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aShellHoppedOutOfOnAMovingDeckStaysOnIt(GameTestHelper helper) {
        LinkHopGameTests.linkedAtASeat(helper, new BlockPos(715_008, 80, 8), true, (scene, sequence) -> {
            ServerLevel space = scene.level();
            ServerPlayer player = scene.player();
            Rig rig = new Rig();
            java.util.UUID[] left = new java.util.UUID[1];
            Vec3[] leftAt = new Vec3[1];
            Runnable refuel = () -> {
                var generator = rig.deck == null ? null : HeldDecks.generatorAboard(space, rig.deck);
                if (generator != null) {
                    generator.energy().receiveEnergy(generator.energyCapacity(), false);
                }
            };
            Runnable tidy = () -> {
                Holds.release(player);
                for (java.util.UUID id : java.util.List.of(scene.first(), scene.next(), rig.shell == null ? scene.first() : rig.shell.getUUID())) {
                    if (space.getEntity(id) != null) {
                        space.getEntity(id).discard();
                    }
                }
                if (rig.deck != null) {
                    rig.deck.remove(space);
                }
                space.removeBlock(scene.seat(), false);
                space.removeBlock(scene.core(), false);
                player.setData(ModAttachments.LINK, LinkState.NONE);
                TestPlayers.remove(player);
            };
            rig(space, player, scene.seat().offset(-8, 0, 14), DRIFT, rig, sequence)
                    .thenExecute(() -> {
                        refuel.run();
                        left[0] = rig.shell.getUUID();
                        Links.Result in = Links.hop(player, rig.shell);
                        if (in != Links.Result.LINKED || Holds.of(player) == null) {
                            tidy.run();
                            helper.fail("the hop into the shell on the deck gave " + in + ", held " + (Holds.of(player) != null));
                        }
                        Links.Result out = Links.hop(player, (BodyHost) space.getEntity(scene.next()));
                        Entity back = space.getEntity(left[0]);
                        if (out != Links.Result.LINKED || back == null) {
                            tidy.run();
                            helper.fail("the hop out of the shell on the deck gave " + out + ", the shell put back " + (back != null));
                        }
                        leftAt[0] = rig.deck.ship().logicalPose().transformPositionInverse(back.position());
                    })
                    .thenExecuteFor(WATCHED, refuel)
                    .thenExecute(() -> {
                        Entity back = space.getEntity(left[0]);
                        Vec3 now = back == null ? null : rig.deck.ship().logicalPose().transformPositionInverse(back.position());
                        boolean held = back != null && Holds.of(back) != null && rig.deck.ship().getUniqueId().equals(Holds.of(back).ship);
                        double off = now == null ? Double.NaN : now.distanceTo(leftAt[0]);
                        tidy.run();
                        helper.assertTrue(held && off < 0.5, "the shell hopped out of on the moving deck is held " + held + " and " + off
                                + " blocks from where it was left in the deck's frame, not held and within 0.5");
                    })
                    .thenSucceed();
        });
    }

    /** The deck a test builds and the shell it stands on it. */
    private static final class Rig {
        HeldDecks.Deck deck;
        BodyHost shell;
    }

    /**
     * Builds a deck at {@code pos} with a field over it, sets it drifting at {@code drift}, stands a Mech shell of {@code player}'s on it
     * held by the field at rest in its frame (as {@code scene orbit shell} does), lets it ride {@link #SHELL_RIDES} ticks, takes it over
     * by {@code take}, and watches the player for {@link #WATCHED} ticks ({@link #watchTakeover}); then the deck goes, {@code tidy} runs
     * and the checks are made.
     */
    private static void takenOver(GameTestHelper helper, ServerLevel space, ServerPlayer player, BlockPos pos, Vec3 drift, GameTestSequence sequence,
            Function<BodyHost, Links.Result> take, Runnable tidy) {
        Rig rig = new Rig();
        Runnable end = () -> {
            Holds.release(player);
            if (rig.shell != null && !rig.shell.isRemoved()) {
                rig.shell.discard();
            }
            if (rig.deck != null) {
                rig.deck.remove(space);
            }
            tidy.run();
        };
        watchTakeover(helper, player, () -> rig.deck.ship(), () -> rig.shell, drift.lengthSqr() > 0.0, rig(space, player, pos, drift, rig, sequence), take,
                () -> {
                    var generator = HeldDecks.generatorAboard(space, rig.deck);
                    if (generator != null) {
                        generator.energy().receiveEnergy(generator.energyCapacity(), false);
                    }
                }, end);
    }

    /** Adds to {@code sequence} the building of {@link #takenOver}'s deck, its drift and its held shell, which then rides it a while. */
    private static GameTestSequence rig(ServerLevel space, ServerPlayer player, BlockPos pos, Vec3 drift, Rig rig, GameTestSequence sequence) {
        return sequence.thenExecute(() -> rig.deck = HeldDecks.build(space, pos, 3, new Quaterniond(),
                        (level, top) -> HeldDecks.generatorOn(level, top.below(), BlockPos.ZERO, 8)))
                .thenIdle(5)
                .thenExecute(() -> {
                    if (drift.lengthSqr() > 0.0) {
                        HeldDecks.setMoving(rig.deck, 0.0, drift);
                    }
                })
                // Long enough for the deck's speed as a hold reads it (over the ticks seen) to be its drift.
                .thenIdle(10)
                .thenExecute(() -> {
                    Vec3 at = rig.deck.world(rig.deck.local(1.0, 0.0, 1.0));
                    rig.shell = BodyHost.spawn(space, at, HostRole.SHELL, Bodies.preset(BuiltinBodies.MECH), player.getUUID());
                    // At the ship's speed there first, so it stands at rest in the frame, as the orbit scene sets one down.
                    rig.shell.setDeltaMovement(ShipMotion.speedAt(space, rig.deck.ship(), at));
                    Holds.standOn(rig.shell, rig.deck.ship(), Direction.UP);
                })
                .thenIdle(SHELL_RIDES);
    }

    /**
     * Adds to {@code sequence}: {@code shell}, which must stand held on {@code ship}, is taken over by {@code take}; the player is watched
     * for {@link #WATCHED} ticks, its rule and its move run each tick as its client's would be (after {@code each}); then {@code end} runs
     * and the checks are made: taken over, held on the ship at once and every tick, its feet within {@link #MOST_OFF} of where the shell
     * stood, at rest along the deck at the end and placed where its hold has it, the ship having moved when {@code moving} and not
     * otherwise. Also for {@code scene orbit shell}'s deck ({@code OrbitSceneRideGameTests}).
     */
    public static void watchTakeover(GameTestHelper helper, ServerPlayer player, Supplier<ServerSubLevel> ship, Supplier<BodyHost> shell, boolean moving,
            GameTestSequence sequence, Function<BodyHost, Links.Result> take, Runnable each, Runnable end) {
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
        sequence.thenExecute(() -> {
                    Hold riding = Holds.of(shell.get());
                    if (riding == null || !riding.ship.equals(ship.get().getUniqueId()) || !riding.grounded) {
                        end.run();
                        helper.fail("the shell does not stand held on the deck before the takeover: " + riding);
                        return;
                    }
                    stood[0] = riding.feet;
                    deckFrom[0] = new Vec3(ship.get().logicalPose().position().x(), ship.get().logicalPose().position().y(), ship.get().logicalPose().position().z());
                    taken[0] = take.apply(shell.get());
                    heldAtOnce[0] = Holds.of(player) != null && Holds.of(player).ship.equals(ship.get().getUniqueId());
                })
                .thenExecuteFor(WATCHED, () -> {
                    if (taken[0] != Links.Result.LINKED) {
                        return;
                    }
                    each.run();
                    // The rule runs in the entity tick event, which a test player's own tick doesn't post; its move is its client's, run here.
                    Holds.decide(player);
                    player.doTick();
                    Holds.travel(player);
                    Hold hold = Holds.of(player);
                    int tick = watched[0]++;
                    if (hold == null || !hold.ship.equals(ship.get().getUniqueId())) {
                        notHeld[0]++;
                        if (firstLetGo[0] < 0) {
                            firstLetGo[0] = tick;
                        }
                    } else {
                        worst[0] = Math.max(worst[0], hold.feet.distanceTo(stood[0]));
                        // Read right after the move, before the deck's next step: where the hold places it in the world.
                        placedOff[0] = ship.get().logicalPose().transformPositionInverse(player.position()).distanceTo(hold.feet);
                    }
                    if (tick % 5 == 0) {
                        trace.append(String.format(Locale.ROOT, "%n  t%d held %s%s", tick, hold != null, hold == null ? " at " + player.position()
                                : String.format(Locale.ROOT, " feet %s standing %s along the deck %.4f", hold.feet, hold.grounded, along(hold))));
                    }
                })
                .thenExecute(() -> {
                    Hold hold = Holds.of(player);
                    var now = ship.get().logicalPose().position();
                    double went = new Vec3(now.x(), now.y(), now.z()).distanceTo(deckFrom[0]);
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
                    helper.assertTrue(moving ? went > 3.0 : went < 0.1, "the deck did not move as the test means: " + facts);
                    helper.assertTrue(notHeld[0] == 0 && worst[0] < MOST_OFF, "the body taken over did not stay standing where the shell stood on the deck: " + facts);
                    helper.assertTrue(heldAtOnce[0], "the body taken over was not held on the deck at once: " + facts);
                    helper.assertTrue(grounded && rest < 0.01, "the body taken over is not standing at rest on the deck: " + facts);
                    helper.assertTrue(placedOff[0] < 0.1, "the body is not placed in the world where its hold has it on the deck: " + facts);
                })
                .thenSucceed();
    }

    /**
     * An addon's hold listener that throws as the takeover stands the body on its moving deck ({@code BodyHoldEvent.Enter}, the test
     * listener {@code THROW_HOLD}): the link goes on (it is made, saved and told, the player in the shell's body), and the player is left
     * free, moving at the deck's speed there, not held.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aHoldListenerThatThrowsAtATakeoverOnADeckLeavesTheLinkWhole(GameTestHelper helper) {
        BlockPos pos = new BlockPos(715_008, 230, 8);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 20, pos.getZ() + 0.5);
            Rig rig = new Rig();
            rig(space, player, pos.offset(-8, 0, 0), DRIFT, rig, helper.startSequence())
                    .thenExecute(() -> {
                        java.util.UUID id = rig.shell.getUUID();
                        Vec3 deckSpeed = ShipMotion.speedAt(space, rig.deck.ship(), rig.shell.position());
                        TestEventListeners.LINK_EVENTS.remove(player.getUUID());
                        player.addTag(TestEventListeners.THROW_HOLD);
                        Links.Result taken;
                        String threw = null;
                        try {
                            taken = Links.link(player, rig.shell);
                        } catch (RuntimeException e) {
                            taken = null;
                            threw = e.toString();
                        }
                        player.removeTag(TestEventListeners.THROW_HOLD);
                        boolean linked = Links.state(player).link().filter(link -> link.shell().equals(id)).isPresent();
                        java.util.List<String> told = java.util.List.copyOf(TestEventListeners.LINK_EVENTS.getOrDefault(player.getUUID(), java.util.List.of()));
                        boolean held = Holds.isHeld(player);
                        Vec3 speed = player.getDeltaMovement();
                        boolean shellGone = rig.shell.isRemoved();
                        Holds.release(player);
                        rig.deck.remove(space);
                        player.setData(ModAttachments.LINK, LinkState.NONE);
                        TestPlayers.remove(player);
                        helper.assertTrue(threw == null, "the takeover threw out of the link: " + threw);
                        helper.assertTrue(taken == Links.Result.LINKED && linked && shellGone, "the link was not made: " + taken + ", linked " + linked + ", shell gone " + shellGone);
                        helper.assertTrue(told.contains("started"), "the link's start was not told (it comes after the save): " + told);
                        helper.assertTrue(!held, "a body whose hold a listener threw at was held");
                        helper.assertTrue(deckSpeed.length() > 0.1 && speed.distanceTo(deckSpeed) < 0.01,
                                "the body left free goes " + speed + " a tick, not the deck's " + deckSpeed);
                    })
                    .thenSucceed();
        });
    }

    /** How fast {@code hold}'s body goes along its deck, blocks a tick: its speed in the frame across the frame's up. */
    private static double along(Hold hold) {
        return new Vec3(hold.velocity.x, 0.0, hold.velocity.z).length();
    }

    private static ServerLevel space(GameTestHelper helper) {
        return helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
    }
}
