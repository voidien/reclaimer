package com.voidreclaimer.gametest.blackholes;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.CarriedEntities;
import com.voidreclaimer.blackhole.BlackHoleEdge;
import com.voidreclaimer.blackhole.BlackHoles;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.core.DeathMarker;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.HostRole;
import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.link.Links;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModDamageTypes;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A black hole's edge takes a body that crosses it (black holes Phase 2, {@link BlackHoleEdge}), through a real player tick by the black
 * hole nearest spawn: what it does to the body is {@code GoneForGoodGameTests}'. The pull's batch, so the mass test never changes the
 * black hole's edge under these.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BlackHoleEdgeGameTests {
    private BlackHoleEdgeGameTests() {}

    /** A body that ticks outside the edge is left alone, and one that ticks inside it is killed by the black hole. */
    @GameTest(template = "empty", batch = "black_hole_pull")
    public static void aBodyInsideABlackHolesEdgeIsTaken(GameTestHelper helper) {
        BlackHoles.Hole hole = hole(helper);
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 0, 0, 0);
        try {
            tickAt(player, out(hole, 1.0));
            helper.assertTrue(player.isAlive(), "a body a block outside the edge was taken");
            tickAt(player, out(hole, -1.0));
            takenByTheBlackHole(helper, player, "a body a block inside the edge");
        } finally {
            TestPlayers.remove(player);
        }
        helper.succeed();
    }

    /**
     * The main body a black hole takes leaves a death marker at the black hole, named for it and clearing within its reach, in place of
     * the marker it had (which pointed at a wreck from before); the marker is kept through the respawn, which saves and reads it back. The
     * death screen is told nothing came back, for its own line.
     */
    @GameTest(template = "empty", batch = "black_hole_pull")
    public static void aBodyTheBlackHoleTakesIsMarkedAtTheBlackHole(GameTestHelper helper) {
        BlackHoles.Hole hole = hole(helper);
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 0, 0, 0);
        ServerPlayer respawned = null;
        try {
            GlobalPos before = GlobalPos.of(player.level().dimension(), BlockPos.containing(out(hole, 50.0)));
            player.setData(ModAttachments.DEATH_MARKER, new DeathMarker(Optional.of(before), Optional.of(UUID.randomUUID())));
            var told = TestPlayers.record(player, com.voidreclaimer.network.DeathShellsPayload.TYPE);
            tickAt(player, out(hole, -1.0));
            takenByTheBlackHole(helper, player, "a body a block inside the edge");
            TestPlayers.stopRecording(player);
            // The death screen gets its own line: nothing came back (n1118g-bh-death-line).
            helper.assertTrue(told.count(com.voidreclaimer.network.DeathShellsPayload.class) == 1 && told.lastSent(com.voidreclaimer.network.DeathShellsPayload.class).nothingCameBack(),
                    "a body the black hole took told the screen " + told);
            helper.assertTrue(told.lastSent(com.voidreclaimer.network.DeathShellsPayload.class).wreckStacks() == 0, "no wreck was left, and the screen was told of one: " + told);
            DeathMarker marker = player.getData(ModAttachments.DEATH_MARKER);
            GlobalPos centre = GlobalPos.of(player.level().dimension(), BlockPos.containing(hole.centre()));
            helper.assertTrue(marker.pos().filter(centre::equals).isPresent(), "the marker is not at the black hole: " + marker);
            helper.assertTrue(marker.wreck().isEmpty(), "the marker still points at a wreck: " + marker);
            helper.assertTrue(marker.cause().filter(ModDamageTypes.BLACK_HOLE.location()::equals).isPresent(), "the marker does not name the black hole: " + marker);
            helper.assertTrue(marker.arrive() == hole.reach(), "the marker clears within " + marker.arrive() + ", not the reach " + hole.reach());
            respawned = player.server.getPlayerList().respawn(player, false, Entity.RemovalReason.KILLED);
            helper.assertTrue(respawned.getData(ModAttachments.DEATH_MARKER).equals(marker),
                    "the respawn changed the marker to " + respawned.getData(ModAttachments.DEATH_MARKER));
        } finally {
            TestPlayers.remove(respawned != null ? respawned : player);
        }
        helper.succeed();
    }

    /** A black hole's marker stays while the body is outside the black hole's reach, and clears once it is back inside it. */
    @GameTest(template = "empty", batch = "black_hole_pull")
    public static void aBlackHolesMarkerClearsWithinItsReach(GameTestHelper helper) {
        BlackHoles.Hole hole = hole(helper);
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 0, 0, 0);
        try {
            GlobalPos centre = GlobalPos.of(player.level().dimension(), BlockPos.containing(hole.centre()));
            DeathMarker marked = new DeathMarker(Optional.of(centre), Optional.empty(), Optional.of(ModDamageTypes.BLACK_HOLE.location()), hole.reach());
            player.setData(ModAttachments.DEATH_MARKER, marked);
            for (int i = 0; i < 20; i++) {
                tickAt(player, hole.centre().add(0, 0, hole.reach() + 4.0));
            }
            helper.assertTrue(player.isAlive(), "a body outside the reach was taken");
            helper.assertTrue(player.getData(ModAttachments.DEATH_MARKER).equals(marked), "cleared outside the reach: " + player.getData(ModAttachments.DEATH_MARKER));
            for (int i = 0; i < 20; i++) {
                tickAt(player, hole.centre().add(0, 0, hole.reach() - 4.0));
            }
            helper.assertTrue(player.isAlive(), "a body inside the reach was taken");
            helper.assertTrue(player.getData(ModAttachments.DEATH_MARKER).equals(DeathMarker.NONE), "not cleared inside the reach: " + player.getData(ModAttachments.DEATH_MARKER));
        } finally {
            TestPlayers.remove(player);
        }
        helper.succeed();
    }

    /** A body fast enough to pass through the edge between two ticks, both of them outside it, is taken all the same. */
    @GameTest(template = "empty", batch = "black_hole_pull")
    public static void aBodyThatPassesThroughTheEdgeBetweenTicksIsTaken(GameTestHelper helper) {
        BlackHoles.Hole hole = hole(helper);
        double edge = hole.edge();
        // A chord that dips just inside the edge, both ends just outside it, short enough to be flight and not a jump.
        double half = Math.min(8.0, edge / 2.0);
        double across = (Math.sqrt(edge * edge - half * half) + edge) / 2.0;
        Vec3 from = hole.centre().add(-half, 0, across);
        Vec3 to = hole.centre().add(half, 0, across);
        helper.assertTrue(from.distanceTo(hole.centre()) > edge && to.distanceTo(hole.centre()) > edge && 2 * half < BlackHoleEdge.JUMP,
                "the test's path is not two places outside the edge one flight apart");
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 0, 0, 0);
        try {
            tickAt(player, from);
            helper.assertTrue(player.isAlive(), "a body outside the edge was taken");
            tickAt(player, to);
            takenByTheBlackHole(helper, player, "a body that passed through the edge");
        } finally {
            TestPlayers.remove(player);
        }
        helper.succeed();
    }

    /** A jump (a teleport, a wake) from one side of a black hole to the other is not a path through it: only where it lands counts. */
    @GameTest(template = "empty", batch = "black_hole_pull")
    public static void aJumpPastABlackHoleIsNotACrossing(GameTestHelper helper) {
        BlackHoles.Hole hole = hole(helper);
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 0, 0, 0);
        try {
            double far = hole.edge() + BlackHoleEdge.JUMP;
            tickAt(player, hole.centre().add(0, 0, far));
            tickAt(player, hole.centre().add(0, 0, -far));
            helper.assertTrue(player.isAlive(), "a jump across the black hole took the body");
        } finally {
            TestPlayers.remove(player);
        }
        helper.succeed();
    }

    /** A creative body, and one another mod carries, are left alone inside the edge; once they are neither, the edge takes them. */
    @GameTest(template = "empty", batch = "black_hole_pull")
    public static void aCreativeOrCarriedBodyIsLeftAlone(GameTestHelper helper) {
        BlackHoles.Hole hole = hole(helper);
        Vec3 inside = out(hole, -1.0);
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 0, 0, 0);
        try {
            player.gameMode.changeGameModeForPlayer(GameType.CREATIVE);
            tickAt(player, inside);
            helper.assertTrue(player.isAlive(), "a creative body was taken");
            player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
            player.getPersistentData().putBoolean(CarriedEntities.FLAG, true);
            tickAt(player, inside);
            helper.assertTrue(player.isAlive(), "a carried body was taken");
            player.getPersistentData().remove(CarriedEntities.FLAG);
            tickAt(player, inside);
            takenByTheBlackHole(helper, player, "a body neither creative nor carried any more");
        } finally {
            TestPlayers.remove(player);
        }
        helper.succeed();
    }

    /** An addon that cancels the crossing ({@code BlackHoleCrossedEvent}) keeps the body, and is asked again each tick it stays inside. */
    @GameTest(template = "empty", batch = "black_hole_pull")
    public static void anAddonCanKeepABodyAtTheEdge(GameTestHelper helper) {
        BlackHoles.Hole hole = hole(helper);
        Vec3 inside = out(hole, -1.0);
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 0, 0, 0);
        try {
            player.addTag(TestEventListeners.NO_BLACK_HOLE);
            tickAt(player, inside);
            helper.assertTrue(player.getTags().contains(TestEventListeners.BLACK_HOLE_TOLD), "no event was fired for a body inside the edge");
            helper.assertTrue(player.isAlive(), "a body the event was cancelled for was taken");
            player.removeTag(TestEventListeners.NO_BLACK_HOLE);
            tickAt(player, inside);
            takenByTheBlackHole(helper, player, "a body no addon keeps any more");
        } finally {
            TestPlayers.remove(player);
        }
        helper.succeed();
    }

    /**
     * A shell flown into the edge is taken and the mind goes home, the same tick, with no death marker; and the main body, waiting four
     * blocks outside the edge, is not taken next tick for the shell's crossing (its path starts again where it wakes).
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "black_hole_pull")
    public static void aShellFlownIntoTheEdgeIsGoneAndTheMindWakesUnharmed(GameTestHelper helper) {
        BlackHoles.Hole hole = hole(helper);
        Vec3 home = out(hole, 3.0);
        TestAreas.inEntityTickingArea(helper, TestPlayers.deepSpace(helper), BlockPos.containing(home), 2, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, home.x, home.y - 0.9, home.z);
            BodyHost shell = BodyHost.spawn(space, player.position().add(1.5, 0.0, 0.0), HostRole.SHELL, Bodies.preset(BuiltinBodies.DRONE), player.getUUID());
            UUID id = shell.getUUID();
            helper.assertTrue(Links.link(player, shell) == Links.Result.LINKED, "no link");
            tickAt(player, out(hole, 2.0));
            helper.assertTrue(Links.state(player).linked(), "a shell outside the edge was taken");
            // Read in the crossing's own tick, one the marker's check does not run in: once the mind is home, that check would clear any
            // marker, since home is within the black hole's reach.
            player.tickCount += 10 - player.tickCount % 20;
            tickAt(player, out(hole, -1.0));
            helper.assertTrue(player.getData(ModAttachments.DEATH_MARKER).pos().isEmpty(),
                    "a shell's loss marked the black hole: " + player.getData(ModAttachments.DEATH_MARKER));
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertFalse(Links.state(player).linked(), "still in the shell"))
                    .thenExecute(() -> {
                        helper.assertTrue(Links.state(player).known(id).filter(LinkState.KnownShell::gone).isPresent(),
                                "the list does not say the shell is gone: " + Links.state(player).known(id));
                        Vec3 woke = player.getBoundingBox().getCenter();
                        helper.assertTrue(woke.distanceTo(hole.centre()) > hole.edge(), "the mind woke inside the edge, at " + woke);
                        player.doTick();
                        helper.assertTrue(player.isAlive(), "the main body was taken for the shell's crossing, waking at " + woke);
                        player.setData(ModAttachments.LINK, LinkState.NONE);
                        TestPlayers.remove(player);
                        helper.succeed();
                    });
        });
    }

    /** The black hole nearest spawn: the one these tests fly at. */
    private static BlackHoles.Hole hole(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlackHoles.Hole hole = BlackHoles.nearest(space, new Vec3(Config.SPAWN_X.get() + 0.5, Config.SPAWN_Y.get(), Config.SPAWN_Z.get() + 0.5), 3);
        helper.assertTrue(hole != null, "no black hole within three regions of spawn");
        return hole;
    }

    /** The place {@code past} blocks outside the edge (inside it when negative), along z from the middle. */
    private static Vec3 out(BlackHoles.Hole hole, double past) {
        return hole.centre().add(0, 0, hole.edge() + past);
    }

    /** Puts the middle of {@code player}'s box at {@code at} and runs one tick of the player's own. */
    private static void tickAt(ServerPlayer player, Vec3 at) {
        player.setPos(at.x, at.y - player.getBbHeight() / 2.0, at.z);
        player.setDeltaMovement(Vec3.ZERO);
        player.doTick();
    }

    private static void takenByTheBlackHole(GameTestHelper helper, ServerPlayer player, String what) {
        DamageSource last = player.getLastDamageSource();
        helper.assertTrue(player.isDeadOrDying(), what + " was not taken");
        helper.assertTrue(last != null && last.is(ModDamageTypes.BLACK_HOLE), what + " was killed by " + (last == null ? "nothing" : last.getMsgId()));
        player.setData(ModAttachments.LINK, LinkState.NONE);
    }
}
