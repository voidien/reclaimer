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
 * clock, and when one loads again the clock's second finishes it as the run would have, by its {@code keep_within} and the players then.
 * Each test's run is made outside the clock, as the other discovery tests' are, and its end called by hand; the finishing is the real
 * once-a-second ticker's.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RockOrphanGameTests {
    private static final ResourceLocation COMET = VoidReclaimer.id("comet");
    private static final ResourceLocation SHOWER = VoidReclaimer.id("rock_shower");
    private static final BlockPos GOES = new BlockPos(1_570_000, 230, 0);
    private static final BlockPos STAYS = new BlockPos(1_571_000, 230, 0);
    private static final BlockPos SHOWER_AT = new BlockPos(1_572_000, 230, 0);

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
     * A comet's head put away with its chunk as its run ends is kept in the clock with the comet's {@code keep_within}; when its chunk loads
     * again with a player {@code offset} blocks past that keep, the ticker finishes it and lets it go: {@code stays} says whether it should
     * be left, as a drifting rock, or removed.
     */
    private static void endWhileAway(GameTestHelper helper, BlockPos pos, double past, boolean stays) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        ChunkPos chunk = new ChunkPos(pos);
        Discovery entry = entry(space, COMET);
        CometDiscovery comet = (CometDiscovery) entry.settings();
        long now = space.getGameTime();
        DiscoveryRun run = new DiscoveryRun(COMET, now, now + 20, Vec3.atCenterOf(pos), 91L + pos.getX(), new CompoundTag());
        ServerSubLevel[] head = new ServerSubLevel[1];
        ServerPlayer[] player = new ServerPlayer[1];
        space.setChunkForced(chunk.x, chunk.z, true);
        var steps = helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(space.shouldTickBlocksAt(chunk.toLong()), "the chunk does not tick yet"))
                .thenExecute(() -> {
                    BlockPos.betweenClosed(pos.offset(-6, -6, -6), pos.offset(6, 6, 6)).forEach(at -> space.setBlock(at, Blocks.AIR.defaultBlockState(), 3));
                    head[0] = stillHead(space, pos, run, comet);
                    helper.assertTrue(head[0] != null, "no head was made");
                });
        VesselReloads.Reload away = VesselReloads.away(helper, steps, space, () -> head[0], () -> {
            comet.end(space, run, entry);
            UUID id = head[0].getUniqueId();
            var row = DiscoveryClock.of(space).orphans().stream().filter(one -> one.ship().equals(id)).findFirst();
            helper.assertTrue(row.isPresent(), "the clock did not keep the head its run could not find");
            helper.assertTrue(row.get().keepWithin() == comet.keepWithin(), "the head is kept with " + row.get().keepWithin() + ", not the comet's "
                    + comet.keepWithin());
            Vec3 middle = Vec3.atCenterOf(pos);
            player[0] = TestPlayers.survivalInDeepSpace(helper, middle.x, middle.y, middle.z + comet.keepWithin() + past);
        });
        steps.thenWaitUntil(() -> helper.assertFalse(waiting(space, away.before().getUniqueId()),
                        "the head has not loaded and been finished yet"))
                .thenExecute(() -> {
                    UUID id = away.before().getUniqueId();
                    ServerSubLevel back = VesselReloads.loaded(space, id);
                    String name = back == null ? null : back.getName();
                    try {
                        if (stays) {
                            helper.assertTrue(back != null, "the head was removed with a player " + -past + " blocks inside its keep");
                            helper.assertTrue(DriftingRocks.NAME.equals(name), "the head left behind is named " + name + ", not a drifting rock");
                        } else {
                            helper.assertTrue(back == null, "the head stayed, named " + name + ", with nobody within " + comet.keepWithin());
                        }
                    } finally {
                        tidy(space, pos);
                        TestPlayers.remove(player[0]);
                    }
                })
                .thenSucceed();
    }

    /** A head put away as its run ended is removed when it loads with nobody within the comet's keep. A batch of its own: a reload. */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "rock_orphan_goes")
    public static void anUnloadedHeadIsRemovedWhenItLoadsWithNobodyNear(GameTestHelper helper) {
        endWhileAway(helper, GOES, 40, false);
    }

    /** A head put away as its run ended stays, as a drifting rock, when it loads with a player within the comet's keep. */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "rock_orphan_stays")
    public static void anUnloadedHeadStaysAsADriftingRockWhenItLoadsWithAPlayerNear(GameTestHelper helper) {
        endWhileAway(helper, STAYS, -20, true);
    }

    /**
     * A shower's end finishes each of its rocks that is loaded and keeps each it cannot find, with the shower's {@code keep_within}; a run
     * with no rocks leaves nothing.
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
            helper.assertTrue(keptAway.get().keepWithin() == shower.keepWithin(), "the rock is kept with " + keptAway.get().keepWithin()
                    + ", not the shower's " + shower.keepWithin());
            helper.succeed();
        });
    }

    /** Lets go of a row this test made for a rock that will never load. */
    private static void forget(ServerLevel space, DiscoveryClock.Orphan row) {
        DiscoveryClock.of(space).forgetOrphan(row.ship());
    }

    /** Removes the test's rock if it is loaded, forgets its row and lets go of its chunk; also after a failure. */
    private static void tidy(ServerLevel space, BlockPos pos) {
        Vec3 middle = Vec3.atCenterOf(pos);
        for (var ship : java.util.List.copyOf(SubLevelContainer.getContainer(space).getAllSubLevels())) {
            if (ship instanceof ServerSubLevel one && !one.isRemoved() && RockBodies.position(one).distanceTo(middle) < 16) {
                DiscoveryClock.of(space).forgetOrphan(one.getUniqueId());
                SubLevelContainer.getContainer(space).removeSubLevel(one, SubLevelRemovalReason.REMOVED);
            }
        }
        ChunkPos chunk = new ChunkPos(pos);
        space.setChunkForced(chunk.x, chunk.z, false);
    }

    @AfterBatch(batch = "rock_orphan_goes")
    public static void afterGoes(ServerLevel level) {
        ServerLevel space = level.getServer().getLevel(ModDimensions.DEEP_SPACE);
        if (space != null) {
            tidy(space, GOES);
        }
    }

    @AfterBatch(batch = "rock_orphan_stays")
    public static void afterStays(ServerLevel level) {
        ServerLevel space = level.getServer().getLevel(ModDimensions.DEEP_SPACE);
        if (space != null) {
            tidy(space, STAYS);
        }
    }
}
