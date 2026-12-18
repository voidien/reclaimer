package com.voidreclaimer.gametest.control;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.blackhole.BlackHoleShips;
import com.voidreclaimer.blackhole.BlackHoles;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.core.BackupCoreBlockEntity;
import com.voidreclaimer.core.BackupCoreList;
import com.voidreclaimer.core.BackupCores;
import com.voidreclaimer.gametest.RestartTests;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.held.AnchorHoldGameTests;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.HostRole;
import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.link.Links;
import com.voidreclaimer.link.SeatsAway;
import com.voidreclaimer.link.UplinkSeatBlockEntity;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.space.SpawnHandler;
import com.voidreclaimer.station.AnchorHold;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A wake never puts the main body where a black hole takes it (`wake-clear-of-holes`, after the review of L123): the link's start (which
 * a seat aboard a ship keeps current, so it can lie where the edge took that ship), a listed Backup Core and the spawn are passed over
 * inside any black hole's edge, and the start inside its reach too once what held the body there is gone: no seat, or a seat lost (broken,
 * or aboard a vessel the edge took), or once a vessel no Station Anchor holds is under it. A seat that still stands in the reach, on blocks
 * of the world or on a station its Anchor holds (a station worked beside a black hole), keeps the body where it was parked. The edge is read
 * at the body's middle as well as its feet. The loss of a seat to the edge is on disk as it is made (a restart pair). The black hole is the
 * one nearest spawn, as the edge's tests use; the pull's batch, so the mass test never changes its edge.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WakeClearOfBlackHolesGameTests {
    private static final String BATCH = "black_hole_pull";

    private WakeClearOfBlackHolesGameTests() {}

    private static BlackHoles.Hole hole(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlackHoles.Hole hole = BlackHoles.nearest(space, new Vec3(Config.SPAWN_X.get() + 0.5, Config.SPAWN_Y.get(), Config.SPAWN_Z.get() + 0.5), 3);
        helper.assertTrue(hole != null, "no black hole within three regions of spawn");
        return hole;
    }

    /** A player at {@code origin} linked, with no seat, to a Drone shell beside them, with a Mech main body. */
    private static void linked(GameTestHelper helper, BlockPos origin, Body test) {
        TestAreas.inEntityTickingArea(helper, origin, 1, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            ServerLevel level = player.serverLevel();
            BodyHost shell = BodyHost.spawn(level, player.position().add(0.0, 0.0, 4.0), HostRole.SHELL, Bodies.preset(BuiltinBodies.DRONE), player.getUUID());
            Bodies.store(player, Bodies.preset(BuiltinBodies.MECH));
            helper.assertTrue(Links.link(player, shell) == Links.Result.LINKED, "no link");
            test.run(player, level, shell.getUUID());
        });
    }

    @FunctionalInterface
    private interface Body {
        void run(ServerPlayer player, ServerLevel level, UUID shell);
    }

    /** The player's link, its start moved to {@code from}, from the seat {@code seat} (none when null) lost at {@code seatEnd} (0: it stands). */
    private static void startAt(ServerPlayer player, LinkState.Place from, UUID seat, long seatEnd) {
        startAt(player, from, seat, seatEnd, Optional.empty());
    }

    /** {@link #startAt(ServerPlayer, LinkState.Place, UUID, long)}, the body left aboard a vessel as {@code aboard} says. */
    private static void startAt(ServerPlayer player, LinkState.Place from, UUID seat, long seatEnd, Optional<LinkState.Aboard> aboard) {
        LinkState.Link link = Links.state(player).link().orElseThrow();
        player.setData(ModAttachments.LINK, Links.state(player).withLink(new LinkState.Link(link.shell(), link.epoch(), link.home(), from,
                Optional.ofNullable(seat), link.since(), link.shielded(), seatEnd, link.drone(), aboard)));
    }

    /**
     * Wakes {@code player} and checks the main body stands at {@code expected} and is still there, alive and unlinked, after a few of its own
     * ticks and a few whole server ticks (the edge takes a body in the player's tick; a death's moves run at the end of the server's).
     */
    private static void wakesAt(GameTestHelper helper, ServerPlayer player, UUID shell, Vec3 expected, String where, BlackHoles.Hole hole, Runnable tidy) {
        wakesAt(helper, player, shell, expected, where, hole, () -> {}, tidy);
    }

    /** {@link #wakesAt(GameTestHelper, ServerPlayer, UUID, Vec3, String, BlackHoles.Hole, Runnable)}, with {@code checks} made with the others. */
    private static void wakesAt(GameTestHelper helper, ServerPlayer player, UUID shell, Vec3 expected, String where, BlackHoles.Hole hole, Runnable checks,
            Runnable tidy) {
        helper.assertTrue(Links.wake(player) == Links.Result.WOKEN, "no wake");
        Vec3 woke = player.position();
        player.hasChangedDimension();
        player.invulnerableTime = 0;
        for (int i = 0; i < 3; i++) {
            player.doTick();
        }
        helper.startSequence()
                .thenIdle(5)
                .thenExecute(() -> {
                    try {
                        helper.assertTrue(player.isAlive() && !player.isDeadOrDying(), "the main body was taken where it woke: health " + player.getHealth()
                                + ", last damage " + (player.getLastDamageSource() == null ? "none" : player.getLastDamageSource().getMsgId()));
                        helper.assertTrue(woke.distanceTo(expected) < 0.5, "the main body woke at " + woke + ", " + woke.distanceTo(hole.centre())
                                + " blocks from the black hole (edge " + hole.edge() + ", reach " + hole.reach() + "), not " + where + " " + expected);
                        helper.assertFalse(Links.state(player).linked(), "the player is still linked");
                        checks.run();
                    } finally {
                        Entity left = player.serverLevel().getEntity(shell);
                        if (left != null) {
                            left.discard();
                        }
                        tidy.run();
                        player.setData(ModAttachments.LINK, LinkState.NONE);
                        TestPlayers.remove(player);
                    }
                    helper.succeed();
                });
    }

    /**
     * The bug: the link's start lies inside a black hole's edge (a seat aboard a ship the edge took left it there), from a seat that still
     * says it stands, and so does the one Backup Core listed. A plain wake, with the main body readable, went to the start, and the edge took the main body at its first tick:
     * gone for good. It wakes at the spawn now, the first place clear of the edge.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = BATCH)
    public static void aWakeWhoseStartAndCoreLieInsideABlackHolesEdgeWakesAtTheSpawn(GameTestHelper helper) {
        BlackHoles.Hole hole = hole(helper);
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos coreAt = BlockPos.containing(hole.centre().add(-hole.edge() * 0.5, 0.0, -hole.edge() * 0.5));
        TestAreas.inEntityTickingArea(helper, space, coreAt, 1, () -> linked(helper, new BlockPos(746_000, 80, 0), (player, level, shell) -> {
            space.setBlock(coreAt, ModBlocks.BACKUP_CORE.get().defaultBlockState(), 3);
            BackupCoreBlockEntity core = (BackupCoreBlockEntity) space.getBlockEntity(coreAt);
            CompoundTag tag = core.saveWithoutMetadata(space.registryAccess());
            tag.putUUID("owner", player.getUUID());
            tag.putString("name", "Inside the edge");
            core.loadWithComponents(tag, space.registryAccess());
            player.setData(ModAttachments.BACKUP_CORES, BackupCores.list(player).with(new BackupCoreList.Entry(GlobalPos.of(space.dimension(), coreAt),
                    core.name(), core.charges(), Optional.of(core.id()))));
            helper.assertTrue(!BackupCores.wakePlaces(player).isEmpty(), "the core inside the edge is not a place a wake could go");
            // From a seat that still says it stands: the edge's own rule, not the seat's, keeps the body out (a seat aboard a vessel the
            // edge took said so until now; a black hole that grows can reach over one too).
            startAt(player, new LinkState.Place(space.dimension(), hole.centre().add(0.0, 0.0, hole.edge() * 0.5), 0f, 0f), UUID.randomUUID(), 0L);
            wakesAt(helper, player, shell, SpawnHandler.spawnPosition(), "the spawn", hole, () -> space.setBlock(coreAt, Blocks.AIR.defaultBlockState(), 3));
        }));
    }

    /** A start inside the reach, outside the edge, from a seat since lost: nothing holds the body there now, so it wakes clear of the reach. */
    @GameTest(template = "empty", timeoutTicks = 300, batch = BATCH)
    public static void aWakeFromALostSeatInABlackHolesReachWakesClearOfIt(GameTestHelper helper) {
        BlackHoles.Hole hole = hole(helper);
        linked(helper, new BlockPos(747_000, 80, 0), (player, level, shell) -> {
            Vec3 inReach = hole.centre().add(-(hole.edge() + hole.reach()) * 0.5, 0.0, 0.0);
            startAt(player, new LinkState.Place(level.dimension(), inReach, 0f, 0f), UUID.randomUUID(), 1L);
            wakesAt(helper, player, shell, SpawnHandler.spawnPosition(), "the spawn", hole, () -> {});
        });
    }

    /** A start inside the reach from no seat at all (a link made by command): nothing holds the body there, so it wakes clear of the reach. */
    @GameTest(template = "empty", timeoutTicks = 300, batch = BATCH)
    public static void aWakeFromNoSeatInABlackHolesReachWakesClearOfIt(GameTestHelper helper) {
        BlackHoles.Hole hole = hole(helper);
        linked(helper, new BlockPos(748_000, 80, 0), (player, level, shell) -> {
            Vec3 inReach = hole.centre().add(0.0, 0.0, -(hole.edge() + hole.reach()) * 0.5);
            startAt(player, new LinkState.Place(level.dimension(), inReach, 0f, 0f), null, 0L);
            wakesAt(helper, player, shell, SpawnHandler.spawnPosition(), "the spawn", hole, () -> {});
        });
    }

    /**
     * A start inside the reach from a seat that still stands (a station worked beside a black hole): the player parked the body there and
     * what holds it is still there, so it wakes where it was left, as before.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = BATCH)
    public static void aWakeFromAStandingSeatInABlackHolesReachWakesAtTheSeat(GameTestHelper helper) {
        BlackHoles.Hole hole = hole(helper);
        linked(helper, new BlockPos(751_000, 80, 0), (player, level, shell) -> {
            Vec3 inReach = hole.centre().add(new Vec3(1.0, 0.0, -1.0).normalize().scale((hole.edge() + hole.reach()) * 0.5));
            startAt(player, new LinkState.Place(level.dimension(), inReach, 0f, 0f), UUID.randomUUID(), 0L);
            wakesAt(helper, player, shell, inReach, "the seat's place", hole, () -> {});
        });
    }

    /**
     * A start just outside the edge, straight under the black hole, from a seat that still stands (on blocks of the world, as a black hole
     * that grows can come over one): the main body's feet are outside the edge, but its middle, which the edge reads, is inside. It wakes
     * at the spawn, not where the edge takes it at its first tick.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = BATCH)
    public static void aWakeWhoseMiddleWouldBeInsideTheEdgeWakesClear(GameTestHelper helper) {
        BlackHoles.Hole hole = hole(helper);
        linked(helper, new BlockPos(754_000, 80, 0), (player, level, shell) -> {
            Vec3 under = hole.centre().add(0.0, -(hole.edge() + 0.5), 0.0);
            startAt(player, new LinkState.Place(level.dimension(), under, 0f, 0f), UUID.randomUUID(), 0L);
            wakesAt(helper, player, shell, SpawnHandler.spawnPosition(), "the spawn", hole, () -> {});
        });
    }

    /**
     * A real Uplink Seat aboard a vessel in the reach that no Station Anchor holds, the player linked from it: the seat still stands, but
     * the vessel falls through the pull and can cross the edge a tick after the wake with the body standing on it. The wake goes clear.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = BATCH)
    public static void aWakeFromAStandingSeatAboardAVesselNoAnchorHoldsWakesClear(GameTestHelper helper) {
        aboardVessel(helper, new BlockPos(755_000, 80, 0), 11.0, false, false, 0.0);
    }

    /**
     * A body left through its own Uplink aboard a vessel in the reach that no Anchor holds, the vessel since moved off the spot where the
     * body was left (its start no longer follows it inside the pull): nothing at the start says so, the vessel it was left aboard does.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = BATCH)
    public static void aWakeFromABodyLeftAboardAVesselNoAnchorHoldsWakesClear(GameTestHelper helper) {
        aboardVessel(helper, new BlockPos(756_000, 80, 0), 13.0, true, false, 12.0);
    }

    /**
     * A start on a station in the reach that its charged Station Anchor holds, every stop paid in full, from a seat that still stands:
     * the player parked the body there and the Anchor holds it, so it wakes where it was left, as before.
     */
    @GameTest(template = "empty", timeoutTicks = 500, batch = BATCH)
    public static void aWakeFromAStandingSeatOnAHeldStationInTheReachWakesAtTheSeat(GameTestHelper helper) {
        BlackHoles.Hole hole = hole(helper);
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos at = BlockPos.containing(hole.centre().add(new Vec3(-1.0, 0.0, 1.0).normalize().scale(15.0 * hole.edge())).add(0.0, 48.0, 0.0));
        AnchorHoldGameTests.withAnchoredDeck(helper, at, (deck, anchor) -> {
            anchor.energy().receiveEnergy(anchor.energyCapacity(), false);
            helper.runAfterDelay(25, () -> linked(helper, new BlockPos(757_000, 80, 0), (player, level, shell) -> {
                boolean held = AnchorHold.holdsNow(space, deck.ship()) && AnchorHold.paidInFull(space, deck.ship());
                if (!held) {
                    deck.remove(space);
                    Entity left = level.getEntity(shell);
                    if (left != null) {
                        left.discard();
                    }
                    player.setData(ModAttachments.LINK, LinkState.NONE);
                    TestPlayers.remove(player);
                    helper.fail("the charged Anchor does not hold its station in the reach: holds " + AnchorHold.holdsNow(space, deck.ship())
                            + ", paid in full " + AnchorHold.paidInFull(space, deck.ship()) + ", stored " + anchor.storedEnergy());
                    return;
                }
                Vec3 onDeck = deck.world(deck.local(1.0, 0.0, 0.0));
                startAt(player, new LinkState.Place(space.dimension(), onDeck, 0f, 0f), UUID.randomUUID(), 0L);
                wakesAt(helper, player, shell, onDeck, "the seat's place on the held station", hole, () -> deck.remove(space));
            }));
        });
    }

    /**
     * The whole path: an Uplink Seat aboard a vessel in a black hole's reach, the player linked from it to a shell far off. The edge takes
     * the vessel (as a live crossing does, by {@code takeNow}, in the tick it is made, so the pull plays no part), and the seat is lost with
     * it, which Sable's removal alone never says: the wake goes clear of the reach, not to the seat's last place beside the edge.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = BATCH)
    public static void aSeatAboardAVesselTheEdgeTookIsLostAndTheWakeGoesClear(GameTestHelper helper) {
        vesselTaken(helper, new BlockPos(752_000, 80, 0), 7.0, false);
    }

    /** The same for a body left aboard a parked vessel through its own Uplink (its link rides the vessel): the vessel gone holds it no longer. */
    @GameTest(template = "empty", timeoutTicks = 300, batch = BATCH)
    public static void aBodyLeftAboardAVesselTheEdgeTookIsLostAndTheWakeGoesClear(GameTestHelper helper) {
        vesselTaken(helper, new BlockPos(753_000, 80, 0), 9.0, true);
    }

    /**
     * A 3 x 3 iron deck {@code edges} edge radii out from the black hole on the -x +z diagonal, 48 blocks over its plane (no other vessel of
     * the batch is there), with an Uplink Seat the player is linked from, or ({@code ownUplink}) the player's body left on it through its own
     * Uplink; the edge takes the vessel, then the player wakes.
     */
    private static void vesselTaken(GameTestHelper helper, BlockPos origin, double edges, boolean ownUplink) {
        aboardVessel(helper, origin, edges, ownUplink, true, 0.0);
    }

    /**
     * {@link #vesselTaken}, or with {@code taken} false the vessel left standing, unheld, and the wake made while it stands (then removed);
     * the link's start {@code off} blocks along z from the spot where the body was left aboard (the vessel moved off it).
     */
    private static void aboardVessel(GameTestHelper helper, BlockPos origin, double edges, boolean ownUplink, boolean taken, double off) {
        BlackHoles.Hole hole = hole(helper);
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos at = BlockPos.containing(hole.centre().add(new Vec3(-1.0, 0.0, 1.0).normalize().scale(edges * hole.edge())).add(0.0, 48.0, 0.0));
        TestAreas.inEntityTickingArea(helper, space, at, 2, () -> linked(helper, origin, (player, level, shell) -> {
            try {
                takenThenWoken(helper, hole, space, at, origin, ownUplink, taken, off, player, shell);
            } catch (RuntimeException e) {
                // A check before the wake failed: the player and the shell go, so the next batch does not meet them.
                Entity left = level.getEntity(shell);
                if (left != null) {
                    left.discard();
                }
                player.setData(ModAttachments.LINK, LinkState.NONE);
                TestPlayers.remove(player);
                throw e;
            }
        }));
    }

    private static void takenThenWoken(GameTestHelper helper, BlackHoles.Hole hole, ServerLevel space, BlockPos at, BlockPos origin, boolean ownUplink,
            boolean taken, double off, ServerPlayer player, UUID shell) {
        ServerSubLevel ship = seatVessel(helper, space, at, origin, ownUplink, off, player);
        Vec3 left = Vec3.atBottomCenterOf(at.above());
        if (!taken) {
            try {
                helper.assertTrue(Links.state(player).link().orElseThrow().seatEnd() == 0L, "the seat aboard the standing vessel was lost");
            } catch (RuntimeException e) {
                SubLevelContainer.getContainer(space).removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
                throw e;
            }
            wakesAt(helper, player, shell, SpawnHandler.spawnPosition(), "the spawn", hole, () -> {
                if (!ship.isRemoved()) {
                    SubLevelContainer.getContainer(space).removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
                }
            });
            return;
        }
        helper.assertTrue(left.distanceTo(hole.centre()) < hole.reach() && left.distanceTo(hole.centre()) > hole.edge(),
                "the vessel is not between the edge and the end of the reach");
        try {
            helper.assertTrue(BlackHoleShips.takeNow(ship, hole), "takeNow did not take the vessel");
        } finally {
            if (!ship.isRemoved()) {
                SubLevelContainer.getContainer(space).removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
            }
        }
        helper.assertTrue(Links.state(player).link().orElseThrow().seatEnd() != 0L, "the link still says what held the body aboard the vessel the edge took stands");
        wakesAt(helper, player, shell, SpawnHandler.spawnPosition(), "the spawn", hole, () -> {});
    }

    /**
     * A 3 x 3 iron deck at {@code at} made a vessel, with an Uplink Seat the player is then linked from, or ({@code ownUplink}) the player's
     * body left on it through its own Uplink; the link's start {@code off} blocks along z from the spot left.
     */
    private static ServerSubLevel seatVessel(GameTestHelper helper, ServerLevel space, BlockPos at, BlockPos origin, boolean ownUplink, double off,
            ServerPlayer player) {
        for (BlockPos pos : BlockPos.betweenClosed(at.offset(-1, 0, -1), at.offset(1, 0, 1))) {
            space.setBlock(pos, Blocks.IRON_BLOCK.defaultBlockState(), 2);
        }
        if (!ownUplink) {
            space.setBlock(at.above(), ModBlocks.UPLINK_SEAT.get().defaultBlockState(), 3);
        }
        var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(at, space, 100, null);
        ServerSubLevel ship = SubLevelAssemblyHelper.assembleBlocks(space, at, gathered.blocks(), gathered.boundingBox());
        helper.assertTrue(ship != null, "the vessel was not made");
        ship.setName("vr_test_wake_clear_" + origin.getX());
        Vec3 left = Vec3.atBottomCenterOf(at.above());
        LinkState.Place from = new LinkState.Place(space.dimension(), left.add(0.0, 0.0, off), 0f, 0f);
        if (ownUplink) {
            Vec3 local = ship.logicalPose().transformPositionInverse(left);
            startAt(player, from, player.getUUID(), 0L, Optional.of(new LinkState.Aboard(ship.getUniqueId(), local, Optional.empty())));
        } else {
            UplinkSeatBlockEntity seat = null;
            for (BlockPos pos : Ships.blocksOf(space, ship)) {
                if (space.getBlockEntity(pos) instanceof UplinkSeatBlockEntity found) {
                    seat = found;
                }
            }
            helper.assertTrue(seat != null, "the Uplink Seat is not aboard");
            startAt(player, from, seat.id(), 0L);
            helper.assertTrue(seat.occupant().filter(player::equals).isPresent(), "the seat does not know the player linked from it");
        }
        return ship;
    }

    private static final UUID LOST_SEAT_PLAYER = UUID.nameUUIDFromBytes("vr_wake_clear_seat_crash".getBytes(java.nio.charset.StandardCharsets.UTF_8));
    private static final BlockPos LOST_SEAT_SPOT = new BlockPos(758_000, 80, 0);

    /**
     * The edge takes a vessel with an Uplink Seat the player is linked from, and the server dies at once, before any autosave: Sable may
     * have written the removal, and nothing could mark the seat lost again once the vessel is gone, so the mark is on disk as it is made.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aSeatLostToTheEdgeOutlivesACrashBeforeRestart(GameTestHelper helper) {
        BlackHoles.Hole hole = hole(helper);
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos at = BlockPos.containing(hole.centre().add(new Vec3(-1.0, 0.0, 1.0).normalize().scale(8.0 * hole.edge())).add(0.0, 48.0, 0.0));
        TestAreas.inEntityTickingArea(helper, space, at, 2, () -> TestAreas.inEntityTickingArea(helper, space, LOST_SEAT_SPOT, 1, () -> {
            ServerPlayer player = TestPlayers.joinAs(helper, LOST_SEAT_PLAYER);
            player.setData(ModAttachments.LINK, LinkState.NONE);
            player.teleportTo(space, LOST_SEAT_SPOT.getX() + 0.5, LOST_SEAT_SPOT.getY(), LOST_SEAT_SPOT.getZ() + 0.5, 0f, 0f);
            player.hasChangedDimension();
            player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
            BodyHost shell = BodyHost.spawn(space, player.position().add(0.0, 0.0, 4.0), HostRole.SHELL, Bodies.preset(BuiltinBodies.DRONE), player.getUUID());
            helper.assertTrue(Links.link(player, shell) == Links.Result.LINKED, "no link");
            ServerSubLevel ship = seatVessel(helper, space, at, LOST_SEAT_SPOT, false, 0.0, player);
            // On disk: the link from the seat, which stands.
            player.server.getPlayerList().saveAll();
            try {
                helper.assertTrue(BlackHoleShips.takeNow(ship, hole), "takeNow did not take the vessel");
            } finally {
                if (!ship.isRemoved()) {
                    SubLevelContainer.getContainer(space).removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
                }
            }
            helper.assertTrue(Links.state(player).link().orElseThrow().seatEnd() != 0L, "the link still says the seat aboard the vessel the edge took stands");
            RestartTests.crash();
        }));
    }

    /** After the crash the link read from disk says the seat is lost, so a wake goes clear of the reach. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aSeatLostToTheEdgeOutlivesACrashAfterRestart(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.joinAs(helper, LOST_SEAT_PLAYER);
        Optional<LinkState.Link> link = Links.state(player).link();
        player.setData(ModAttachments.LINK, LinkState.NONE);
        TestPlayers.remove(player);
        helper.assertTrue(link.flatMap(LinkState.Link::seat).isPresent(), "the link from the seat did not come back: " + link);
        helper.assertTrue(link.get().seatEnd() != 0L, "the link came back saying the seat aboard the vessel the edge took stands");
        helper.succeed();
    }

    /** The tests of a player away when the edge took their seat's vessel: a batch of their own, each logging its player out and back in. */
    private static final String AWAY_BATCH = "black_hole_seats_away";

    /**
     * The bug (known issue wake-clear-of-holes): a player linked from an Uplink Seat aboard a vessel in a black hole's reach logs out, and the
     * edge takes the vessel while they are away. Only an online player's link is loaded, so theirs was never marked: it came back saying the
     * seat stands, and the wake went to the seat's last place, in the pull. The logout writes the seat down ({@code SeatsAway}), the take
     * marks it lost, and the login marks the link's seat lost at the take: the wake tells the player as anyone's would, and goes clear.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = AWAY_BATCH)
    public static void aSeatAwayWhenTheEdgeTookItsVesselIsLostAtLoginAndTheWakeIsTold(GameTestHelper helper) {
        takenWhileAway(helper, new BlockPos(765_000, 80, 0), 8.0, false, "vr_test_seat_away");
    }

    /** The same for a body left aboard a parked vessel through its own Uplink, the player away when the edge took it. */
    @GameTest(template = "empty", timeoutTicks = 400, batch = AWAY_BATCH)
    public static void aBodyLeftAboardAVesselTheEdgeTookWhileAwayIsLostAtLogin(GameTestHelper helper) {
        takenWhileAway(helper, new BlockPos(766_000, 80, 0), 10.0, true, "vr_test_body_away");
    }

    /** Where this class's away tests put their vessel: {@code edges} edge radii out on the +x +z diagonal, 48 blocks over the plane. */
    private static BlockPos awayVessel(BlackHoles.Hole hole, double edges) {
        return BlockPos.containing(hole.centre().add(new Vec3(1.0, 0.0, 1.0).normalize().scale(edges * hole.edge())).add(0.0, 48.0, 0.0));
    }

    /**
     * A player {@code name} at {@code origin} linked to a Drone shell beside them from an Uplink Seat aboard a vessel {@code edges} edge radii
     * from the black hole (or with their body left on it through its own Uplink, {@code ownUplink}), logged out; it hands over the player's
     * id, the shell's and the vessel. Saved on disk as the logout leaves it.
     */
    private static ServerPlayer linkedAboard(GameTestHelper helper, ServerLevel space, BlockPos at, BlockPos origin, boolean ownUplink, UUID id,
            String name, ServerSubLevel[] ship, UUID[] shell) {
        ServerPlayer player = TestPlayers.joinAs(helper, id, name);
        player.setData(ModAttachments.LINK, LinkState.NONE);
        player.teleportTo(space, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5, 0f, 0f);
        player.hasChangedDimension();
        player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        BodyHost body = BodyHost.spawn(space, player.position().add(0.0, 0.0, 4.0), HostRole.SHELL, Bodies.preset(BuiltinBodies.DRONE), player.getUUID());
        Bodies.store(player, Bodies.preset(BuiltinBodies.MECH));
        helper.assertTrue(Links.link(player, body) == Links.Result.LINKED, "no link");
        shell[0] = body.getUUID();
        ship[0] = seatVessel(helper, space, at, origin, ownUplink, 0.0, player);
        return player;
    }

    /** Logs {@code player} out and checks the logout wrote their seat down, not lost; then the edge takes {@code ship} and marks it lost. */
    private static SeatsAway.Line loggedOutThenTaken(GameTestHelper helper, ServerLevel space, ServerPlayer player, ServerSubLevel ship, BlackHoles.Hole hole) {
        UUID id = player.getUUID();
        UUID seat = Links.state(player).link().orElseThrow().seat().orElseThrow();
        TestPlayers.remove(player);
        try {
            Optional<SeatsAway.Line> line = SeatsAway.of(space.getServer(), id);
            helper.assertTrue(line.filter(found -> found.seat().equals(seat) && !found.lost()).isPresent(),
                    "the logout did not write down the seat the player was linked from: " + line);
            helper.assertTrue(BlackHoleShips.takeNow(ship, hole), "takeNow did not take the vessel");
        } finally {
            if (!ship.isRemoved()) {
                SubLevelContainer.getContainer(space).removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
            }
        }
        Optional<SeatsAway.Line> lost = SeatsAway.of(space.getServer(), id);
        helper.assertTrue(lost.filter(SeatsAway.Line::lost).isPresent(), "the edge did not mark the seat of a player away lost: " + lost);
        return lost.get();
    }

    private static void takenWhileAway(GameTestHelper helper, BlockPos origin, double edges, boolean ownUplink, String name) {
        BlackHoles.Hole hole = hole(helper);
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos at = awayVessel(hole, edges);
        UUID id = UUID.nameUUIDFromBytes(name.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        TestAreas.inEntityTickingArea(helper, space, at, 2, () -> TestAreas.inEntityTickingArea(helper, space, origin, 1, () -> {
            ServerSubLevel[] ship = new ServerSubLevel[1];
            UUID[] shell = new UUID[1];
            ServerPlayer player = linkedAboard(helper, space, at, origin, ownUplink, id, name, ship, shell);
            Vec3 left = Vec3.atBottomCenterOf(at.above());
            helper.assertTrue(left.distanceTo(hole.centre()) < hole.reach() && left.distanceTo(hole.centre()) > hole.edge(),
                    "the vessel is not between the edge and the end of the reach");
            SeatsAway.Line line = loggedOutThenTaken(helper, space, player, ship[0], hole);
            // Long enough that a seat a ship only took along would have been found again: the wake tells a loss only that old.
            helper.runAfterDelay(50, () -> {
                ServerPlayer back = TestPlayers.joinAs(helper, id, name);
                var chat = TestPlayers.recordPackets(back, net.minecraft.network.protocol.game.ClientboundSystemChatPacket.class);
                back.hasChangedDimension();
                try {
                    long seatEnd = Links.state(back).link().orElseThrow().seatEnd();
                    helper.assertTrue(seatEnd == line.lostAt(), "the link came back with its seat lost at " + seatEnd + ", not at the take, " + line.lostAt());
                    helper.assertTrue(SeatsAway.of(space.getServer(), id).isEmpty(), "the line outlived the login: " + SeatsAway.of(space.getServer(), id));
                } catch (RuntimeException e) {
                    Entity left0 = space.getEntity(shell[0]);
                    if (left0 != null) {
                        left0.discard();
                    }
                    back.setData(ModAttachments.LINK, LinkState.NONE);
                    TestPlayers.remove(back);
                    throw e;
                }
                wakesAt(helper, back, shell[0], SpawnHandler.spawnPosition(), "the spawn", hole,
                        () -> {
                            // A body left aboard through its own Uplink had no seat: it is told its vessel was lost (wake-clear-of-holes-2).
                            String told = ownUplink ? "message.void_reclaimer.link.vessel_lost" : "message.void_reclaimer.link.seat_lost";
                            String not = ownUplink ? "message.void_reclaimer.link.seat_lost" : "message.void_reclaimer.link.vessel_lost";
                            helper.assertTrue(lines(chat, told) == 1 && lines(chat, not) == 0, "the wake told the player " + lines(chat, told) + " times "
                                    + told + " and " + lines(chat, not) + " times " + not + ", not once and never");
                        },
                        () -> {});
            });
        }));
    }

    /** How many of the recorded chat lines are the line {@code key} ({@code Links.SEAT_LOST}, {@code Links.VESSEL_LOST}). */
    private static long lines(java.util.List<net.minecraft.network.protocol.Packet<?>> chat, String key) {
        return chat.stream().map(packet -> ((net.minecraft.network.protocol.game.ClientboundSystemChatPacket) packet).content().getContents())
                .filter(contents -> contents instanceof net.minecraft.network.chat.contents.TranslatableContents text && text.getKey().equals(key))
                .count();
    }

    private static final UUID AWAY_SEAT_PLAYER = UUID.nameUUIDFromBytes("vr_wake_clear_seat_away_crash".getBytes(java.nio.charset.StandardCharsets.UTF_8));
    private static final BlockPos AWAY_SEAT_SPOT = new BlockPos(767_000, 80, 0);

    /**
     * A player linked from a seat aboard a vessel logs out, the edge takes the vessel, and the server dies at once, before any autosave: the
     * mark of the seat lost while they were away is on disk as it is made, since nothing could mark it again once the vessel is gone.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aSeatLostWhileAwayOutlivesACrashBeforeRestart(GameTestHelper helper) {
        BlackHoles.Hole hole = hole(helper);
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos at = awayVessel(hole, 8.0);
        TestAreas.inEntityTickingArea(helper, space, at, 2, () -> TestAreas.inEntityTickingArea(helper, space, AWAY_SEAT_SPOT, 1, () -> {
            ServerSubLevel[] ship = new ServerSubLevel[1];
            ServerPlayer player = linkedAboard(helper, space, at, AWAY_SEAT_SPOT, false, AWAY_SEAT_PLAYER, "vr_test_restart", ship, new UUID[1]);
            loggedOutThenTaken(helper, space, player, ship[0], hole);
            RestartTests.crash();
        }));
    }

    /** After the crash the ledger still holds the lost seat, and the login marks the link's seat lost at the take and lets the line go. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aSeatLostWhileAwayOutlivesACrashAfterRestart(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        Optional<SeatsAway.Line> line = SeatsAway.of(server, AWAY_SEAT_PLAYER);
        ServerPlayer player = TestPlayers.joinAs(helper, AWAY_SEAT_PLAYER);
        Optional<LinkState.Link> link = Links.state(player).link();
        Optional<SeatsAway.Line> after = SeatsAway.of(server, AWAY_SEAT_PLAYER);
        player.setData(ModAttachments.LINK, LinkState.NONE);
        TestPlayers.remove(player);
        helper.assertTrue(line.filter(SeatsAway.Line::lost).isPresent(), "the lost seat did not outlive the crash: " + line);
        helper.assertTrue(link.flatMap(LinkState.Link::seat).isPresent(), "the link from the seat did not come back: " + link);
        helper.assertTrue(link.get().seatEnd() == line.get().lostAt(), "the login did not mark the link's seat lost at the take: " + link.get().seatEnd());
        helper.assertTrue(after.isEmpty(), "the line outlived the login: " + after);
        helper.succeed();
    }
}
