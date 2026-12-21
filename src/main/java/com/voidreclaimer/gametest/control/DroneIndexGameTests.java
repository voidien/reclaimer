package com.voidreclaimer.gametest.control;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.RestartTests;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.helper.DroneIndex;
import com.voidreclaimer.helper.HelperDrone;
import com.voidreclaimer.helper.HelperLinks;
import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.link.Links;
import com.voidreclaimer.link.ShellReach;
import com.voidreclaimer.registry.ModAttachments;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The world's index of helper drones (Control Panel plan PR 58, {@code helper/DroneIndex}): owner, dimension, links and last place. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DroneIndexGameTests {
    private DroneIndexGameTests() {}

    private static Optional<DroneIndex.Row> row(MinecraftServer server, UUID drone) {
        return DroneIndex.of(server).row(drone);
    }

    private static void done(GameTestHelper helper, List<ServerPlayer> players) {
        players.forEach(player -> {
            player.setData(ModAttachments.LINK, LinkState.NONE);
            player.getInventory().clearContent();
            TestPlayers.remove(player);
        });
        helper.succeed();
    }

    /** A drone set down is indexed with its owner, its dimension, its links and its place; a new job writes its new links at once. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aSpawnedDroneIsIndexedAndANewJobWritesItsLinks(GameTestHelper helper) {
        BlockPos origin = new BlockPos(451_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, origin, 1, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            UUID owner = new UUID(0x1D3L, 1L);
            Vec3 at = Vec3.atCenterOf(origin).add(1.0, 0.0, 1.0);
            HelperDrone drone = HelperDrone.spawn(space, at, HelperLinks.EMPTY, owner);
            DroneIndex.Row row = row(space.getServer(), drone.getUUID()).orElse(null);
            helper.assertTrue(row != null, "a drone set down is not in the index");
            helper.assertTrue(row.owner().equals(Optional.of(owner)), "the index has the drone's owner as " + row.owner());
            helper.assertTrue(row.dimension().equals(space.dimension()), "the index has the drone in " + row.dimension().location());
            helper.assertTrue(row.place().distanceTo(at) < 1.0e-6, "the index has the drone at " + row.place() + ", not " + at);
            helper.assertTrue(row.links().equals(HelperLinks.EMPTY), "the index has links the drone has not: " + row.links());
            HelperLinks job = HelperLinks.EMPTY.withDestination(origin.east(3));
            drone.assign(job);
            HelperLinks indexed = row(space.getServer(), drone.getUUID()).orElseThrow().links();
            helper.assertTrue(indexed.equals(job.madeIn(space.dimension())), "a new job's links are not in the index: " + indexed);
            HelperDrone nobodys = HelperDrone.spawn(space, at.add(-2.0, 0.0, 0.0), HelperLinks.EMPTY, null);
            helper.assertTrue(row(space.getServer(), nobodys.getUUID()).filter(found -> found.owner().isEmpty()).isPresent(),
                    "a drone with no owner is not in the index as no one's");
            drone.discard();
            nobodys.discard();
            helper.succeed();
        });
    }

    /** A LAN guest's drone is indexed under the guest, not the host, and stays there with its links once the guest has left. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aGuestsDroneIsIndexedUnderTheGuest(GameTestHelper helper) {
        BlockPos origin = new BlockPos(506_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, origin, 1, () -> {
            ServerPlayer host = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            ServerPlayer guest = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 2.5, origin.getY(), origin.getZ() + 0.5);
            ServerLevel space = guest.serverLevel();
            MinecraftServer server = space.getServer();
            HelperLinks job = HelperLinks.EMPTY.withDestination(origin.east(4)).madeIn(space.dimension());
            HelperDrone drone = HelperDrone.spawn(space, guest.position().add(0.0, 0.0, 3.0), job, guest.getUUID());
            UUID id = drone.getUUID();
            helper.assertTrue(DroneIndex.of(server).ownedBy(guest.getUUID()).stream().anyMatch(found -> found.drone().equals(id)),
                    "the guest's drone is not indexed under the guest");
            helper.assertTrue(DroneIndex.of(server).ownedBy(host.getUUID()).stream().noneMatch(found -> found.drone().equals(id)),
                    "the guest's drone is indexed under the host");
            guest.setData(ModAttachments.LINK, LinkState.NONE);
            TestPlayers.remove(guest);
            helper.assertTrue(row(server, id).filter(found -> found.links().equals(job)).isPresent(), "the guest's drone left the index, or its links, with the guest");
            drone.discard();
            done(helper, List.of(host));
        });
    }

    /**
     * A drone ends for good when it is picked up, knocked down to its item or killed, and each takes its row off. Any other removal keeps
     * the row (a takeover, an old copy going), and an unload writes the drone's exact last place, though it has not left its chunk.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aDroneLeavesTheIndexOnlyWhenItEndsForGood(GameTestHelper helper) {
        BlockPos origin = new BlockPos(460_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, origin, 1, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            ServerLevel space = player.serverLevel();
            MinecraftServer server = space.getServer();
            Vec3 at = player.position().add(0.0, 0.0, 3.0);
            HelperDrone picked = HelperDrone.spawn(space, at, HelperLinks.EMPTY, player.getUUID());
            HelperDrone knocked = HelperDrone.spawn(space, at.add(2.0, 0.0, 0.0), HelperLinks.EMPTY, player.getUUID());
            HelperDrone killed = HelperDrone.spawn(space, at.add(-2.0, 0.0, 0.0), HelperLinks.EMPTY, player.getUUID());
            HelperDrone discarded = HelperDrone.spawn(space, at.add(0.0, 2.0, 0.0), HelperLinks.EMPTY, player.getUUID());
            HelperDrone unloaded = HelperDrone.spawn(space, at.add(0.0, -2.0, 0.0), HelperLinks.EMPTY, player.getUUID());
            player.setShiftKeyDown(true);
            picked.interact(player, InteractionHand.MAIN_HAND);
            player.setShiftKeyDown(false);
            helper.assertTrue(picked.isRemoved(), "the drone was not picked up");
            helper.assertTrue(row(server, picked.getUUID()).isEmpty(), "a drone picked up stayed in the index");
            knocked.hurt(player.damageSources().playerAttack(player), 1f);
            helper.assertTrue(knocked.isRemoved(), "the drone was not knocked down");
            helper.assertTrue(row(server, knocked.getUUID()).isEmpty(), "a drone knocked down stayed in the index");
            killed.kill();
            helper.assertTrue(row(server, killed.getUUID()).isEmpty(), "a drone killed stayed in the index");
            discarded.discard();
            helper.assertTrue(row(server, discarded.getUUID()).isPresent(), "a drone discarded (a takeover, an old copy going) left the index");
            Vec3 last = unloaded.position().add(1.5, 0.0, 0.0);
            helper.assertTrue(new ChunkPos(BlockPos.containing(last)).equals(unloaded.chunkPosition()), "the test's move leaves the chunk");
            unloaded.setPos(last);
            unloaded.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
            DroneIndex.Row row = row(server, unloaded.getUUID()).orElse(null);
            helper.assertTrue(row != null, "a drone whose chunk unloaded left the index");
            helper.assertTrue(row.place().distanceTo(last) < 1.0e-6, "the index has the unloaded drone at " + row.place() + ", not where it unloaded, " + last);
            space.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new AABB(origin).inflate(8.0)).forEach(Entity::discard);
            done(helper, List.of(player));
        });
    }

    /**
     * A drone taken over keeps its row while flown; its body lost, the drone ends for good (its wreck holds it as an item, and no entity
     * with its id comes back), so the wake takes its row off.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aFlownDroneWhoseBodyIsLostLeavesTheIndex(GameTestHelper helper) {
        BlockPos origin = new BlockPos(509_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, origin, 1, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            player.setData(ModAttachments.LINK, LinkState.NONE);
            ServerLevel space = player.serverLevel();
            MinecraftServer server = space.getServer();
            HelperDrone drone = HelperDrone.spawn(space, player.position().add(0.0, 0.0, 4.0), HelperLinks.EMPTY, player.getUUID());
            UUID id = drone.getUUID();
            AtomicReference<Links.Result> result = new AtomicReference<>();
            ShellReach.request(player, id, 100, result::set);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(result.get() != null, "the takeover has not ended"))
                    .thenExecute(() -> {
                        helper.assertTrue(result.get() == Links.Result.LINKED, "the takeover ended " + result.get());
                        helper.assertTrue(row(server, id).isPresent(), "a drone taken over left the index while flown");
                        player.hurt(space.damageSources().genericKill(), Float.MAX_VALUE);
                    })
                    .thenWaitUntil(() -> helper.assertFalse(Links.state(player).linked(), "still in the drone body"))
                    .thenExecute(() -> {
                        helper.assertTrue(row(server, id).isEmpty(), "a flown drone whose body was lost stayed in the index: " + row(server, id));
                        space.getEntitiesOfClass(Entity.class, new AABB(origin).inflate(32.0), entity -> !(entity instanceof ServerPlayer)).forEach(Entity::discard);
                        done(helper, List.of(player));
                    });
        });
    }

    /**
     * A row with no drone behind it (a crash leaves one, {@code drone-index-2}) goes once its chunk is loaded and two looks in a row find
     * nothing there. These rows stay: a drone that is there, one whose last place is in a chunk that is not loaded, and one whose owner is
     * away, who may be flying it.
     */
    @GameTest(template = "empty", timeoutTicks = 800)
    public static void aGhostRowLeavesTheIndexAndNoOtherDoes(GameTestHelper helper) {
        BlockPos origin = new BlockPos(1_593_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, origin, 1, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            MinecraftServer server = space.getServer();
            Vec3 at = Vec3.atCenterOf(origin);
            HelperDrone ghost = HelperDrone.spawn(space, at, HelperLinks.EMPTY, null);
            HelperDrone[] there = new HelperDrone[1];
            boolean[] lost = new boolean[1];
            HelperDrone awayOwners = HelperDrone.spawn(space, at.add(-2.0, 0.0, 0.0), HelperLinks.EMPTY, new UUID(0x1D3L, 2L));
            HelperDrone unloaded = HelperDrone.spawn(space, at.add(0.0, 2.0, 0.0), HelperLinks.EMPTY, null);
            Vec3 far = at.add(0.0, 0.0, 4_000.0);
            helper.assertFalse(space.isLoaded(BlockPos.containing(far)), "the far place is loaded, so this proves nothing");
            unloaded.setPos(far);
            // A plain discard keeps the row, as a crash does.
            ghost.discard();
            awayOwners.discard();
            helper.assertTrue(row(server, ghost.getUUID()).isPresent(), "the ghost has no row to start with");
            helper.assertTrue(row(server, unloaded.getUUID()).filter(row -> row.place().distanceTo(far) < 1.0e-6).isPresent(),
                    "the drone gone far has its row at " + row(server, unloaded.getUUID()));
            helper.startSequence()
                    // A drone writes a missing row again every 20 ticks from its first. Half a second off the index's looks (a multiple of 20),
                    // so a row taken off it stays missing for some ticks and is seen.
                    .thenWaitUntil(() -> helper.assertTrue(server.getTickCount() % 20 == 10, "not the tick to release the drone on"))
                    .thenExecute(() -> there[0] = HelperDrone.spawn(space, at.add(2.0, 0.0, 0.0), HelperLinks.EMPTY, null))
                    .thenWaitUntil(() -> helper.assertTrue(row(server, ghost.getUUID()).isEmpty(), "the ghost's row is still in the index"))
                    .thenExecuteFor(250, () -> lost[0] |= row(server, there[0].getUUID()).isEmpty())
                    .thenExecute(() -> {
                        boolean farKept = row(server, unloaded.getUUID()).isPresent();
                        boolean awayKept = row(server, awayOwners.getUUID()).isPresent();
                        there[0].discard();
                        for (HelperDrone drone : List.of(there[0], unloaded, awayOwners)) {
                            DroneIndex.forget(server, drone.getUUID(), Long.MAX_VALUE);
                        }
                        helper.assertFalse(lost[0], "a drone that is there lost its row");
                        helper.assertTrue(farKept, "a drone in a chunk that is not loaded lost its row");
                        helper.assertTrue(awayKept, "a drone whose owner is away lost its row");
                    })
                    .thenSucceed();
        });
    }

    /** A drone its owner flies is no entity in any level, but it has not ended: its row outlasts the looks for ghosts. */
    @GameTest(template = "empty", timeoutTicks = 800)
    public static void aFlownDroneKeepsItsRowWhileItIsFlown(GameTestHelper helper) {
        BlockPos origin = new BlockPos(1_594_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, origin, 1, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            player.setData(ModAttachments.LINK, LinkState.NONE);
            ServerLevel space = player.serverLevel();
            MinecraftServer server = space.getServer();
            HelperDrone drone = HelperDrone.spawn(space, player.position().add(0.0, 0.0, 4.0), HelperLinks.EMPTY, player.getUUID());
            UUID id = drone.getUUID();
            AtomicReference<Links.Result> result = new AtomicReference<>();
            ShellReach.request(player, id, 100, result::set);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(result.get() != null, "the takeover has not ended"))
                    .thenExecute(() -> {
                        helper.assertTrue(result.get() == Links.Result.LINKED, "the takeover ended " + result.get());
                        helper.assertTrue(space.getEntity(id) == null, "the drone flown is still an entity, so this proves nothing");
                    })
                    .thenIdle(250)
                    .thenExecute(() -> {
                        boolean flown = Links.state(player).linked();
                        boolean kept = row(server, id).isPresent();
                        DroneIndex.forget(server, id, Long.MAX_VALUE);
                        space.getEntitiesOfClass(Entity.class, new AABB(origin).inflate(32.0), entity -> !(entity instanceof ServerPlayer)).forEach(Entity::discard);
                        helper.assertTrue(flown, "the link ended before the looks, so this proves nothing");
                        helper.assertTrue(kept, "a drone lost its row while its owner flew it");
                        done(helper, List.of(player));
                    });
        });
    }

    private static final UUID RESTART_OWNER = new UUID(0x1D3L, 0xD20EL);
    private static final BlockPos RESTART_SPOT = new BlockPos(507_000, 80, 0);
    /** Where the drone is when its chunk unloads: in its spawn chunk, so only the unload's write has it there, not the once-a-second look. */
    private static final Vec3 RESTART_LAST = Vec3.atCenterOf(RESTART_SPOT).add(2.5, 0.0, 1.0);

    private static HelperLinks restartJob(ServerLevel space) {
        return HelperLinks.EMPTY.withDestination(RESTART_SPOT.east(5)).madeIn(space.dimension());
    }

    /**
     * A drone with an owner who is not on, given a job, its chunk then unloaded for real; the index is saved and on the disk
     * ({@link RestartTests#saveLevelData}), then a crash.
     */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aDroneIndexRowOutlivesACrashBeforeRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, RESTART_SPOT, 1, () -> {
            HelperDrone drone = HelperDrone.spawn(space, Vec3.atCenterOf(RESTART_SPOT), HelperLinks.EMPTY, RESTART_OWNER);
            drone.assign(restartJob(space));
            drone.setPos(RESTART_LAST);
            UUID id = drone.getUUID();
            ChunkPos chunk = new ChunkPos(RESTART_SPOT);
            for (long forced : space.getForcedChunks().toLongArray()) {
                ChunkPos at = new ChunkPos(forced);
                if (at.getChessboardDistance(chunk) <= 2) {
                    space.setChunkForced(at.x, at.z, false);
                }
            }
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(space.getEntity(id) == null && !space.areEntitiesLoaded(chunk.toLong()), "the drone's chunk has not unloaded"))
                    .thenExecute(() -> {
                        DroneIndex.Row row = row(space.getServer(), id).orElse(null);
                        helper.assertTrue(row != null && row.place().distanceTo(RESTART_LAST) < 1.0e-6, "the unload did not write the drone's last place: " + row);
                        RestartTests.saveLevelData(space.getServer().overworld());
                        RestartTests.crash();
                    })
                    .thenSucceed();
        });
    }

    /** After the crash the index still has the drone, with its owner, its dimension, its links and where its chunk unloaded. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aDroneIndexRowOutlivesACrashAfterRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        List<DroneIndex.Row> rows = DroneIndex.of(space.getServer()).ownedBy(RESTART_OWNER);
        helper.assertTrue(rows.size() == 1, "the index came back with " + rows.size() + " rows of the owner's, not 1: " + rows);
        DroneIndex.Row row = rows.get(0);
        helper.assertTrue(row.dimension().equals(space.dimension()), "the row came back in " + row.dimension().location());
        helper.assertTrue(row.links().equals(restartJob(space)), "the row came back with links " + row.links());
        helper.assertTrue(row.place().distanceTo(RESTART_LAST) < 1.0e-6, "the row came back at " + row.place() + ", not " + RESTART_LAST);
        helper.succeed();
    }
}
