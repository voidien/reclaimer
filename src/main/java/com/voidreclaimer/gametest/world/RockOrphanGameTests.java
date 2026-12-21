package com.voidreclaimer.gametest.world;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.discovery.Discovery;
import com.voidreclaimer.api.discovery.DiscoveryRun;
import com.voidreclaimer.asteroid.DriftingRocks;
import com.voidreclaimer.discovery.DiscoveryClock;
import com.voidreclaimer.discovery.DiscoveryTicker;
import com.voidreclaimer.discovery.RockBodies;
import com.voidreclaimer.discovery.comet.CometDiscovery;
import com.voidreclaimer.discovery.comet.CometHead;
import com.voidreclaimer.discovery.shower.RockShowerDiscovery;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.VesselReloads;
import com.voidreclaimer.space.ModDimensions;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Vector3d;

/**
 * The rocks of an ended run that Sable had put away with their chunk (rock-orphans-saved): the run's end keeps them in the saved discovery
 * clock, and when one loads again the clock's second keeps it as a drifting rock, never removing it (n1220b-q-orphan-load-rule). Each
 * test's run is made outside the clock, as the other discovery tests' are, and its end called by hand; the keeping is the real
 * once-a-second ticker's.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RockOrphanGameTests {
    private static final ResourceLocation COMET = VoidReclaimer.id("comet");
    private static final ResourceLocation SHOWER = VoidReclaimer.id("rock_shower");
    private static final BlockPos STAYS = new BlockPos(1_571_000, 230, 0);
    private static final BlockPos SHOWER_AT = new BlockPos(1_572_000, 230, 0);
    private static final BlockPos MINED = new BlockPos(1_596_000, 230, 0);
    /** The reload test's head and player, for its batch's tidy-up after a failure or a timeout. */
    private static UUID headId;
    private static ServerPlayer farPlayer;

    static {
        // A warm run starts with no head or player of an earlier run's, as a cold server does.
        com.voidreclaimer.gametest.WarmRuns.onBegin(() -> {
            headId = null;
            farPlayer = null;
        });
    }

    private RockOrphanGameTests() {}

    private static Discovery entry(ServerLevel space, ResourceLocation id) {
        return DiscoveryTicker.registry(space).getOptional(id).orElseThrow(() -> new IllegalStateException("no built-in " + id + " entry"));
    }

    /** A comet's head of ice made still at {@code pos}, named as one, its run (outside the clock) naming it. */
    private static ServerSubLevel stillHead(ServerLevel space, BlockPos pos, DiscoveryRun run, CometDiscovery comet) {
        ServerSubLevel ship = RockBodies.form(space, pos, CometHead.blob(comet.radius(), run.seed()), offset -> Blocks.PACKED_ICE.defaultBlockState(),
                new DriftingRocks.Motion(new Vector3d(), new Vector3d()), CometDiscovery.NAME);
        if (ship != null) {
            run.state().putUUID("head", ship.getUniqueId());
        }
        return ship;
    }

    private static boolean waiting(ServerLevel space, UUID id) {
        return DiscoveryClock.of(space).orphans().stream().anyMatch(row -> row.ship().equals(id));
    }

    /**
     * A comet's head that Sable has really put away with its chunk as its run ends is kept in the clock; when its chunk loads again, with
     * the only player past the comet's {@code keep_within}, Sable loads it as a new object and the ticker keeps it, renamed a drifting rock,
     * and lets its row go. A batch of its own: a reload lets go of the forced chunks round it.
     */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "rock_orphan_stays")
    public static void anUnloadedHeadIsKeptAsADriftingRockWhenItLoads(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos pos = STAYS;
        ChunkPos chunk = new ChunkPos(pos);
        Discovery entry = entry(space, COMET);
        CometDiscovery comet = (CometDiscovery) entry.settings();
        long now = space.getGameTime();
        DiscoveryRun run = new DiscoveryRun(COMET, now, now + 20, Vec3.atCenterOf(pos), 91L + pos.getX(), new CompoundTag());
        ServerSubLevel[] head = new ServerSubLevel[1];
        headId = null;
        farPlayer = null;
        space.setChunkForced(chunk.x, chunk.z, true);
        var steps = helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(space.shouldTickBlocksAt(chunk.toLong()), "the chunk does not tick yet"))
                .thenExecute(() -> {
                    BlockPos.betweenClosed(pos.offset(-6, -6, -6), pos.offset(6, 6, 6)).forEach(at -> space.setBlock(at, Blocks.AIR.defaultBlockState(), 3));
                    head[0] = stillHead(space, pos, run, comet);
                    helper.assertTrue(head[0] != null, "no head was made");
                    headId = head[0].getUniqueId();
                });
        VesselReloads.Reload away = VesselReloads.away(helper, steps, space, () -> head[0], () -> {
            helper.assertTrue(VesselReloads.loaded(space, headId) == null, "the head is still loaded as its run ends");
            comet.end(space, run, entry);
            helper.assertTrue(waiting(space, headId), "the clock did not keep the head its run could not find");
            Vec3 middle = Vec3.atCenterOf(pos);
            farPlayer = TestPlayers.survivalInDeepSpace(helper, middle.x, middle.y, middle.z + comet.keepWithin() + 40);
        });
        steps.thenWaitUntil(() -> {
                    ServerSubLevel back = VesselReloads.loaded(space, headId);
                    helper.assertTrue(back != null, "the head has not loaded again yet");
                    helper.assertFalse(waiting(space, headId), "the head has loaded and its row is still kept");
                })
                .thenExecute(() -> {
                    ServerSubLevel back = VesselReloads.loaded(space, headId);
                    boolean reloaded = back != null && back != away.before();
                    String name = back == null ? null : back.getName();
                    try {
                        helper.assertTrue(reloaded, "the head after the reload is the one before it: it was never unloaded");
                        helper.assertTrue(DriftingRocks.NAME.equals(name), "the head that loaded again is named " + name + ", not a drifting rock");
                    } finally {
                        tidy(space);
                    }
                })
                .thenSucceed();
    }

    /**
     * A shower's end finishes each of its rocks that is loaded and keeps in the clock each it cannot find.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aShowersEndKeepsOnlyTheRocksItCannotFind(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, SHOWER_AT, 10, () -> {
            Discovery entry = entry(space, SHOWER);
            RockShowerDiscovery shower = (RockShowerDiscovery) entry.settings();
            long now = space.getGameTime();
            BlockPos.betweenClosed(SHOWER_AT.offset(-6, -6, -6), SHOWER_AT.offset(6, 6, 6)).forEach(at -> space.setBlock(at, Blocks.AIR.defaultBlockState(), 3));
            ServerSubLevel loaded = RockBodies.form(space, SHOWER_AT, CometHead.blob(2, 5L), offset -> Blocks.STONE.defaultBlockState(),
                    new DriftingRocks.Motion(new Vector3d(), new Vector3d()), RockShowerDiscovery.NAME);
            helper.assertTrue(loaded != null, "no rock was made");
            UUID away = UUID.randomUUID();
            CompoundTag rocks = new CompoundTag();
            rocks.putUUID("0", loaded.getUniqueId());
            rocks.putUUID("1", away);
            CompoundTag state = new CompoundTag();
            state.put("rocks", rocks);
            DiscoveryRun run = new DiscoveryRun(SHOWER, now, now + 20, Vec3.atCenterOf(SHOWER_AT), 5L, state);
            shower.end(space, run, entry);
            boolean finished = loaded.isRemoved();
            var keptAway = DiscoveryClock.of(space).orphans().stream().filter(row -> row.ship().equals(away)).findFirst();
            boolean keptLoaded = waiting(space, loaded.getUniqueId());
            if (!loaded.isRemoved()) {
                SubLevelContainer.getContainer(space).removeSubLevel(loaded, SubLevelRemovalReason.REMOVED);
            }
            keptAway.ifPresent(row -> forget(space, row));
            helper.assertTrue(finished, "the loaded rock with nobody near was not removed at the run's end");
            helper.assertFalse(keptLoaded, "the clock kept the rock that was loaded at the run's end");
            helper.assertTrue(keptAway.isPresent(), "the clock did not keep the rock the run could not find");
            helper.succeed();
        });
    }

    /** A comet's head mined away to its last block during its run never loads again, so the run's end keeps no row for it. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aHeadMinedAwayDuringItsRunLeavesNoRow(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, MINED, 10, () -> {
            Discovery entry = entry(space, COMET);
            CometDiscovery comet = (CometDiscovery) entry.settings();
            long now = space.getGameTime();
            BlockPos.betweenClosed(MINED.offset(-6, -6, -6), MINED.offset(6, 6, 6)).forEach(at -> space.setBlock(at, Blocks.AIR.defaultBlockState(), 3));
            DiscoveryRun run = new DiscoveryRun(COMET, now, now + 200, Vec3.atCenterOf(MINED), 17L, new CompoundTag());
            ServerSubLevel head = stillHead(space, MINED, run, comet);
            helper.assertTrue(head != null, "no head was made");
            UUID id = head.getUniqueId();
            SubLevelContainer container = SubLevelContainer.getContainer(space);
            // Not in the tick it was formed: Sable still looks for loose parts in a new body then, and an emptied one there stops the server.
            helper.startSequence()
                    .thenExecuteAfter(10, () -> {
                        List.copyOf(com.voidreclaimer.station.StationAssembly.blocksOf(space, head))
                                .forEach(at -> space.setBlock(at, Blocks.AIR.defaultBlockState(), 3));
                        helper.assertTrue(head.isRemoved(), "the head mined away is not marked removed at once");
                        // The run's end on the same tick, before Sable lets the head go, and then one after it.
                        endLeavesNoRow(helper, space, run, comet, entry, id, "as it is mined away");
                    })
                    .thenWaitUntil(() -> helper.assertTrue(container.getSubLevel(id) == null, "Sable still holds the head mined away"))
                    .thenExecute(() -> endLeavesNoRow(helper, space, run, comet, entry, id, "after Sable let it go"))
                    .thenSucceed();
        });
    }

    private static void endLeavesNoRow(GameTestHelper helper, ServerLevel space, DiscoveryRun run, CometDiscovery comet, Discovery entry, UUID id, String when) {
        comet.end(space, run, entry);
        boolean kept = waiting(space, id);
        DiscoveryClock.of(space).forgetOrphan(id);
        helper.assertFalse(kept, "the clock keeps a row for a mined-away head that can never load, its run ending " + when);
    }

    /** Lets go of a row this test made for a rock that will never load. */
    private static void forget(ServerLevel space, DiscoveryClock.Orphan row) {
        DiscoveryClock.of(space).forgetOrphan(row.ship());
    }

    /**
     * Removes the reload test's head and player and forgets its row; loads its chunk first, so a head left away by a failure comes back to
     * be removed (VesselReloads' rule); also after a failure or a timeout.
     */
    private static void tidy(ServerLevel space) {
        ChunkPos chunk = new ChunkPos(STAYS);
        if (headId != null) {
            DiscoveryClock.of(space).forgetOrphan(headId);
            space.setChunkForced(chunk.x, chunk.z, true);
            space.getChunk(chunk.x, chunk.z);
            ServerSubLevel left = VesselReloads.loaded(space, headId);
            if (left != null) {
                SubLevelContainer.getContainer(space).removeSubLevel(left, SubLevelRemovalReason.REMOVED);
            }
            headId = null;
        }
        if (farPlayer != null) {
            TestPlayers.remove(farPlayer);
            farPlayer = null;
        }
        space.setChunkForced(chunk.x, chunk.z, false);
    }

    @AfterBatch(batch = "rock_orphan_stays")
    public static void afterStays(ServerLevel level) {
        ServerLevel space = level.getServer().getLevel(ModDimensions.DEEP_SPACE);
        if (space != null) {
            tidy(space);
        }
    }
}
