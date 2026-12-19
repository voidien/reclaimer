package com.voidreclaimer.gametest.control;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.DebugAttractor;
import com.voidreclaimer.debug.OrbitScene;
import com.voidreclaimer.debug.OrbitWake;
import com.voidreclaimer.debug.TestScenes;
import com.voidreclaimer.gametest.ships.AeronauticsGameTests;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.HostRole;
import com.voidreclaimer.link.Links;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.space.hold.Hold;
import com.voidreclaimer.space.hold.Holds;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Vector3d;

/**
 * {@code scene orbit aboard} and {@code scene orbit shell} (the owner's ask of 2026-12-01, {@code debug/OrbitScene}): the orbit scene with
 * a Gravity Generator on the 30-block deck, and the player held standing on that deck as it goes round, or a shell of the player's held
 * there and on the player's list. Each builds the scene where the {@code scene} command does, as the plain scene's own test does
 * ({@code DebugAttractorGameTests}), so each runs in a batch of its own: a level holds one test black hole.
 */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class OrbitSceneRideGameTests {
    private OrbitSceneRideGameTests() {}

    private static final int RADIUS = OrbitScene.RADII[0];
    /** Ticks of orbit after the hold begins: about 76 blocks along the 30 deck's circle, two fifths of a lap. */
    private static final int RIDE_TICKS = 100;
    /** The most ticks the scene may take to put its body on the deck: its field comes up in the generator's first tick. */
    private static final int MOST_WAIT = 60;

    /**
     * {@code scene orbit aboard}: built twice over (the second takes the first's decks and its waiting placement away), the player is
     * put on the 30 deck once its field is up, held there by the hold rule, and after {@link #RIDE_TICKS} ticks of orbit is still held
     * standing on that deck where it was put, the deck having gone a long way round.
     */
    @GameTest(template = "empty", timeoutTicks = 500, batch = "attractor_scene_aboard")
    public static void theOrbitSceneAboardHoldsThePlayerOnItsDeckAsItGoesRound(GameTestHelper helper) {
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        BlockPos centre = TestScenes.origin(TestScenes.Scene.ORBIT);
        List<long[]> forced = force(space, centre);
        double drag = Config.SHIP_CLOUD_DRAG.get();
        Vec3 above = Vec3.atCenterOf(centre).add(0, 90, -40);
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, above.x, above.y, above.z);
        ServerSubLevel[] deck = new ServerSubLevel[1];
        long[] heldAt = {-1};
        Vec3[] firstFeet = new Vec3[1];
        Vector3d[] deckFrom = new Vector3d[1];
        int[] waited = {0};
        StringBuilder trace = new StringBuilder();
        Runnable tidy = () -> {
            Holds.release(player);
            TestPlayers.remove(player);
            OrbitScene.removeAll(space);
            DebugAttractor.set(space, null);
            Config.SHIP_CLOUD_DRAG.set(drag);
            for (long[] chunk : forced) {
                space.setChunkForced((int) chunk[0], (int) chunk[1], false);
            }
        };
        // At the test's top level, so it runs every tick: the player's tick, which a test player is not given, as a client's would run.
        helper.onEachTick(() -> {
            if (deck[0] == null || heldAt[0] < 0 && !Holds.isHeld(player) && ++waited[0] < MOST_WAIT) {
                return;
            }
            if (heldAt[0] < 0) {
                Hold hold = Holds.of(player);
                if (hold == null) {
                    tidy.run();
                    helper.fail("the scene did not hold the player on " + deck[0].getName() + " within " + MOST_WAIT + " ticks: at " + player.position()
                            + ", the deck at " + deck[0].logicalPose().position());
                    return;
                }
                heldAt[0] = space.getGameTime();
                firstFeet[0] = hold.feet;
                deckFrom[0] = new Vector3d(deck[0].logicalPose().position());
            }
            // The rule runs in the entity tick event, which a test player's own tick doesn't post; its move is its client's, run here.
            Holds.decide(player);
            player.doTick();
            Holds.travel(player);
            long ridden = space.getGameTime() - heldAt[0];
            if (ridden % 20 == 0) {
                Hold hold = Holds.of(player);
                trace.append(String.format(Locale.ROOT, "%n  t%d held %s%s", ridden, hold != null, hold == null ? " at " + player.position()
                        : String.format(Locale.ROOT, " on %s feet %s standing %s", hold.ship.equals(deck[0].getUniqueId()) ? "the deck" : hold.ship, hold.feet, hold.grounded)));
            }
            if (ridden < RIDE_TICKS) {
                return;
            }
            Hold hold = Holds.of(player);
            ServerSubLevel ship = deck[0];
            double went = new Vector3d(ship.logicalPose().position()).distance(deckFrom[0]);
            Vec3 local = ship.logicalPose().transformPositionInverse(player.position());
            double off = hold == null ? Double.NaN : hold.feet.distanceTo(firstFeet[0]);
            double placedOff = hold == null ? Double.NaN : local.distanceTo(hold.feet);
            VoidReclaimer.LOGGER.info("Orbit scene aboard: the deck went {} blocks in {} ticks; the player is {} from where it was put{}",
                    String.format(Locale.ROOT, "%.1f", went), ridden, String.format(Locale.ROOT, "%.3f", off), trace);
            tidy.run();
            helper.assertTrue(went > 50.0, "the deck went only " + went + " blocks round in " + ridden + " ticks");
            helper.assertTrue(hold != null && hold.ship.equals(ship.getUniqueId()), "the player is no longer held on " + ship.getName() + ": " + hold + trace);
            helper.assertTrue(hold.grounded && off < 0.5, "the player did not stand where it was put on the deck: " + off + " blocks off, standing " + hold.grounded + trace);
            helper.assertTrue(placedOff < 0.1, "the player is not placed in the world where its hold has it on the deck: " + placedOff + " blocks off");
            helper.succeed();
        });
        // A while for the forced chunks to load, and with them any deck an earlier run left, which building takes away.
        helper.runAfterDelay(40, () -> {
            Config.SHIP_CLOUD_DRAG.set(0.0);
            OrbitScene.Ride ride = new OrbitScene.Ride(false, RADIUS);
            OrbitScene.build(space, centre, ride, player);
            OrbitScene.build(space, centre, ride, player);
            deck[0] = named(space, OrbitScene.deckName(RADIUS));
            long decks = scenesDecks(space);
            if (deck[0] == null || decks != OrbitScene.RADII.length) {
                tidy.run();
                helper.fail("built twice, the scene has " + decks + " decks, not " + OrbitScene.RADII.length);
            }
        });
    }

    /**
     * {@code scene orbit shell}: a Mech shell of the player's stands on the 30 deck, held by its field and at rest in its frame, on the
     * player's list with a copy in the outbox, while the player stays at the view above; it is still held on the deck after
     * {@link #RIDE_TICKS} ticks of orbit.
     * Building again ends it (the list marks it gone) and stands one new shell, not a second.
     */
    @GameTest(template = "empty", timeoutTicks = 500, batch = "attractor_scene_shell")
    public static void theOrbitSceneShellParksAShellOfThePlayersOnItsDeck(GameTestHelper helper) {
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        BlockPos centre = TestScenes.origin(TestScenes.Scene.ORBIT);
        List<long[]> forced = force(space, centre);
        double drag = Config.SHIP_CLOUD_DRAG.get();
        Vec3 above = Vec3.atCenterOf(centre).add(0, 90, -40);
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, above.x, above.y, above.z);
        OrbitScene.Ride ride = new OrbitScene.Ride(true, RADIUS);
        Runnable tidy = () -> {
            TestPlayers.remove(player);
            OrbitScene.removeAll(space);
            DebugAttractor.set(space, null);
            Config.SHIP_CLOUD_DRAG.set(drag);
            for (long[] chunk : forced) {
                space.setChunkForced((int) chunk[0], (int) chunk[1], false);
            }
        };
        BodyHost[] first = new BodyHost[1];
        helper.runAfterDelay(40, () -> {
            Config.SHIP_CLOUD_DRAG.set(0.0);
            OrbitScene.build(space, centre, ride, player);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(shells(space, player).size() == 1, "no shell of the player's stands in the scene yet"))
                    .thenExecute(() -> {
                        first[0] = shells(space, player).get(0);
                        // At rest in the deck's frame from the start (a tick of the field's pull straight down aside), or it slides along the deck.
                        Hold set = Holds.of(first[0]);
                        double sliding = set == null ? Double.NaN : new Vec3(set.velocity.x, 0.0, set.velocity.z).length();
                        if (!(sliding < 0.01)) {
                            tidy.run();
                            helper.fail("the shell was set down " + (set == null ? "not held" : "sliding at " + sliding + " blocks a tick along the deck") + ", not at rest on it");
                        }
                        // Built again: the old shell ends with its deck, and one new shell stands on the new deck.
                        OrbitScene.build(space, centre, ride, player);
                    })
                    .thenWaitUntil(() -> helper.assertTrue(shells(space, player).stream().anyMatch(shell -> shell != first[0]),
                            "building again stood no new shell"))
                    .thenIdle(RIDE_TICKS)
                    .thenExecute(() -> {
                        ServerSubLevel deck = named(space, OrbitScene.deckName(RADIUS));
                        List<BodyHost> standing = shells(space, player);
                        var state = Links.state(player);
                        var oldRow = state.known(first[0].getUUID());
                        BodyHost shell = standing.isEmpty() ? null : standing.get(0);
                        Hold hold = shell == null ? null : Holds.of(shell);
                        var row = shell == null ? null : state.known(shell.getUUID()).orElse(null);
                        boolean outbox = shell != null && state.outbox(shell.getUUID()).isPresent();
                        double fromView = player.position().distanceTo(above);
                        Vec3 local = deck == null || shell == null ? null : deck.logicalPose().transformPositionInverse(shell.position());
                        double placedOff = local == null || hold == null ? Double.NaN : local.distanceTo(hold.feet);
                        tidy.run();
                        helper.assertTrue(deck != null, "the 30 deck is gone");
                        helper.assertTrue(standing.size() == 1, "built twice, " + standing.size() + " shells of the player's stand in the scene, not 1");
                        helper.assertTrue(first[0].isRemoved() && oldRow.filter(com.voidreclaimer.link.LinkState.KnownShell::gone).isPresent(),
                                "building again left the old shell (removed " + first[0].isRemoved() + ") or its row not marked gone: " + oldRow);
                        helper.assertTrue(shell.owner() != null && shell.owner().equals(player.getUUID()) && shell.role() == HostRole.SHELL,
                                "the scene's shell is not a shell of the player's: " + shell.role() + ", owned by " + shell.owner());
                        helper.assertTrue(row != null && !row.gone() && !row.wrecked(), "the shell is not on the player's list: " + row);
                        helper.assertTrue(outbox, "the shell has no copy in the player's outbox, as one set down from no one's hand has");
                        helper.assertTrue(hold != null && hold.ship.equals(deck.getUniqueId()) && hold.grounded,
                                "the shell is not held standing on " + deck.getName() + " after " + RIDE_TICKS + " ticks: " + hold);
                        helper.assertTrue(placedOff < 0.1, "the shell is not where its hold has it on the deck: " + placedOff + " blocks off");
                        helper.assertTrue(fromView < 1.0, "the player left the view above: " + fromView + " blocks from it");
                    })
                    .thenSucceed();
        });
    }

    /**
     * Known issue {@code orbit-scene-aboard}: {@code scene orbit shell}'s shell, held on the 30 deck as it curves round the black hole at
     * about 15 blocks a second, taken over by its player stands where it stood, held at once and at rest in the frame, as on a deck that
     * drifts straight ({@code ShellTakeoverOnDeckGameTests.watchTakeover}): the speed it is given is the deck's as a hold reads it on a curve.
     */
    @GameTest(template = "empty", timeoutTicks = 500, batch = "attractor_scene_takeover")
    public static void theOrbitSceneShellTakenOverStaysOnItsDeck(GameTestHelper helper) {
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        BlockPos centre = TestScenes.origin(TestScenes.Scene.ORBIT);
        List<long[]> forced = force(space, centre);
        double drag = Config.SHIP_CLOUD_DRAG.get();
        Vec3 above = Vec3.atCenterOf(centre).add(0, 90, -40);
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, above.x, above.y, above.z);
        Runnable tidy = () -> {
            Holds.release(player);
            player.setData(com.voidreclaimer.registry.ModAttachments.LINK, com.voidreclaimer.link.LinkState.NONE);
            TestPlayers.remove(player);
            OrbitScene.removeAll(space);
            DebugAttractor.set(space, null);
            Config.SHIP_CLOUD_DRAG.set(drag);
            for (long[] chunk : forced) {
                space.setChunkForced((int) chunk[0], (int) chunk[1], false);
            }
        };
        BodyHost[] shell = new BodyHost[1];
        helper.runAfterDelay(40, () -> {
            Config.SHIP_CLOUD_DRAG.set(0.0);
            OrbitScene.build(space, centre, new OrbitScene.Ride(true, RADIUS), player);
            var sequence = helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(shells(space, player).size() == 1, "no shell of the player's stands in the scene yet"))
                    .thenExecute(() -> shell[0] = shells(space, player).get(0))
                    // A second's ride on the curving deck first, so its speed as a hold reads it is the curve's.
                    .thenIdle(20);
            ShellTakeoverOnDeckGameTests.watchTakeover(helper, player, () -> named(space, OrbitScene.deckName(RADIUS)), () -> shell[0], true, sequence,
                    taken -> Links.link(player, taken), () -> {}, tidy);
        });
    }

    /**
     * {@code scene orbit shell take} (backlog n1201s-scene-orbit-shell-take): the scene's shell is taken over at once by the real link, so
     * the player is linked into that shell (its row on the list, no shell of the scene left standing) and held standing on the 30 deck where
     * the shell was set down, far below the view, and still is after {@link #RIDE_TICKS} ticks of orbit.
     */
    @GameTest(template = "empty", timeoutTicks = 500, batch = "attractor_scene_take")
    public static void theOrbitSceneShellTakeLinksThePlayerIntoItsShellOnTheMovingDeck(GameTestHelper helper) {
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        BlockPos centre = TestScenes.origin(TestScenes.Scene.ORBIT);
        List<long[]> forced = force(space, centre);
        double drag = Config.SHIP_CLOUD_DRAG.get();
        Vec3 above = Vec3.atCenterOf(centre).add(0, 90, -40);
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, above.x, above.y, above.z);
        ServerSubLevel[] deck = new ServerSubLevel[1];
        long[] linkedAt = {-1};
        Vec3[] firstFeet = new Vec3[1];
        Vector3d[] deckFrom = new Vector3d[1];
        int[] waited = {0};
        StringBuilder trace = new StringBuilder();
        Runnable tidy = () -> {
            Holds.release(player);
            player.setData(com.voidreclaimer.registry.ModAttachments.LINK, com.voidreclaimer.link.LinkState.NONE);
            TestPlayers.remove(player);
            OrbitScene.removeAll(space);
            DebugAttractor.set(space, null);
            Config.SHIP_CLOUD_DRAG.set(drag);
            for (long[] chunk : forced) {
                space.setChunkForced((int) chunk[0], (int) chunk[1], false);
            }
        };
        // At the test's top level, so it runs every tick: the player's tick, which a test player is not given, as a client's would run.
        helper.onEachTick(() -> {
            if (deck[0] == null || linkedAt[0] < 0 && !Links.state(player).linked() && ++waited[0] < MOST_WAIT) {
                return;
            }
            if (linkedAt[0] < 0) {
                var link = Links.state(player).link();
                Hold hold = Holds.of(player);
                if (link.isEmpty() || hold == null) {
                    tidy.run();
                    helper.fail("the scene did not link the player into its shell, held, within " + MOST_WAIT + " ticks: link " + link + ", hold "
                            + hold + ", shells standing " + shells(space, player).size());
                    return;
                }
                var row = Links.state(player).known(link.get().shell()).orElse(null);
                if (row == null || row.gone() || !shells(space, player).isEmpty()) {
                    tidy.run();
                    helper.fail("the link is not to the scene's shell: its row " + row + ", " + shells(space, player).size() + " of the scene's shells still stand");
                    return;
                }
                linkedAt[0] = space.getGameTime();
                firstFeet[0] = hold.feet;
                deckFrom[0] = new Vector3d(deck[0].logicalPose().position());
            }
            // The rule runs in the entity tick event, which a test player's own tick doesn't post; its move is its client's, run here.
            Holds.decide(player);
            player.doTick();
            Holds.travel(player);
            long ridden = space.getGameTime() - linkedAt[0];
            if (ridden % 20 == 0) {
                Hold hold = Holds.of(player);
                trace.append(String.format(Locale.ROOT, "%n  t%d held %s%s", ridden, hold != null, hold == null ? " at " + player.position()
                        : String.format(Locale.ROOT, " on %s feet %s standing %s", hold.ship.equals(deck[0].getUniqueId()) ? "the deck" : hold.ship, hold.feet, hold.grounded)));
            }
            if (ridden < RIDE_TICKS) {
                return;
            }
            Hold hold = Holds.of(player);
            ServerSubLevel ship = deck[0];
            boolean linked = Links.state(player).linked();
            double went = new Vector3d(ship.logicalPose().position()).distance(deckFrom[0]);
            Vec3 local = ship.logicalPose().transformPositionInverse(player.position());
            double off = hold == null ? Double.NaN : hold.feet.distanceTo(firstFeet[0]);
            double placedOff = hold == null ? Double.NaN : local.distanceTo(hold.feet);
            double fromView = player.position().distanceTo(above);
            VoidReclaimer.LOGGER.info("Orbit scene shell take: the deck went {} blocks in {} ticks; the player is {} from where it was linked{}",
                    String.format(Locale.ROOT, "%.1f", went), ridden, String.format(Locale.ROOT, "%.3f", off), trace);
            tidy.run();
            helper.assertTrue(linked, "the player is no longer linked after " + ridden + " ticks");
            helper.assertTrue(fromView > 20.0, "the player is still by the view above, not on the deck: " + fromView + " blocks from it");
            helper.assertTrue(went > 50.0, "the deck went only " + went + " blocks round in " + ridden + " ticks");
            helper.assertTrue(hold != null && hold.ship.equals(ship.getUniqueId()), "the player is no longer held on " + ship.getName() + ": " + hold + trace);
            helper.assertTrue(hold.grounded && off < 0.5, "the player did not stand where the shell stood on the deck: " + off + " blocks off, standing " + hold.grounded + trace);
            helper.assertTrue(placedOff < 0.1, "the player is not placed in the world where its hold has it on the deck: " + placedOff + " blocks off");
            helper.succeed();
        });
        helper.runAfterDelay(40, () -> {
            Config.SHIP_CLOUD_DRAG.set(0.0);
            OrbitScene.build(space, centre, new OrbitScene.Ride(true, RADIUS, false, true), player);
            deck[0] = named(space, OrbitScene.deckName(RADIUS));
            if (deck[0] == null) {
                tidy.run();
                helper.fail("the scene built no " + OrbitScene.deckName(RADIUS));
            }
        });
    }

    /**
     * {@code scene orbit aboard wake} (backlog n1201f-orbit-aboard-wake): built twice over, one setup. A Frigate with no Uplink is stood on
     * the 30 deck while it is at rest, gets an Uplink fitted, leaves the body there through it for a Mech shell at the view (the link keeps
     * the deck), and after the decks have gone round {@link OrbitWake#WAKE_AFTER_TICKS} ticks is woken back onto the 30 deck, far round from
     * where it was left, held standing on it; the shell stands at the view again, the scene's one shell.
     */
    @GameTest(template = "empty", timeoutTicks = 700, batch = "attractor_scene_wake")
    public static void theOrbitSceneAboardWakeWakesThePlayerOnItsFastDeck(GameTestHelper helper) {
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        BlockPos centre = TestScenes.origin(TestScenes.Scene.ORBIT);
        List<long[]> forced = force(space, centre);
        double drag = Config.SHIP_CLOUD_DRAG.get();
        Vec3 above = Vec3.atCenterOf(centre).add(0, 90, -40);
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, above.x, above.y, above.z);
        com.voidreclaimer.body.Bodies.store(player, com.voidreclaimer.body.Bodies.preset(com.voidreclaimer.body.BuiltinBodies.SHIP));
        // What the scene says, for a failure's message.
        List<net.minecraft.network.protocol.Packet<?>> chat = TestPlayers.recordPackets(player, net.minecraft.network.protocol.game.ClientboundSystemChatPacket.class);
        java.util.function.Supplier<String> said = () -> chat.stream().map(packet -> ((net.minecraft.network.protocol.game.ClientboundSystemChatPacket) packet).content().getString())
                .collect(java.util.stream.Collectors.joining(" | ", " (the scene said: ", ")"));
        ServerSubLevel[] deck = new ServerSubLevel[1];
        long[] leftAt = {-1};
        long[] wokeAt = {-1};
        Vector3d[] deckFrom = new Vector3d[1];
        int[] waited = {0};
        Runnable tidy = () -> {
            TestPlayers.stopRecording(player);
            Holds.release(player);
            player.setData(com.voidreclaimer.registry.ModAttachments.LINK, com.voidreclaimer.link.LinkState.NONE);
            TestPlayers.remove(player);
            OrbitScene.removeAll(space);
            DebugAttractor.set(space, null);
            Config.SHIP_CLOUD_DRAG.set(drag);
            for (long[] chunk : forced) {
                space.setChunkForced((int) chunk[0], (int) chunk[1], false);
            }
        };
        // At the test's top level, so it runs every tick: the player's tick, which a test player is not given, as a client's would run.
        helper.onEachTick(() -> {
            if (deck[0] == null) {
                return;
            }
            Holds.decide(player);
            player.doTick();
            Holds.travel(player);
            ServerSubLevel ship = deck[0];
            if (leftAt[0] < 0) {
                if (OrbitWake.leftOn(player, ship)) {
                    leftAt[0] = space.getGameTime();
                    deckFrom[0] = new Vector3d(ship.logicalPose().position());
                    double fromView = player.position().distanceTo(above);
                    if (!(fromView < 2.0)) {
                        tidy.run();
                        helper.fail("linked from the deck, the player is " + fromView + " blocks from the view, not in the shell there");
                    }
                } else if (++waited[0] > MOST_WAIT * 4) {
                    Hold hold = Holds.of(player);
                    tidy.run();
                    helper.fail("the body was not left on " + ship.getName() + " through its Uplink within " + MOST_WAIT * 4 + " ticks: held " + hold
                            + ", Uplink " + com.voidreclaimer.link.BodyUplink.has(player) + ", link " + Links.state(player).link() + said.get());
                }
                return;
            }
            if (wokeAt[0] < 0) {
                if (Links.state(player).linked()) {
                    if (space.getGameTime() - leftAt[0] > OrbitWake.WAKE_AFTER_TICKS + MOST_WAIT) {
                        tidy.run();
                        helper.fail("no wake " + (OrbitWake.WAKE_AFTER_TICKS + MOST_WAIT) + " ticks after the body was left on the deck" + said.get());
                    }
                    return;
                }
                wokeAt[0] = space.getGameTime();
            }
            if (space.getGameTime() - wokeAt[0] < 20) {
                return;
            }
            Hold hold = Holds.of(player);
            String told = said.get();
            double went = new Vector3d(ship.logicalPose().position()).distance(deckFrom[0]);
            double speed = com.voidreclaimer.ship.motion.ShipHistory.pointVelocity(ship, player.position()).length();
            double fromView = player.position().distanceTo(above);
            List<BodyHost> standing = shells(space, player);
            double shellOff = standing.size() == 1 ? standing.get(0).position().distanceTo(above) : Double.NaN;
            tidy.run();
            helper.assertTrue(went > 30.0, "the deck went only " + went + " blocks round between the body being left and the check");
            helper.assertTrue(speed > 5.0, "the deck goes only " + speed + " blocks a second where the player stands, not the fast orbit");
            helper.assertTrue(hold != null && hold.ship.equals(ship.getUniqueId()) && hold.grounded,
                    "woken, the player is not held standing on " + ship.getName() + ": " + hold + " at " + player.position() + told);
            helper.assertTrue(fromView > 20.0, "woken, the player is still by the view: " + fromView + " blocks from it");
            helper.assertTrue(standing.size() == 1 && shellOff < 2.0, "after the wake " + standing.size() + " scene shells of the player's stand, "
                    + shellOff + " blocks from the view, not its one shell put back there");
            helper.assertTrue(told.contains("field (" + OrbitWake.FIELD + " blocks"), "the scene did not name the flat deck's field of " + OrbitWake.FIELD + " blocks" + told);
            helper.succeed();
        });
        helper.runAfterDelay(40, () -> {
            Config.SHIP_CLOUD_DRAG.set(0.0);
            OrbitScene.Ride ride = new OrbitScene.Ride(false, RADIUS, false, false, true);
            OrbitScene.build(space, centre, ride, player);
            OrbitScene.build(space, centre, ride, player);
            ServerSubLevel built = named(space, OrbitScene.deckName(RADIUS));
            long decks = scenesDecks(space);
            if (built == null || decks != OrbitScene.RADII.length) {
                tidy.run();
                helper.fail("built twice, the scene has " + decks + " decks, not " + OrbitScene.RADII.length);
            }
            deck[0] = built;
        });
    }

    /** The scene's shells owned by {@code player} standing in the level. */
    private static List<BodyHost> shells(ServerLevel space, ServerPlayer player) {
        List<BodyHost> found = new ArrayList<>();
        for (Entity entity : space.getAllEntities()) {
            if (entity instanceof BodyHost host && !host.isRemoved() && host.getTags().contains(OrbitScene.SHELL_TAG) && player.getUUID().equals(host.owner())) {
                found.add(host);
            }
        }
        return found;
    }

    /** Forces every chunk the scene's decks go round over, as the owner's view above keeps them loaded. */
    private static List<long[]> force(ServerLevel space, BlockPos centre) {
        int r = OrbitScene.RADII[OrbitScene.RADII.length - 1] + 16;
        List<long[]> forced = new ArrayList<>();
        for (int cx = (centre.getX() - r) >> 4; cx <= (centre.getX() + r) >> 4; cx++) {
            for (int cz = (centre.getZ() - r) >> 4; cz <= (centre.getZ() + r) >> 4; cz++) {
                space.setChunkForced(cx, cz, true);
                forced.add(new long[] {cx, cz});
            }
        }
        return forced;
    }

    private static long scenesDecks(ServerLevel space) {
        return dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(space).getAllSubLevels().stream()
                .filter(s -> !s.isRemoved() && s.getName() != null && s.getName().startsWith(OrbitScene.PREFIX)).count();
    }

    private static ServerSubLevel named(ServerLevel space, String name) {
        for (var sub : dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(space).getAllSubLevels()) {
            if (sub instanceof ServerSubLevel ship && !ship.isRemoved() && name.equals(ship.getName())) {
                return ship;
            }
        }
        return null;
    }
}
