package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.TicketsReadout;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.helper.DroneIndex;
import com.voidreclaimer.helper.HelperDrone;
import com.voidreclaimer.helper.HelperLinks;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.station.StationChunks;
import com.voidreclaimer.station.StationCoreBlockEntity;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/**
 * A Station Core keeps its drones working with nobody near (the owner's answer of 2026-12-21, row n1221b-away-loading): its tank drones'
 * collect points, its miners' mine points, and the chunk each tank drone, miner and ferry between Cored stations is in, following the
 * drone as it flies, nearest first within {@code station.loadedChunks} (row n1221h-station-drones-which).
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class StationDronesGameTests {
    private static final int Y = 80;
    private static final String CAP_BATCH = "station_drones_cap";

    private StationDronesGameTests() {}

    private static long chunk(BlockPos pos) {
        return ChunkPos.asLong(pos);
    }

    private static void removeDrones(ServerLevel level, BlockPos pos) {
        level.getEntitiesOfClass(HelperDrone.class, new AABB(pos).inflate(120)).forEach(Entity::discard);
    }

    private static void fresh(ServerLevel level, BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(pos, state, 3);
    }

    private static UUID core(ServerLevel level, BlockPos pos) {
        fresh(level, pos, ModBlocks.STATION_CORE.get().defaultBlockState());
        return ((StationCoreBlockEntity) level.getBlockEntity(pos)).id();
    }

    /**
     * A tank drone flies from its station to a collect point four chunks off, out of every chunk the test holds: the core keeps the
     * collect point's chunk, and the chunk the drone is in follows it into each next one the tick it crosses, so it never stops at the
     * edge of what is held and gets there with nobody near.
     */
    @GameTest(template = "empty", timeoutTicks = 700)
    public static void aCoresTankDroneIsKeptLoadedChunkByChunkAsItFliesToItsCollectPoint(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_582_000, Y, 0);
        BlockPos point = pos.east(16 * 4 + 8).above(2);
        UUID[] station = {null};
        HelperDrone[] watched = {null};
        int[] run = {0};
        int[] worst = {0};
        LongSet visited = new LongOpenHashSet();
        // Watched from the top level, every tick: a drone in a chunk its core does not hold stops there until the core's next look,
        // 100 ticks on, so the longest run of ticks out of the held chunks says whether its chunk followed it.
        helper.onEachTick(() -> {
            HelperDrone drone = watched[0];
            if (drone == null || drone.isRemoved() || !(drone.level() instanceof ServerLevel level)) {
                return;
            }
            long now = drone.chunkPosition().toLong();
            visited.add(now);
            if (StationChunks.held(level, station[0]).contains(now)) {
                run[0] = 0;
            } else {
                worst[0] = Math.max(worst[0], ++run[0]);
            }
        });
        TestAreas.inEntityTickingArea(helper, pos, 4, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            removeDrones(space, pos);
            UUID id = core(space, pos);
            station[0] = id;
            BlockPos tank = pos.east(2);
            fresh(space, tank, Blocks.CHEST.defaultBlockState());
            HelperDrone drone = HelperDrone.spawn(space, Vec3.atCenterOf(pos.east(4)).add(0, 2, 0),
                    HelperLinks.EMPTY.withDestination(tank).withCollect(point), null);
            StationChunks.tickCore(space, pos, id);
            Runnable tidy = () -> {
                watched[0] = null;
                removeDrones(space, pos);
                space.removeBlock(tank, false);
                space.removeBlock(pos, false);
                StationChunks.release(space, id);
            };
            helper.assertTrue(StationChunks.keptDrones(space, id).equals(Set.of(drone.getUUID())),
                    "the core does not keep its tank drone: " + StationChunks.keptDrones(space, id));
            helper.assertTrue(StationChunks.held(space, id).contains(chunk(point)), "the core does not hold the collect point's chunk: "
                    + StationChunks.held(space, id));
            watched[0] = drone;
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(Math.abs(drone.getX() - (point.getX() + 0.5)) < 2.5,
                            "the drone stopped on its way, at x " + drone.getX() + " of " + point.getX() + ", out of the held chunks for " + worst[0]
                                    + " ticks at most"))
                    .thenExecute(() -> {
                        try {
                            int far = (int) visited.longStream().filter(c -> ChunkPos.getX(c) > (pos.getX() >> 4) + 1).count();
                            helper.assertTrue(far >= 3, "the drone crossed only " + far + " chunks past those the test holds");
                            helper.assertTrue(worst[0] <= 2, "the drone was out of its core's chunks for " + worst[0] + " ticks in a row");
                            helper.assertTrue(StationChunks.held(space, id).size() <= Config.STATION_LOADED_CHUNKS.get(),
                                    "the core holds " + StationChunks.held(space, id).size() + " chunks, over its cap");
                        } finally {
                            tidy.run();
                        }
                    })
                    .thenSucceed();
        });
    }

    /**
     * Which drones a core keeps, and the cap: a tank drone and a miner (two chunks each) and a ferry from another Cored station (one) are
     * kept; a ferry from a station with no core and a ferry bound for another station are not. With a smaller cap the nearest that fit stay.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = CAP_BATCH)
    public static void aCoreKeepsItsTankDronesMinersAndFerriesFromCoredStationsNearestFirstWithinItsCap(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_583_000, Y, 0);
        TestAreas.inEntityTickingArea(helper, pos, 4, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            removeDrones(space, pos);
            BlockPos coreA = pos, chestA = pos.east(2), coreB = pos.east(16), chestB = pos.east(18), chestC = pos.west(14);
            UUID a = core(space, coreA), b = core(space, coreB);
            for (BlockPos chest : new BlockPos[] {chestA, chestB, chestC}) {
                fresh(space, chest, Blocks.CHEST.defaultBlockState());
            }
            BlockPos collect = pos.east(16 * 5 + 8);
            HelperDrone tank = HelperDrone.spawn(space, Vec3.atCenterOf(pos.east(4).above(3)), HelperLinks.EMPTY.withDestination(chestA).withCollect(collect), null);
            HelperDrone ferry = HelperDrone.spawn(space, Vec3.atCenterOf(pos.east(20).above(3)), HelperLinks.EMPTY.withSource(chestB).withDestination(chestA), null);
            HelperDrone bare = HelperDrone.spawn(space, Vec3.atCenterOf(pos.east(6).above(3)), HelperLinks.EMPTY.withSource(chestC).withDestination(chestA), null);
            BlockPos mine = pos.west(10);
            HelperDrone miner = HelperDrone.spawn(space, Vec3.atCenterOf(pos.east(5).above(3)), HelperLinks.EMPTY.withMine(mine).withDestination(chestA), null);
            HelperDrone toB = HelperDrone.spawn(space, Vec3.atCenterOf(pos.east(7).above(3)), HelperLinks.EMPTY.withSource(chestA).withDestination(chestB), null);
            // Its ship took it from Earth, where its links are: here their numbers name other places, so it is not at work.
            HelperDrone away = HelperDrone.spawn(space, Vec3.atCenterOf(pos.east(3).above(3)), HelperLinks.EMPTY.withDestination(chestA).withCollect(pos.east(16 * 7 + 8))
                    .madeIn(com.voidreclaimer.earth.RuinedEarth.DIMENSION), null);
            // A placed core joins the loaded station hearts at its first block-entity tick (NeoForge's onLoad), so the looks wait for it.
            helper.startSequence().thenExecuteAfter(2, () -> {
                try {
                    StationChunks.tickCore(space, coreA, a);
                    StationChunks.tickCore(space, coreB, b);
                    Set<UUID> keptA = StationChunks.keptDrones(space, a);
                    helper.assertTrue(keptA.equals(Set.of(tank.getUUID(), miner.getUUID(), ferry.getUUID())), "station A keeps " + keptA + ": the tank drone "
                            + tank.getUUID() + ", the miner " + miner.getUUID() + " and the ferry " + ferry.getUUID() + " only; not the ferry from no core "
                            + bare.getUUID() + ", the ferry to B " + toB.getUUID() + " or the drone whose links are on Earth " + away.getUUID());
                    LongSet heldA = StationChunks.held(space, a);
                    helper.assertTrue(heldA.equals(LongSet.of(chunk(coreA), chunk(collect), chunk(mine), ferry.chunkPosition().toLong())),
                            "station A holds " + heldA + ": its own chunk (where the tank drone and the miner are), the collect point's, the mine point's and the ferry's");
                    List<String> all = TicketsReadout.lines(space);
                    helper.assertTrue(all.contains("    keeps 3 of 3 drones working, cap 9 (station.loadedChunks)"), "debug tickets does not say that A keeps all three: " + all);
                    Config.STATION_LOADED_CHUNKS.set(5);
                    StationChunks.tickCore(space, coreA, a);
                    helper.assertTrue(StationChunks.keptDrones(space, a).equals(Set.of(tank.getUUID(), miner.getUUID())), "with a cap of 5 station A keeps "
                            + StationChunks.keptDrones(space, a) + ", not the two nearest, the tank drone and the miner, alone");
                    helper.assertTrue(StationChunks.keptDrones(space, b).equals(Set.of(toB.getUUID())), "station B keeps " + StationChunks.keptDrones(space, b)
                            + ", not the ferry from A " + toB.getUUID());
                    Config.STATION_LOADED_CHUNKS.set(3);
                    StationChunks.tickCore(space, coreA, a);
                    helper.assertTrue(StationChunks.keptDrones(space, a).equals(Set.of(tank.getUUID())), "with a cap of 3 station A keeps "
                            + StationChunks.keptDrones(space, a) + ", not the nearest, the tank drone, alone");
                    List<String> some = TicketsReadout.lines(space);
                    String out = Stream.of(miner.getUUID() + " (needs 2 chunks)", ferry.getUUID() + " (needs 1 chunk)").sorted()
                            .map(drone -> drone.substring(0, 8) + drone.substring(36)).collect(Collectors.joining(", "));
                    helper.assertTrue(some.contains("    keeps 1 of 3 drones working, cap 3 (station.loadedChunks); left out: " + out),
                            "debug tickets does not name the miner and the ferry as left out (" + out + "): " + some);
                    // The miner, left out, drifts nearer than the kept tank drone: the tank drone at work stays kept (station-drones-steady).
                    miner.teleportTo(coreA.getX() + 0.5, coreA.getY() + 1.5, coreA.getZ() + 0.5);
                    StationChunks.tickCore(space, coreA, a);
                    helper.assertTrue(StationChunks.keptDrones(space, a).equals(Set.of(tank.getUUID())), "with a cap of 3 station A keeps "
                            + StationChunks.keptDrones(space, a) + ", not the tank drone it kept before: the miner that drifted nearer pushed it out");
                    Config.STATION_LOADED_CHUNKS.set(2);
                    StationChunks.tickCore(space, coreA, a);
                    helper.assertTrue(StationChunks.keptDrones(space, a).equals(Set.of(ferry.getUUID())), "with a cap of 2 station A keeps "
                            + StationChunks.keptDrones(space, a) + ", not the ferry alone, the tank drone's two chunks not fitting");
                    helper.assertTrue(StationChunks.held(space, a).size() <= 2, "with a cap of 2 station A holds " + StationChunks.held(space, a));
                    Config.STATION_LOADED_CHUNKS.set(1);
                    StationChunks.tickCore(space, coreA, a);
                    helper.assertTrue(StationChunks.keptDrones(space, a).isEmpty() && StationChunks.held(space, a).equals(LongSet.of(chunk(coreA))),
                            "with a cap of 1 station A keeps " + StationChunks.keptDrones(space, a) + " and holds " + StationChunks.held(space, a));
                } finally {
                    Config.STATION_LOADED_CHUNKS.set(Config.STATION_LOADED_CHUNKS.getDefault());
                    removeDrones(space, pos);
                    for (BlockPos block : new BlockPos[] {chestA, chestB, chestC, coreA, coreB}) {
                        space.removeBlock(block, false);
                    }
                    StationChunks.release(space, a);
                    StationChunks.release(space, b);
                }
            }).thenSucceed();
        });
    }

    /**
     * A drone whose point is aboard a ship (a rock fragment, say), a chunk off its Cored station: the core holds the chunk the ship is in,
     * in the world, and never a chunk of the plots, Sable's own (station-drones-plot-point); none when the plot has gone to another ship
     * (station-drones-reused-plot). A collect point stands in for a mine point (one
     * code path for both), so no miner digs the little deck while the test looks.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aDronesPointAboardAShipIsHeldWhereTheShipIsInTheWorld(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_597_000, Y, 0);
        // The next chunk east, inside the forced three by three around the core: a ship in a chunk not loaded is stored by Sable at once.
        BlockPos at = pos.east(24);
        TestAreas.inEntityTickingArea(helper, pos, 5, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            removeDrones(space, pos);
            HeldDecks.removeShipsNear(space, at, 12);
            BlockPos chest = pos.east(2);
            UUID station = core(space, pos);
            fresh(space, chest, Blocks.CHEST.defaultBlockState());
            HeldDecks.Deck deck = HeldDecks.build(space, at, 1, new Quaterniond(), (level, top) -> {});
            BlockPos point = BlockPos.containing(deck.top()).below();
            HelperDrone drone = HelperDrone.spawn(space, Vec3.atCenterOf(pos.east(4).above(3)), HelperLinks.EMPTY.withCollect(point).withDestination(chest), null);
            AtomicReference<HelperDrone> stale = new AtomicReference<>();
            helper.startSequence().thenExecuteAfter(5, () -> {
                try {
                    helper.assertTrue(!deck.ship().isRemoved(), "the deck ship is gone before the look");
                    helper.assertTrue(Ships.inPlots(space, point), "the point " + point + " is not in the plots: the deck did not assemble");
                    StationChunks.tickCore(space, pos, station);
                    helper.assertTrue(StationChunks.keptDrones(space, station).equals(Set.of(drone.getUUID())), "the station keeps "
                            + StationChunks.keptDrones(space, station) + ", not its drone " + drone.getUUID());
                    LongSet held = StationChunks.held(space, station);
                    Vec3 shipAt = deck.world(deck.top());
                    long shipChunk = ChunkPos.asLong(BlockPos.containing(shipAt));
                    helper.assertTrue(held.equals(LongSet.of(chunk(pos), shipChunk)), "the station holds " + held + ", not its own chunk "
                            + chunk(pos) + " and the ship's in the world " + shipChunk + " (the point's plot chunk is "
                            + ChunkPos.asLong(point) + ")");
                    // The same point, linked on a ship that is gone and whose plot this deck was given: no chunk of the deck's is held for it.
                    removeDrones(space, pos);
                    DroneIndex.forget(space.getServer(), drone.getUUID(), Long.MAX_VALUE);
                    stale.set(HelperDrone.spawn(space, Vec3.atCenterOf(pos.east(4).above(3)), HelperLinks.EMPTY.withCollect(point).withDestination(chest)
                            .withShips(Map.of(point, UUID.randomUUID())), null));
                    StationChunks.tickCore(space, pos, station);
                    helper.assertTrue(StationChunks.keptDrones(space, station).equals(Set.of(stale.get().getUUID())), "the station keeps "
                            + StationChunks.keptDrones(space, station) + ", not its drone " + stale.get().getUUID());
                    helper.assertTrue(StationChunks.held(space, station).equals(LongSet.of(chunk(pos))), "for a drone whose ship is gone the station holds "
                            + StationChunks.held(space, station) + ", not its own chunk " + chunk(pos) + " alone (the ship given the plot is in " + shipChunk + ")");
                } finally {
                    removeDrones(space, pos);
                    // A discard keeps the index row, and its point's plot is another ship's once the deck is gone.
                    DroneIndex.forget(space.getServer(), drone.getUUID(), Long.MAX_VALUE);
                    if (stale.get() != null) {
                        DroneIndex.forget(space.getServer(), stale.get().getUUID(), Long.MAX_VALUE);
                    }
                    if (!deck.ship().isRemoved()) {
                        deck.remove(space);
                    }
                    space.removeBlock(chest, false);
                    space.removeBlock(pos, false);
                    StationChunks.release(space, station);
                }
            }).thenSucceed();
        });
    }

    /** The restart pair's core; its drone's collect point is four chunks off, held by the core alone. */
    private static final BlockPos RESTART_CORE = new BlockPos(1_598_000, Y, 0);
    private static final BlockPos RESTART_POINT = RESTART_CORE.east(16 * 4 + 8).above(2);

    /**
     * A core's tank drone gets to its collect point, out of every chunk the test holds; the test then lets go of its own chunks, so only
     * the core's tickets are saved, and the server stops as it does when a world is closed.
     */
    @GameTest(template = "empty", timeoutTicks = 700)
    public static void aStationsDroneWorksOnAfterARestartBeforeRestart(GameTestHelper helper) {
        TestAreas.inEntityTickingArea(helper, RESTART_CORE, 4, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            UUID id = core(space, RESTART_CORE);
            BlockPos chest = RESTART_CORE.east(2);
            fresh(space, chest, Blocks.CHEST.defaultBlockState());
            HelperDrone drone = HelperDrone.spawn(space, Vec3.atCenterOf(RESTART_CORE.east(4)).add(0, 2, 0),
                    HelperLinks.EMPTY.withDestination(chest).withCollect(RESTART_POINT), null);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(drone.chunkPosition().toLong() == chunk(RESTART_POINT) && StationChunks.keptDrones(space, id)
                            .contains(drone.getUUID()), "the drone is not at work at its point: at " + drone.position() + ", kept " + StationChunks.keptDrones(space, id)))
                    .thenExecute(() -> {
                        ChunkPos middle = new ChunkPos(RESTART_CORE);
                        for (long forced : space.getForcedChunks().toLongArray()) {
                            ChunkPos at = new ChunkPos(forced);
                            if (at.getChessboardDistance(middle) <= 2) {
                                space.setChunkForced(at.x, at.z, false);
                            }
                        }
                    })
                    .thenSucceed();
        });
    }

    /** In the next server, with nobody near and nothing held by the test: the core is loaded, holds both chunks, and its drone ticks. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aStationsDroneWorksOnAfterARestartAfterRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        HelperDrone[] seen = {null};
        int[] ticks = {0};
        helper.startSequence()
                .thenWaitUntil(() -> {
                    // Never the level's own getBlockEntity here: it would load the chunk the core has to hold by itself.
                    LevelChunk loaded = space.getChunkSource().getChunkNow(RESTART_CORE.getX() >> 4, RESTART_CORE.getZ() >> 4);
                    helper.assertTrue(loaded != null, "the core's chunk is not loaded; stations held: " + StationChunks.stations(space));
                    UUID id = loaded.getBlockEntity(RESTART_CORE) instanceof StationCoreBlockEntity core ? core.id() : null;
                    helper.assertTrue(id != null, "no Station Core came back at " + RESTART_CORE);
                    LongSet held = StationChunks.held(space, id);
                    helper.assertTrue(held.contains(chunk(RESTART_CORE)) && held.contains(chunk(RESTART_POINT)), "the core holds " + held
                            + ", not its own chunk " + chunk(RESTART_CORE) + " and the point's " + chunk(RESTART_POINT));
                    Set<UUID> kept = StationChunks.keptDrones(space, id);
                    helper.assertTrue(kept.size() == 1, "the core keeps " + kept + ", not its one drone");
                    helper.assertTrue(space.getEntity(kept.iterator().next()) instanceof HelperDrone, "the drone " + kept + " is not loaded");
                    seen[0] = (HelperDrone) space.getEntity(kept.iterator().next());
                    ticks[0] = seen[0].tickCount;
                })
                .thenIdle(40)
                .thenExecute(() -> helper.assertTrue(!seen[0].isRemoved() && seen[0].tickCount >= ticks[0] + 30, "the drone ticked "
                        + (seen[0].tickCount - ticks[0]) + " times in 40 ticks"))
                .thenSucceed();
    }

    @AfterBatch(batch = CAP_BATCH)
    public static void putTheCapBack(ServerLevel level) {
        Config.STATION_LOADED_CHUNKS.set(Config.STATION_LOADED_CHUNKS.getDefault());
    }
}
