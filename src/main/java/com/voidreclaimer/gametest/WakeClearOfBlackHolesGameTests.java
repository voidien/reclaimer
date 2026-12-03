package com.voidreclaimer.gametest;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.blackhole.BlackHoleShips;
import com.voidreclaimer.blackhole.BlackHoles;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.core.BackupCoreBlockEntity;
import com.voidreclaimer.core.BackupCoreList;
import com.voidreclaimer.core.BackupCores;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.HostRole;
import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.link.Links;
import com.voidreclaimer.link.UplinkSeatBlockEntity;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.space.SpawnHandler;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A wake never puts the main body where a black hole takes it (`wake-clear-of-holes`, after the review of L123): the link's start (which
 * a seat aboard a ship keeps current, so it can lie where the edge took that ship), a listed Backup Core and the spawn are passed over
 * inside any black hole's edge, and the start inside its reach too once what held the body there is gone: no seat, or a seat lost (broken,
 * or aboard a vessel the edge took). A seat that still stands in the reach (a station worked beside a black hole) keeps the body where it
 * was parked. The black hole is the one nearest spawn, as the edge's tests use; the pull's batch, so the mass test never changes its edge.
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
        NaniteGameTests.inEntityTickingArea(helper, origin, 1, () -> {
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
        NaniteGameTests.inEntityTickingArea(helper, space, coreAt, 1, () -> linked(helper, new BlockPos(746_000, 80, 0), (player, level, shell) -> {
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
        BlackHoles.Hole hole = hole(helper);
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos at = BlockPos.containing(hole.centre().add(new Vec3(-1.0, 0.0, 1.0).normalize().scale(edges * hole.edge())).add(0.0, 48.0, 0.0));
        NaniteGameTests.inEntityTickingArea(helper, space, at, 2, () -> linked(helper, origin, (player, level, shell) -> {
            try {
                takenThenWoken(helper, hole, space, at, origin, ownUplink, player, shell);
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
            ServerPlayer player, UUID shell) {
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
        LinkState.Place from = new LinkState.Place(space.dimension(), left, 0f, 0f);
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
}
