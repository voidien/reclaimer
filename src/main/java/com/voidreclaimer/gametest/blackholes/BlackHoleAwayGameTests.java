package com.voidreclaimer.gametest.blackholes;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.blackhole.BlackHoleShips;
import com.voidreclaimer.blackhole.BlackHoles;
import com.voidreclaimer.blackhole.CrewAway;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModDamageTypes;
import com.voidreclaimer.ship.HelmBlockEntity;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.space.hold.Holds;
import com.voidreclaimer.space.hold.SavedHold;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The ledger of the crew away ({@code blackhole/CrewAway}): what is written as a player logs out aboard a vessel, what ends a line, the
 * wait of a player back whose vessel is not loaded yet, and the take at login of one whose vessel a black hole took while they were away
 * (known issue L159, closed). The ledger's own tests each have their own X, from 511,000, far from spawn's black holes; a line a test
 * writes by hand names a vessel nobody made, which is never loaded. The take's tests stand a deck 4 blocks outside the edge of spawn's
 * black hole, each on its own side (-x, +x, -z, +z), which falls in; each logs its player back in under its own name.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BlackHoleAwayGameTests {
    /** What this batch's tests made, for {@link #afterAway} to take away whatever a failed test left: each player and each vessel. */
    private static final Map<UUID, Boolean> PLAYERS = new ConcurrentHashMap<>();
    private static final Map<ServerSubLevel, ServerLevel> SHIPS = new ConcurrentHashMap<>();

    private BlackHoleAwayGameTests() {}

    /** A failed test may leave its players online, armed, with lines, and its vessels: none of it outlives the batch. */
    /** The players the seat batch's test began, apart from {@link #PLAYERS}: batches overlap, so its end must not take the other's. */
    private static final Map<UUID, Boolean> SEAT_PLAYERS = new ConcurrentHashMap<>();

    @AfterBatch(batch = "black_hole_away_seat")
    public static void afterAwaySeat(ServerLevel level) {
        MinecraftServer server = level.getServer();
        for (UUID id : List.copyOf(SEAT_PLAYERS.keySet())) {
            ServerPlayer online = server.getPlayerList().getPlayer(id);
            if (online != null) {
                TestPlayers.remove(online);
            }
            CrewAway.take(server, id);
        }
        SEAT_PLAYERS.clear();
    }

    @AfterBatch(batch = "black_hole_away")
    public static void afterAway(ServerLevel level) {
        MinecraftServer server = level.getServer();
        for (UUID id : List.copyOf(PLAYERS.keySet())) {
            ServerPlayer online = server.getPlayerList().getPlayer(id);
            if (online != null) {
                TestPlayers.remove(online);
            }
            CrewAway.take(server, id);
        }
        PLAYERS.clear();
        SHIPS.forEach((ship, space) -> removeShip(space, ship));
        SHIPS.clear();
    }

    /** {@code player}, noted for {@link #afterAway}. */
    private static ServerPlayer noted(ServerPlayer player) {
        PLAYERS.put(player.getUUID(), true);
        return player;
    }

    /**
     * {@code player}'s line if it was written before game tick {@code since}. A player who is back and aboard a vessel gets a new line at
     * every save, for a crash ({@code CrewAway.remember}), and a write of any ship in the suite saves them too: that one is no old line.
     */
    private static Optional<CrewAway.Aboard> lineFromBefore(MinecraftServer server, UUID player, long since) {
        return CrewAway.of(server, player).filter(line -> line.loggedOut() < since);
    }

    /**
     * A seat restored into a plot Sable has since given another vessel is not that vessel's Helm's (known issue restored-seat-reused-plot):
     * a seat at this vessel's Helm that names another vessel, as one saved before its own vessel went would, with a player in it, is no
     * pilot of this Helm even in the tick it comes back, before its own tick drops it, and the Helm still seats a pilot of its own.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "helm_seat_vessel")
    public static void aSeatFromAVesselThatWentIsNotTheHelmsOfTheNextOne(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        MinecraftServer server = space.getServer();
        BlockPos at = new BlockPos(504_000, 200, 0);
        TestAreas.inEntityTickingArea(helper, space, at, 3, () -> {
            farFromBlackHoles(helper, space, at);
            platform(space, at);
            space.setBlock(at.above(), ModBlocks.HELM.get().defaultBlockState(), 3);
            ServerSubLevel ship = assemble(helper, space, at, "vr_test_504000");
            ServerPlayer returning = null;
            ServerPlayer pilot = null;
            com.voidreclaimer.ship.HelmSeat seat = null;
            try {
                BlockPos helmPos = null;
                for (BlockPos pos : Ships.blocksOf(space, ship)) {
                    if (space.getBlockEntity(pos) instanceof HelmBlockEntity) {
                        helmPos = pos.immutable();
                    }
                }
                helper.assertTrue(helmPos != null, "no Helm aboard");
                HelmBlockEntity helm = (HelmBlockEntity) space.getBlockEntity(helmPos);
                Vec3 spot = com.voidreclaimer.ship.HelmSeat.worldSpot(space, helmPos);
                // A seat as a save restores it: at this Helm's place in the plots, taken on a vessel that has gone.
                seat = com.voidreclaimer.ship.HelmSeat.at(space, helmPos, spot);
                net.minecraft.nbt.CompoundTag saved = seat.saveWithoutId(new net.minecraft.nbt.CompoundTag());
                saved.putUUID("ship", UUID.randomUUID());
                seat.load(saved);
                helper.assertTrue(space.addFreshEntity(seat), "the restored seat was not added");
                returning = TestPlayers.survivalInDeepSpace(helper, spot.x, spot.y + 1, spot.z);
                helper.assertTrue(returning.startRiding(seat, true), "the returning player could not sit in the restored seat");
                helper.assertTrue(helm.pilot() == null, "the Helm took a seat from another vessel as its own: its pilot is " + helm.pilot());
                pilot = TestPlayers.survivalInDeepSpace(helper, spot.x, spot.y + 1, spot.z);
                helper.assertTrue(helm.seat(pilot) && helm.pilot() == pilot, "the Helm did not seat its own pilot beside a seat from another vessel");
            } finally {
                if (seat != null) {
                    seat.discard();
                }
                UUID returningId = returning == null ? null : returning.getUUID();
                UUID pilotId = pilot == null ? null : pilot.getUUID();
                if (returning != null) {
                    TestPlayers.remove(returning);
                }
                if (pilot != null) {
                    TestPlayers.remove(pilot);
                }
                removeShip(space, ship);
                forget(server, returningId, pilotId);
            }
            helper.succeed();
        });
    }

    /** A pilot seated at the Helm and a body held in the vessel's frame, logging out, are each written down as aboard it. */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "black_hole_away")
    public static void aBodyHeldOrSeatedAtLogoutIsWrittenDown(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        MinecraftServer server = space.getServer();
        BlockPos at = new BlockPos(511_000, 200, 0);
        TestAreas.inEntityTickingArea(helper, space, at, 3, () -> {
            farFromBlackHoles(helper, space, at);
            platform(space, at);
            space.setBlock(at.above(), ModBlocks.HELM.get().defaultBlockState(), 3);
            ServerSubLevel ship = assemble(helper, space, at, "vr_test_511000");
            UUID pilotId = null;
            UUID heldId = null;
            try {
                BlockPos helmPos = null;
                for (BlockPos pos : Ships.blocksOf(space, ship)) {
                    if (space.getBlockEntity(pos) instanceof HelmBlockEntity) {
                        helmPos = pos.immutable();
                    }
                }
                helper.assertTrue(helmPos != null, "no Helm aboard");
                Vec3 seat = ship.logicalPose().transformPosition(Vec3.atBottomCenterOf(helmPos));
                ServerPlayer pilot = noted(TestPlayers.survivalInDeepSpace(helper, seat.x, seat.y + 1, seat.z));
                pilotId = pilot.getUUID();
                helper.assertTrue(((HelmBlockEntity) space.getBlockEntity(helmPos)).seat(pilot), "the pilot could not sit at the Helm");
                Vec3 standing = Vec3.atBottomCenterOf(at.above().west());
                ServerPlayer held = noted(TestPlayers.survivalInDeepSpace(helper, standing.x, standing.y, standing.z));
                heldId = held.getUUID();
                Holds.hold(held, ship, Direction.UP, HeldDecks.PULL);
                helper.assertTrue(BlackHoleShips.vesselOf(pilot) == ship, "the pilot is not aboard before the logout");
                helper.assertTrue(BlackHoleShips.vesselOf(held) == ship, "the held body is not aboard before the logout");
                long before = server.overworld().getGameTime();
                TestPlayers.remove(pilot);
                TestPlayers.remove(held);
                for (UUID id : new UUID[] {pilotId, heldId}) {
                    String who = id.equals(pilotId) ? "the pilot" : "the held body";
                    Optional<CrewAway.Aboard> line = CrewAway.of(server, id);
                    helper.assertTrue(line.isPresent(), who + " was not written down at logout");
                    helper.assertTrue(line.get().vessel().equals(ship.getUniqueId()) && line.get().level().equals(space.dimension()),
                            who + "'s line names another vessel: " + line.get());
                    helper.assertTrue(line.get().name().equals(Optional.of("vr_test_511000")), who + "'s line has not the vessel's name: " + line.get());
                    helper.assertTrue(line.get().loggedOut() >= before && line.get().lost().isEmpty(), who + "'s line is not a fresh one: " + line.get());
                }
            } finally {
                removeShip(space, ship);
                forget(server, pilotId, heldId);
            }
            helper.succeed();
        });
    }

    /** A logout aboard no vessel ends the line a player had, unless a black hole took their vessel: that one stays, to be taken. */
    @GameTest(template = "empty", timeoutTicks = 100, batch = "black_hole_away")
    public static void aLogoutOffAnyVesselClearsTheLine(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        MinecraftServer server = space.getServer();
        ServerPlayer drifting = noted(TestPlayers.survivalInDeepSpace(helper, 512_000.5, 200, 0.5));
        ServerPlayer lost = noted(TestPlayers.survivalInDeepSpace(helper, 512_004.5, 200, 0.5));
        UUID driftingId = drifting.getUUID();
        UUID lostId = lost.getUUID();
        try {
            CrewAway.write(server, driftingId, CrewAway.Aboard.at(space.dimension(), UUID.randomUUID(), Optional.empty(), 0));
            CrewAway.write(server, lostId, lostLine(space, UUID.randomUUID()));
            TestPlayers.remove(drifting);
            TestPlayers.remove(lost);
            helper.assertTrue(CrewAway.of(server, driftingId).isEmpty(), "a logout aboard no vessel left the line: " + CrewAway.of(server, driftingId));
            helper.assertTrue(CrewAway.of(server, lostId).flatMap(CrewAway.Aboard::lost).isPresent(),
                    "a logout aboard no vessel ended a line whose vessel was lost: " + CrewAway.of(server, lostId));
        } finally {
            forget(server, driftingId, lostId);
        }
        helper.succeed();
    }

    /**
     * A vessel removed for good another way (a portal crossing, a disassembly) ends the lines aboard it, and its crew come back as before,
     * with no ship; a line whose vessel a black hole took first stays.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "black_hole_away")
    public static void aVesselRemovedOtherwiseDropsItsAwayCrew(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        MinecraftServer server = space.getServer();
        BlockPos at = new BlockPos(513_000, 200, 0);
        UUID marked = UUID.randomUUID();
        TestAreas.inEntityTickingArea(helper, space, at, 3, () -> {
            farFromBlackHoles(helper, space, at);
            platform(space, at);
            ServerSubLevel ship = assemble(helper, space, at, "vr_test_513000");
            UUID heldId = null;
            try {
                ServerPlayer held = heldAboard(helper, space, ship, at);
                heldId = held.getUUID();
                TestPlayers.remove(held);
                helper.assertTrue(CrewAway.of(server, heldId).isPresent(), "the held body was not written down at logout");
                CrewAway.write(server, marked, lostLine(space, ship.getUniqueId()));
                SubLevelContainer.getContainer(space).removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
                helper.assertTrue(CrewAway.of(server, heldId).isEmpty(), "the line outlived its vessel: " + CrewAway.of(server, heldId));
                helper.assertTrue(CrewAway.of(server, marked).isPresent(), "the vessel's removal ended a line a black hole had marked");
            } finally {
                removeShip(space, ship);
                forget(server, heldId, marked);
            }
            helper.succeed();
        });
    }

    /**
     * A player back whose vessel is here has no line any more: whoever is aboard it is its crew, as the edge counts them. One whose vessel
     * is not loaded is armed, and the line ends once they are aboard a vessel again.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "black_hole_away")
    public static void aBodyBackAboardAtLoginEndsItsLine(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        MinecraftServer server = space.getServer();
        BlockPos at = new BlockPos(514_000, 200, 0);
        TestAreas.inEntityTickingArea(helper, space, at, 3, () -> {
            farFromBlackHoles(helper, space, at);
            platform(space, at);
            ServerSubLevel ship = assemble(helper, space, at, "vr_test_514000");
            ServerPlayer held = heldAboard(helper, space, ship, at);
            UUID id = held.getUUID();
            TestPlayers.remove(held);
            helper.assertTrue(CrewAway.of(server, id).isPresent(), "the held body was not written down at logout");
            ServerPlayer back = noted(TestPlayers.joinAs(helper, id));
            helper.assertTrue(CrewAway.of(server, id).isEmpty() && !CrewAway.armed(id),
                    "a player back with their vessel here kept the line: " + CrewAway.of(server, id));
            TestPlayers.remove(back);
            // Now a line naming a vessel that is not loaded: the player is armed until aboard again.
            CrewAway.write(server, id, CrewAway.Aboard.at(space.dimension(), UUID.randomUUID(), Optional.empty(), 0));
            long since = server.overworld().getGameTime();
            ServerPlayer again = noted(TestPlayers.joinAs(helper, id));
            helper.assertTrue(lineFromBefore(server, id, since).isPresent() && CrewAway.armed(id), "a player back with their vessel unloaded is not armed");
            Holds.hold(again, ship, Direction.UP, HeldDecks.PULL);
            helper.assertTrue(BlackHoleShips.vesselOf(again) == ship, "the player is not aboard after the hold");
            helper.startSequence()
                    .thenIdle(2)
                    .thenExecute(() -> {
                        try {
                            helper.assertTrue(lineFromBefore(server, id, since).isEmpty() && !CrewAway.armed(id),
                                    "a player aboard a vessel again kept the line: " + CrewAway.of(server, id));
                        } finally {
                            TestPlayers.remove(again);
                            removeShip(space, ship);
                            forget(server, id);
                        }
                    })
                    .thenSucceed();
        });
    }

    /** An armed player who is not aboard any vessel loses the line once {@link SavedHold#WAIT_UNLOADED} ticks pass, and not before. */
    @GameTest(template = "empty", timeoutTicks = 800, batch = "black_hole_away")
    public static void anArmedLineEndsAfterTheWait(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        MinecraftServer server = space.getServer();
        ServerPlayer first = noted(TestPlayers.survivalInDeepSpace(helper, 515_000.5, 200, 0.5));
        UUID id = first.getUUID();
        TestPlayers.remove(first);
        CrewAway.write(server, id, CrewAway.Aboard.at(space.dimension(), UUID.randomUUID(), Optional.empty(), 0));
        ServerPlayer back = noted(TestPlayers.joinAs(helper, id));
        int armedAt = server.getTickCount();
        helper.assertTrue(CrewAway.armed(id), "a player back with their vessel unloaded is not armed");
        helper.startSequence()
                .thenIdle(SavedHold.WAIT_UNLOADED - 20)
                .thenExecute(() -> helper.assertTrue(CrewAway.of(server, id).isPresent() && CrewAway.armed(id),
                        "the line ended before the wait passed, after " + (server.getTickCount() - armedAt) + " ticks"))
                .thenWaitUntil(() -> helper.assertTrue(CrewAway.of(server, id).isEmpty(), "the line outlived the wait"))
                .thenExecute(() -> {
                    try {
                        int waited = server.getTickCount() - armedAt;
                        helper.assertTrue(waited >= SavedHold.WAIT_UNLOADED, "the line ended after " + waited + " ticks, not " + SavedHold.WAIT_UNLOADED);
                        helper.assertTrue(!CrewAway.armed(id), "the player is still armed after the wait");
                    } finally {
                        TestPlayers.remove(back);
                        forget(server, id);
                    }
                })
                .thenSucceed();
    }

    /** A guest who logs out again while still waiting for their vessel keeps the line, and is armed again at the next login. */
    @GameTest(template = "empty", timeoutTicks = 100, batch = "black_hole_away")
    public static void aGuestWhoLeavesAgainWhileWaitingKeepsTheLine(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        MinecraftServer server = space.getServer();
        ServerPlayer first = noted(TestPlayers.survivalInDeepSpace(helper, 516_000.5, 200, 0.5));
        UUID id = first.getUUID();
        TestPlayers.remove(first);
        UUID vessel = UUID.randomUUID();
        CrewAway.write(server, id, CrewAway.Aboard.at(space.dimension(), vessel, Optional.empty(), 0));
        try {
            ServerPlayer back = noted(TestPlayers.joinAs(helper, id));
            helper.assertTrue(CrewAway.armed(id), "a player back with their vessel unloaded is not armed");
            TestPlayers.remove(back);
            helper.assertTrue(CrewAway.of(server, id).map(CrewAway.Aboard::vessel).equals(Optional.of(vessel)),
                    "a guest who left again while waiting lost the line: " + CrewAway.of(server, id));
            helper.assertTrue(!CrewAway.armed(id), "a guest who left is still armed");
            ServerPlayer again = noted(TestPlayers.joinAs(helper, id));
            helper.assertTrue(CrewAway.armed(id), "the guest is not armed again at the next login");
            TestPlayers.remove(again);
        } finally {
            forget(server, id);
        }
        helper.succeed();
    }

    /**
     * An armed player who goes on from where they came back, further than a waiting body may move, has no line any more: whatever takes
     * the vessel now, they were not waiting for it. A step within that keeps it.
     */
    @GameTest(template = "empty", timeoutTicks = 100, batch = "black_hole_away")
    public static void anArmedPlayerWhoGoesOnLosesTheLine(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        MinecraftServer server = space.getServer();
        ServerPlayer first = noted(TestPlayers.survivalInDeepSpace(helper, 517_000.5, 200, 0.5));
        UUID id = first.getUUID();
        TestPlayers.remove(first);
        CrewAway.write(server, id, CrewAway.Aboard.at(space.dimension(), UUID.randomUUID(), Optional.empty(), 0));
        ServerPlayer back = noted(TestPlayers.joinAs(helper, id));
        helper.assertTrue(CrewAway.armed(id), "a player back with their vessel unloaded is not armed");
        back.teleportTo(back.getX() + Holds.MOST_MOVE - 1, back.getY(), back.getZ());
        helper.startSequence()
                .thenIdle(1)
                .thenExecute(() -> helper.assertTrue(CrewAway.of(server, id).isPresent() && CrewAway.armed(id),
                        "a step of " + (Holds.MOST_MOVE - 1) + " blocks ended the line"))
                .thenExecute(() -> back.teleportTo(back.getX() + 3, back.getY(), back.getZ()))
                .thenIdle(1)
                .thenExecute(() -> helper.assertTrue(CrewAway.of(server, id).isEmpty() && !CrewAway.armed(id),
                        "a player gone on " + (Holds.MOST_MOVE + 2) + " blocks kept the line: " + CrewAway.of(server, id)))
                .thenSucceed();
    }

    /** An armed player's line ends once its vessel is loaded, aboard it or not: whoever is aboard it then is its crew. */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "black_hole_away")
    public static void anArmedLineEndsOnceItsVesselLoads(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        MinecraftServer server = space.getServer();
        BlockPos at = new BlockPos(518_000, 200, 0);
        TestAreas.inEntityTickingArea(helper, space, at, 3, () -> {
            farFromBlackHoles(helper, space, at);
            platform(space, at);
            ServerSubLevel ship = assemble(helper, space, at, "vr_test_518000");
            ServerPlayer first = noted(TestPlayers.survivalInDeepSpace(helper, at.getX() + 20.5, at.getY(), at.getZ() + 0.5));
            UUID id = first.getUUID();
            TestPlayers.remove(first);
            CrewAway.write(server, id, CrewAway.Aboard.at(space.dimension(), UUID.randomUUID(), Optional.empty(), 0));
            ServerPlayer back = noted(TestPlayers.joinAs(helper, id));
            helper.assertTrue(CrewAway.armed(id), "a player back with their vessel unloaded is not armed");
            // As if the vessel the line names had just loaded: it now names one that is here.
            CrewAway.write(server, id, CrewAway.Aboard.at(space.dimension(), ship.getUniqueId(), Optional.empty(), 0));
            helper.assertTrue(BlackHoleShips.vesselOf(back) == null, "the player is aboard the vessel");
            helper.startSequence()
                    .thenIdle(1)
                    .thenExecute(() -> helper.assertTrue(CrewAway.of(server, id).isEmpty() && !CrewAway.armed(id),
                            "a line outlived its vessel loading: " + CrewAway.of(server, id)))
                    .thenSucceed();
        });
    }

    /**
     * A body still waiting for its vessel to load as it logs out (its saved hold names it, and it is held in nothing) is written down as
     * aboard it; one whose line a black hole marked keeps what took it.
     */
    @GameTest(template = "empty", timeoutTicks = 100, batch = "black_hole_away")
    public static void aBodyWaitingForItsVesselAtLogoutIsWrittenDown(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        MinecraftServer server = space.getServer();
        ServerPlayer waiting = noted(TestPlayers.survivalInDeepSpace(helper, 519_000.5, 200, 0.5));
        ServerPlayer marked = noted(TestPlayers.survivalInDeepSpace(helper, 519_004.5, 200, 0.5));
        UUID vessel = UUID.randomUUID();
        for (ServerPlayer body : new ServerPlayer[] {waiting, marked}) {
            body.setData(ModAttachments.SAVED_HOLD, new SavedHold(vessel, Direction.UP, HeldDecks.PULL, body.position(), Vec3.ZERO, true, false, 0,
                    false));
        }
        CrewAway.write(server, marked.getUUID(), lostLine(space, vessel));
        TestPlayers.remove(waiting);
        TestPlayers.remove(marked);
        Optional<CrewAway.Aboard> line = CrewAway.of(server, waiting.getUUID());
        helper.assertTrue(line.map(CrewAway.Aboard::vessel).equals(Optional.of(vessel)) && line.get().lost().isEmpty()
                && line.get().level().equals(space.dimension()), "a body waiting for its vessel was not written down as aboard it: " + line);
        helper.assertTrue(CrewAway.of(server, marked.getUUID()).flatMap(CrewAway.Aboard::lost).isPresent(),
                "a waiting body's logout wrote over a line a black hole had marked: " + CrewAway.of(server, marked.getUUID()));
        helper.succeed();
    }

    /**
     * A body held aboard a vessel logs out; the vessel falls in while they are away and the edge marks their line; at their next login,
     * after their first tick, they are taken by that black hole, as if aboard: dead of it, their marker at it, their saved hold gone, and
     * the line with it.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "black_hole_away")
    public static void aCrewAwayWhenTheEdgeTookTheirVesselIsTakenAtLogin(GameTestHelper helper) {
        BlackHoles.Hole hole = hole(helper);
        ServerLevel space = TestPlayers.deepSpace(helper);
        MinecraftServer server = space.getServer();
        BlockPos at = BlockPos.containing(hole.centre().add(-(hole.edge() + 4), 0, 0));
        TestAreas.inEntityTickingArea(helper, space, at, 3, () -> {
            platform(space, at);
            ServerSubLevel ship = assemble(helper, space, at, "vr_test_away_taken");
            ServerPlayer held = heldAboard(helper, space, ship, at);
            UUID id = held.getUUID();
            TestPlayers.remove(held);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(ship.isRemoved(), "the vessel is still there"))
                    .thenExecute(() -> {
                        Optional<CrewAway.Aboard> line = CrewAway.of(server, id);
                        helper.assertTrue(line.flatMap(CrewAway.Aboard::lost).isPresent(), "the edge did not mark the line of a body away: " + line);
                        helper.assertTrue(line.get().lost().get().kind().equals(hole.kindId()), "the mark names another black hole: " + line);
                        ServerPlayer back = noted(TestPlayers.joinAs(helper, id, "vr_test_away_taken"));
                        var chat = TestPlayers.recordPackets(back, net.minecraft.network.protocol.game.ClientboundSystemChatPacket.class);
                        helper.assertTrue(!back.isCreative(), "the player came back creative");
                        back.hasChangedDimension();
                        back.doTick();
                        helper.runAfterDelay(3, () -> {
                            try {
                                DamageSource last = back.getLastDamageSource();
                                helper.assertTrue(back.isDeadOrDying() && last != null && last.is(ModDamageTypes.BLACK_HOLE),
                                        "a player whose vessel was lost while away was not taken at login: " + (last == null ? "no damage" : last.getMsgId()));
                                helper.assertTrue(CrewAway.of(server, id).isEmpty(), "the line outlived the take: " + CrewAway.of(server, id));
                                helper.assertTrue(told(chat, "vr_test_away_taken") == 1, "the player taken at login was not told once why, with the vessel's name");
                                helper.assertTrue(back.getExistingDataOrNull(ModAttachments.SAVED_HOLD) == null, "the body kept its saved hold in the vessel");
                                var marker = back.getExistingDataOrNull(ModAttachments.DEATH_MARKER);
                                helper.assertTrue(marker != null && marker.cause().equals(Optional.of(ModDamageTypes.BLACK_HOLE.location()))
                                        && marker.pos().map(pos -> pos.pos().equals(BlockPos.containing(hole.centre()))).orElse(false),
                                        "the death marker is not at the black hole: " + marker);
                            } finally {
                                TestPlayers.remove(back);
                                forget(server, id);
                            }
                            helper.succeed();
                        });
                    });
        });
    }

    /**
     * A guest back and armed, their vessel not boarded yet (a body still waiting for it, a pilot whose seat went with the unload), is taken
     * with it when the edge takes it as it loads, though far from it, and their line ends. The vessel is made inside the edge in the tick
     * the guest is armed, as one a wake carried in: the edge's look at the end of that tick comes before the sweep that would end the arm
     * of a guest whose vessel is loaded.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "black_hole_away")
    public static void aGuestBackBeforeTheVesselWentIsTakenWithIt(GameTestHelper helper) {
        BlackHoles.Hole hole = hole(helper);
        ServerLevel space = TestPlayers.deepSpace(helper);
        MinecraftServer server = space.getServer();
        BlockPos at = BlockPos.containing(hole.centre().add(hole.edge() - 3, 0, 0));
        TestAreas.inEntityTickingArea(helper, space, at, 3, () -> {
            platform(space, at);
            // Far out past the edge, so the edge never takes the guest for being in it.
            ServerPlayer guest = noted(TestPlayers.survivalInDeepSpace(helper, hole.centre().x + hole.edge() + 40.5, at.getY() + 1, at.getZ() + 0.5));
            UUID id = guest.getUUID();
            ServerSubLevel ship = assemble(helper, space, at, "vr_test_away_armed");
            CrewAway.write(server, id, CrewAway.Aboard.at(space.dimension(), ship.getUniqueId(), Optional.empty(), 0));
            CrewAway.arm(guest);
            helper.assertTrue(CrewAway.armed(id) && BlackHoleShips.vesselOf(guest) == null, "the guest is not armed, or is aboard");
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(ship.isRemoved(), "the vessel is still there"))
                    .thenExecute(() -> {
                        DamageSource last = guest.getLastDamageSource();
                        helper.assertTrue(guest.isDeadOrDying() && last != null && last.is(ModDamageTypes.BLACK_HOLE),
                                "an armed guest was not taken with the vessel: " + (last == null ? "no damage" : last.getMsgId()));
                        helper.assertTrue(CrewAway.of(server, id).isEmpty() && !CrewAway.armed(id), "the guest's line outlived the take: " + CrewAway.of(server, id));
                    })
                    .thenSucceed();
        });
    }

    /** A vessel an addon spares at the edge marks no one: its crew away come back to it, alive, and their line ends at login. */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "black_hole_away")
    public static void aVesselAnAddonSparesTakesNoOneAtLogin(GameTestHelper helper) {
        BlackHoles.Hole hole = hole(helper);
        ServerLevel space = TestPlayers.deepSpace(helper);
        MinecraftServer server = space.getServer();
        BlockPos at = BlockPos.containing(hole.centre().add(0, 0, -(hole.edge() + 4)));
        TestAreas.inEntityTickingArea(helper, space, at, 3, () -> {
            platform(space, at);
            ServerSubLevel ship = assemble(helper, space, at, TestEventListeners.SPARED_SHIP + "_away");
            ServerPlayer held = heldAboard(helper, space, ship, at);
            UUID id = held.getUUID();
            TestPlayers.remove(held);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(middle(ship).distanceTo(hole.centre()) < hole.edge() - 1, "the vessel has not crossed the edge"))
                    .thenExecute(() -> {
                        helper.assertTrue(!ship.isRemoved(), "the edge took a vessel an addon spares");
                        helper.assertTrue(CrewAway.of(server, id).isPresent() && CrewAway.of(server, id).get().lost().isEmpty(),
                                "a spared vessel marked its crew away: " + CrewAway.of(server, id));
                        long since = server.overworld().getGameTime();
                        helper.assertTrue(lineFromBefore(server, id, since).isPresent(), "the line is no older than the login, which this test needs");
                        ServerPlayer back = noted(TestPlayers.joinAs(helper, id, "vr_test_away_spared"));
                        helper.assertTrue(CrewAway.of(server, id).isEmpty(), "a login with the vessel here kept the line: " + CrewAway.of(server, id));
                        back.hasChangedDimension();
                        back.doTick();
                        helper.runAfterDelay(3, () -> {
                            try {
                                helper.assertTrue(back.isAlive(), "a player back to a spared vessel was taken");
                                helper.assertTrue(lineFromBefore(server, id, since).isEmpty(), "the line outlived a login with the vessel here: " + CrewAway.of(server, id));
                            } finally {
                                TestPlayers.remove(back);
                                removeShip(space, ship);
                                forget(server, id);
                            }
                            helper.succeed();
                        });
                    });
        });
    }

    /**
     * A player an addon spares from the black hole ({@code BlackHoleCrossedEvent} cancelled) is told at login and left alive, with no ship:
     * the line and the saved hold in the lost vessel are gone all the same.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "black_hole_away")
    public static void aBodyAnAddonSparesAtLoginIsLeftWithNoShip(GameTestHelper helper) {
        BlackHoles.Hole hole = hole(helper);
        ServerLevel space = TestPlayers.deepSpace(helper);
        MinecraftServer server = space.getServer();
        BlockPos at = BlockPos.containing(hole.centre().add(0, 0, hole.edge() + 4));
        TestAreas.inEntityTickingArea(helper, space, at, 3, () -> {
            platform(space, at);
            ServerSubLevel ship = assemble(helper, space, at, "vr_test_away_body_spared");
            ServerPlayer held = heldAboard(helper, space, ship, at);
            held.addTag(TestEventListeners.NO_BLACK_HOLE);
            UUID id = held.getUUID();
            TestPlayers.remove(held);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(ship.isRemoved(), "the vessel is still there"))
                    .thenExecute(() -> {
                        helper.assertTrue(CrewAway.of(server, id).flatMap(CrewAway.Aboard::lost).isPresent(), "the edge did not mark the line");
                        ServerPlayer back = noted(TestPlayers.joinAs(helper, id, "vr_test_away_body_spared"));
                        var chat = TestPlayers.recordPackets(back, net.minecraft.network.protocol.game.ClientboundSystemChatPacket.class);
                        helper.assertTrue(back.getTags().contains(TestEventListeners.NO_BLACK_HOLE), "the player came back without the test's tag");
                        back.hasChangedDimension();
                        back.doTick();
                        helper.runAfterDelay(3, () -> {
                            try {
                                helper.assertTrue(back.getTags().contains(TestEventListeners.BLACK_HOLE_TOLD), "the addon was not asked about the player at login");
                                helper.assertTrue(back.isAlive(), "a player an addon spares was taken at login");
                                helper.assertTrue(told(chat, null) == 0, "a player an addon spares was told their vessel took them");
                                helper.assertTrue(CrewAway.of(server, id).isEmpty(), "the line outlived the login: " + CrewAway.of(server, id));
                                helper.assertTrue(back.getExistingDataOrNull(ModAttachments.SAVED_HOLD) == null, "the body kept its saved hold in the lost vessel");
                            } finally {
                                TestPlayers.remove(back);
                                forget(server, id);
                            }
                            helper.succeed();
                        });
                    });
        });
    }

    /**
     * A pilot who logged out seated at the Helm of a vessel lost meanwhile comes back in its seat (saved with them); spared at login by an
     * addon, they are put down where they sat, off the seat, and never at the seat's own dismount place, the Helm's place in the vessel's
     * plot. Far from every black hole: the line is marked by hand, and the vessel removed. In a batch of its own: the seat comes back
     * naming its Helm's place in the plot, which Sable gives the next vessel made, so another test's Helm there would find this pilot in
     * it (known issue {@code restored-seat-reused-plot}).
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "black_hole_away_seat")
    public static void aPilotAnAddonSparesAtLoginIsPutDownWhereTheySat(GameTestHelper helper) {
        BlackHoles.Hole hole = hole(helper);
        ServerLevel space = TestPlayers.deepSpace(helper);
        MinecraftServer server = space.getServer();
        BlockPos at = new BlockPos(521_000, 200, 0);
        TestAreas.inEntityTickingArea(helper, space, at, 3, () -> {
            farFromBlackHoles(helper, space, at);
            platform(space, at);
            space.setBlock(at.above(), ModBlocks.HELM.get().defaultBlockState(), 3);
            ServerSubLevel ship = assemble(helper, space, at, "vr_test_away_pilot_spared");
            BlockPos helmPos = null;
            for (BlockPos pos : Ships.blocksOf(space, ship)) {
                if (space.getBlockEntity(pos) instanceof HelmBlockEntity) {
                    helmPos = pos.immutable();
                }
            }
            helper.assertTrue(helmPos != null, "no Helm aboard");
            Vec3 seat = ship.logicalPose().transformPosition(Vec3.atBottomCenterOf(helmPos));
            ServerPlayer pilot = TestPlayers.survivalInDeepSpace(helper, seat.x, seat.y + 1, seat.z);
            SEAT_PLAYERS.put(pilot.getUUID(), true);
            helper.assertTrue(((HelmBlockEntity) space.getBlockEntity(helmPos)).seat(pilot), "the pilot could not sit at the Helm");
            helper.assertTrue(BlackHoleShips.vesselOf(pilot) == ship, "the pilot is not aboard before the logout");
            pilot.addTag(TestEventListeners.NO_BLACK_HOLE);
            UUID id = pilot.getUUID();
            Vec3 sat = pilot.position();
            TestPlayers.remove(pilot);
            long now = server.overworld().getGameTime();
            CrewAway.write(server, id, new CrewAway.Aboard(space.dimension(), ship.getUniqueId(), Optional.of("vr_test_away_pilot_spared"), now,
                    Optional.of(CrewAway.Lost.of(hole, now))));
            removeShip(space, ship);
            helper.assertTrue(CrewAway.of(server, id).flatMap(CrewAway.Aboard::lost).isPresent(), "the vessel's removal ended the marked line");
            ServerPlayer back = TestPlayers.joinAs(helper, id, "vr_test_away_pilot_spared");
            helper.assertTrue(back.getVehicle() != null, "the pilot did not come back in their seat, which this test needs");
            back.hasChangedDimension();
            back.doTick();
            helper.runAfterDelay(3, () -> {
                try {
                    helper.assertTrue(back.getTags().contains(TestEventListeners.BLACK_HOLE_TOLD), "the addon was not asked about the pilot at login");
                    helper.assertTrue(back.isAlive(), "a pilot an addon spares was taken at login");
                    helper.assertTrue(back.getVehicle() == null, "the spared pilot is still seated");
                    helper.assertTrue(back.position().distanceTo(sat) < 3.0, "the spared pilot was put down at " + back.position() + ", not where they sat ("
                            + sat + ")");
                    helper.assertTrue(CrewAway.of(server, id).isEmpty(), "the line outlived the login: " + CrewAway.of(server, id));
                } finally {
                    TestPlayers.remove(back);
                    forget(server, id);
                }
                helper.succeed();
            });
        });
    }

    /**
     * A body that logged out held by a ship's own field (a hold of the rule's, so its {@code BodyHoldEvent.Enter} was posted) in a vessel a
     * black hole took in a session that did not see it go comes back still waiting for it; the take forgets that saved hold, and posts its
     * {@code Leave} once, so Enter and Leave still pair. The vessel is a made-up id, as after a restart; an addon spares the body.
     */
    @GameTest(template = "empty", timeoutTicks = 100, batch = "black_hole_away")
    public static void aRuleHoldSavedInALostVesselIsForgottenWithItsLeave(GameTestHelper helper) {
        BlackHoles.Hole hole = hole(helper);
        ServerLevel space = TestPlayers.deepSpace(helper);
        MinecraftServer server = space.getServer();
        UUID vessel = new UUID(0x519500L, 0x1EAFEL);
        ServerPlayer body = noted(TestPlayers.survivalInDeepSpace(helper, 519_500.5, 200, 0.5));
        body.addTag(TestEventListeners.COUNT_HOLD);
        body.addTag(TestEventListeners.NO_BLACK_HOLE);
        body.setData(ModAttachments.SAVED_HOLD, new SavedHold(vessel, Direction.UP, HeldDecks.PULL, body.position(), Vec3.ZERO, true, true, 0.0, false));
        UUID id = body.getUUID();
        TestPlayers.remove(body);
        long now = server.overworld().getGameTime();
        CrewAway.write(server, id, new CrewAway.Aboard(space.dimension(), vessel, Optional.empty(), now, Optional.of(CrewAway.Lost.of(hole, now))));
        ServerPlayer back = noted(TestPlayers.joinAs(helper, id, "vr_test_away_rule_hold"));
        helper.assertTrue(back.getExistingDataOrNull(ModAttachments.SAVED_HOLD) != null, "the body did not come back with its saved hold, which this test needs");
        back.hasChangedDimension();
        back.doTick();
        helper.runAfterDelay(3, () -> {
            try {
                helper.assertTrue(back.isAlive(), "a body an addon spares was taken at login");
                helper.assertTrue(back.getExistingDataOrNull(ModAttachments.SAVED_HOLD) == null, "the saved hold in the lost vessel outlived the take");
                int leaves = back.getPersistentData().getInt(TestEventListeners.LEAVES);
                helper.assertTrue(leaves == 1, "the forgotten hold of the rule's own posted " + leaves + " Leave events, not 1");
                helper.assertTrue(CrewAway.of(server, id).isEmpty(), "the line outlived the login: " + CrewAway.of(server, id));
            } finally {
                TestPlayers.remove(back);
                forget(server, id);
            }
            helper.succeed();
        });
    }

    /** How many of the recorded chat lines are the take's ({@code CrewAway.TOLD}), naming {@code vessel} when it is given. */
    private static long told(List<net.minecraft.network.protocol.Packet<?>> chat, String vessel) {
        return chat.stream().map(packet -> ((net.minecraft.network.protocol.game.ClientboundSystemChatPacket) packet).content().getContents())
                .filter(contents -> contents instanceof net.minecraft.network.chat.contents.TranslatableContents text && text.getKey().startsWith(CrewAway.TOLD)
                        && (vessel == null || java.util.Arrays.stream(text.getArgs()).anyMatch(arg -> String.valueOf(arg).contains(vessel))))
                .count();
    }

    private static BlackHoles.Hole hole(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlackHoles.Hole hole = BlackHoles.nearest(space, new Vec3(com.voidreclaimer.Config.SPAWN_X.get() + 0.5, com.voidreclaimer.Config.SPAWN_Y.get(),
                com.voidreclaimer.Config.SPAWN_Z.get() + 0.5), 3);
        helper.assertTrue(hole != null, "no black hole within three regions of spawn");
        return hole;
    }

    private static Vec3 middle(ServerSubLevel ship) {
        var at = ship.logicalPose().position();
        return new Vec3(at.x(), at.y(), at.z());
    }

    /** A line as a black hole leaves it: lost, at a place far from here. */
    private static CrewAway.Aboard lostLine(ServerLevel space, UUID vessel) {
        return new CrewAway.Aboard(space.dimension(), vessel, Optional.empty(), 0,
                Optional.of(new CrewAway.Lost(new Vec3(0, 0, 0), ResourceLocation.withDefaultNamespace("test"), 10, 20, 0)));
    }

    /** A survival body held in {@code ship}'s frame, standing on its deck beside {@code at}. */
    private static ServerPlayer heldAboard(GameTestHelper helper, ServerLevel space, ServerSubLevel ship, BlockPos at) {
        Vec3 standing = Vec3.atBottomCenterOf(at.above().west());
        ServerPlayer held = noted(TestPlayers.survivalInDeepSpace(helper, standing.x, standing.y, standing.z));
        Holds.hold(held, ship, Direction.UP, HeldDecks.PULL);
        helper.assertTrue(BlackHoleShips.vesselOf(held) == ship, "the held body is not aboard before the logout");
        return held;
    }

    public static void farFromBlackHoles(GameTestHelper helper, ServerLevel space, BlockPos at) {
        BlackHoles.Hole hole = BlackHoles.nearest(space, Vec3.atCenterOf(at), 1);
        helper.assertTrue(hole == null || hole.centre().distanceTo(Vec3.atCenterOf(at)) > hole.reach() + 64,
                "a black hole is too near the test's spot " + at + ": " + hole);
    }

    private static void forget(MinecraftServer server, UUID... players) {
        for (UUID player : players) {
            if (player != null) {
                CrewAway.take(server, player);
            }
        }
    }

    private static void removeShip(ServerLevel space, ServerSubLevel ship) {
        if (!ship.isRemoved()) {
            SubLevelContainer.getContainer(space).removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
        }
    }

    /** A 3 x 3 iron deck centred on {@code pos}. */
    public static void platform(ServerLevel space, BlockPos pos) {
        for (BlockPos at : BlockPos.betweenClosed(pos.offset(-1, -1, -1), pos.offset(1, 1, 1))) {
            space.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
        }
        for (BlockPos at : BlockPos.betweenClosed(pos.offset(-1, 0, -1), pos.offset(1, 0, 1))) {
            space.setBlock(at, Blocks.IRON_BLOCK.defaultBlockState(), 2);
        }
    }

    /** The blocks joined to {@code pos}, made a still ship named {@code name}. */
    public static ServerSubLevel assemble(GameTestHelper helper, ServerLevel space, BlockPos pos, String name) {
        var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(pos, space, 100, null);
        ServerSubLevel ship = SubLevelAssemblyHelper.assembleBlocks(space, pos, gathered.blocks(), gathered.boundingBox());
        helper.assertTrue(ship != null, "the vessel at " + pos + " was not made");
        SHIPS.put(ship, space);
        ship.setName(name);
        return ship;
    }
}
