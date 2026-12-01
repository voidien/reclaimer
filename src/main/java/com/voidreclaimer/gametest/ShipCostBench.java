package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.asteroid.AsteroidBody;
import com.voidreclaimer.asteroid.AsteroidChunkGenerator;
import com.voidreclaimer.asteroid.DriftingRocks;
import com.voidreclaimer.blockwear.Ghosts;
import com.voidreclaimer.debug.HeavyShips;
import com.voidreclaimer.debug.ShipCost;
import com.voidreclaimer.dust.DustKinds;
import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.link.RelayList;
import com.voidreclaimer.link.Relays;
import com.voidreclaimer.link.Signal;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.weather.DebrisRock;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The ship-cost spike's measurements: each of {@link HeavyShips}'s worst cases alone, nothing at all, and every case at once, each in a
 * batch of its own so they run one after another. Each settles for {@link #SETTLE} ticks, then fills the readout's window and logs it as
 * {@code BENCH <name>: ...}. Benchmarks run only when asked: {@code tools/gametest.sh main bench}.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ShipCostBench {
    private static final int SETTLE = 60;
    private static final int TIMEOUT = SETTLE + ShipCost.Window.SIZE + 400;

    private ShipCostBench() {}

    @GameTest(template = "empty", timeoutTicks = TIMEOUT, batch = "bench_0_quiet")
    public static void quietSpaceBench(GameTestHelper helper) {
        run(helper, "quiet", new BlockPos(293_000, 230, 3_000), List.of());
    }

    @GameTest(template = "empty", timeoutTicks = TIMEOUT, batch = "bench_1_station")
    public static void aBigStationBench(GameTestHelper helper) {
        run(helper, "station", new BlockPos(294_000, 230, 3_000), List.of(HeavyShips.Case.STATION));
    }

    @GameTest(template = "empty", timeoutTicks = TIMEOUT, batch = "bench_2_rocks")
    public static void aRockFieldBench(GameTestHelper helper) {
        run(helper, "rocks", new BlockPos(295_000, 230, 3_000), List.of(HeavyShips.Case.ROCKS));
    }

    @GameTest(template = "empty", timeoutTicks = TIMEOUT, batch = "bench_3_shuttle")
    public static void aShuttleThroughAFrameBench(GameTestHelper helper) {
        run(helper, "shuttle", new BlockPos(296_000, 230, 3_000), List.of(HeavyShips.Case.SHUTTLE));
    }

    @GameTest(template = "empty", timeoutTicks = TIMEOUT, batch = "bench_4_machines")
    public static void aStationWithMachinesBench(GameTestHelper helper) {
        run(helper, "machines", new BlockPos(297_000, 230, 3_000), List.of(HeavyShips.Case.MACHINES));
    }

    @GameTest(template = "empty", timeoutTicks = TIMEOUT, batch = "bench_5_all")
    public static void everyHeavyCaseBench(GameTestHelper helper) {
        run(helper, "all", new BlockPos(298_000, 230, 3_000), List.of(HeavyShips.Case.values()));
    }

    /** How the cost grows: rock fields of 10 to 160 pieces, and stations 24 to 96 blocks across. */
    @GameTest(template = "empty", timeoutTicks = TIMEOUT, batch = "bench_6_rocks_10")
    public static void tenRocksBench(GameTestHelper helper) {
        scaled(helper, "rocks 10", new BlockPos(299_000, 230, 3_000), level -> HeavyShips.rocks(level, new BlockPos(299_000, 230, 3_000), 10));
    }

    @GameTest(template = "empty", timeoutTicks = TIMEOUT, batch = "bench_6_rocks_20")
    public static void twentyRocksBench(GameTestHelper helper) {
        scaled(helper, "rocks 20", new BlockPos(300_000, 230, 3_000), level -> HeavyShips.rocks(level, new BlockPos(300_000, 230, 3_000), 20));
    }

    @GameTest(template = "empty", timeoutTicks = TIMEOUT, batch = "bench_6_rocks_80")
    public static void eightyRocksBench(GameTestHelper helper) {
        scaled(helper, "rocks 80", new BlockPos(301_000, 230, 3_000), level -> HeavyShips.rocks(level, new BlockPos(301_000, 230, 3_000), 80));
    }

    @GameTest(template = "empty", timeoutTicks = TIMEOUT, batch = "bench_6_rocks_160")
    public static void aHundredAndSixtyRocksBench(GameTestHelper helper) {
        scaled(helper, "rocks 160", new BlockPos(302_000, 230, 3_000), level -> HeavyShips.rocks(level, new BlockPos(302_000, 230, 3_000), 160));
    }

    @GameTest(template = "empty", timeoutTicks = TIMEOUT, batch = "bench_7_station_24")
    public static void aSmallStationBench(GameTestHelper helper) {
        scaled(helper, "station 24", new BlockPos(303_000, 230, 3_000), level -> List.of(HeavyShips.station(level, new BlockPos(303_000, 230, 3_000), 24)));
    }

    @GameTest(template = "empty", timeoutTicks = TIMEOUT, batch = "bench_7_station_96")
    public static void aHugeStationBench(GameTestHelper helper) {
        scaled(helper, "station 96", new BlockPos(304_000, 230, 3_000), level -> List.of(HeavyShips.station(level, new BlockPos(304_000, 230, 3_000), 96)));
    }

    /**
     * Drifting asteroids, plan PR 1 (build order step 8): 12 and 24 small rocks of the world's own sizes (3 to 8 blocks in radius),
     * lifted by {@link DriftingRocks#lift} and drifting at its pushes and tumbles: what the page's "at most 12 round a player" costs, and
     * twice that.
     */
    @GameTest(template = "empty", timeoutTicks = TIMEOUT, batch = "bench_8_drift_12")
    public static void twelveDriftingRocksBench(GameTestHelper helper) {
        scaled(helper, "drift 12", new BlockPos(347_000, 230, 11_000), level -> driftingRocks(level, new BlockPos(347_000, 230, 11_000), 12));
    }

    @GameTest(template = "empty", timeoutTicks = TIMEOUT, batch = "bench_8_drift_24")
    public static void twentyFourDriftingRocksBench(GameTestHelper helper) {
        scaled(helper, "drift 24", new BlockPos(348_000, 230, 11_000), level -> driftingRocks(level, new BlockPos(348_000, 230, 11_000), 24));
    }

    /** Loose things for {@link #manyLooseThingsBench}: items, and debris rocks kept at this many while it runs. */
    private static final int LOOSE_ITEMS = 300;
    private static final int LOOSE_ROCKS = 50;
    /** Lit Relays round a linked body for {@link #twoHundredRelaysBench}. */
    private static final int RELAYS = 200;
    /** Ships with ghosts for {@link #twentyGhostedShipsBench}, and the ghosts each deck is left with: half its top layer. */
    private static final int GHOSTED = 20;
    private static final int GHOSTS_A_DECK = 72;

    /**
     * Tick costs that grow with what a world holds rather than with its ships (audit row n1201a-g-low-tick-costs), so that the bench shows
     * whether they matter before anyone changes them. Here {@value #LOOSE_ITEMS} loose items and {@value #LOOSE_ROCKS} debris rocks, for
     * which every entity tick pays its field and black-hole lookups ({@code space/ZeroGravity}). Compare its tick line with {@code quiet}'s
     * from the same run.
     */
    @GameTest(template = "empty", timeoutTicks = TIMEOUT, batch = "bench_9_loose")
    public static void manyLooseThingsBench(GameTestHelper helper) {
        BlockPos at = new BlockPos(349_000, 230, 21_000);
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        List<ChunkPos> held = hold(space, at, 5);
        AABB area = new AABB(at).inflate(40);
        helper.runAfterDelay(10, () -> {
            HeavyShips.removeAll(space);
            clear(space, at, 30, 12, 30);
            List<ItemStack> kinds = List.of(new ItemStack(Items.COBBLESTONE), new ItemStack(Items.IRON_INGOT), new ItemStack(Items.COPPER_INGOT), new ItemStack(Items.GLASS));
            for (int i = 0; i < LOOSE_ITEMS; i++) {
                // Two blocks apart, so no two merge into one stack.
                Vec3 where = Vec3.atCenterOf(at.offset((i % 20) * 2 - 20, (i / 20 % 3) * 2, (i / 60) * 2 - 5));
                space.addFreshEntity(new ItemEntity(space, where.x, where.y, where.z, kinds.get(i % kinds.size()).copy(), 0.0, 0.0, 0.0));
            }
            boolean[] done = {false};
            keepRocks(helper, space, at, area, done);
            measure(helper, space, "loose " + LOOSE_ITEMS + " items " + LOOSE_ROCKS + " rocks", held, () -> {
                done[0] = true;
                space.getEntitiesOfClass(ItemEntity.class, area).forEach(Entity::discard);
                space.getEntitiesOfClass(DebrisRock.class, area).forEach(Entity::discard);
            });
        });
    }

    /** Tops the still debris rocks round {@code at} up to {@link #LOOSE_ROCKS} each second until {@code done}: a rock lasts ten seconds. */
    private static void keepRocks(GameTestHelper helper, ServerLevel space, BlockPos at, AABB area, boolean[] done) {
        if (done[0]) {
            return;
        }
        int have = space.getEntitiesOfClass(DebrisRock.class, area).size();
        for (int i = have; i < LOOSE_ROCKS; i++) {
            DebrisRock.launch(space, Vec3.atCenterOf(at.offset((i % 10) * 4 - 20, 8, (i / 10) * 4 - 10)), Vec3.ZERO);
        }
        helper.runAfterDelay(20, () -> keepRocks(helper, space, at, area, done));
    }

    /**
     * {@value #RELAYS} lit Relays round a body linked from a seat and wearing a Signal Mapper: the Mapper draws every Relay of the level
     * into its map each two seconds ({@code link/SignalMapper}), the link reads its signal through a graph of every Relay each second
     * ({@code link/Signal}), and the jump visits check every Relay against the body each second ({@code ship/jump/JumpVisits}). The rows
     * are taken off the level's list when it ends.
     */
    @GameTest(template = "empty", timeoutTicks = TIMEOUT + 200, batch = "bench_9_relays")
    public static void twoHundredRelaysBench(GameTestHelper helper) {
        BlockPos at = new BlockPos(350_000, 230, 21_000);
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        LinkSignalGameTests.linked(helper, at, 8.0, (player, shell) -> {
            TestPlayers.installModule(player, ModuleKind.SENSOR, 0, new ItemStack(ModItems.SIGNAL_MAPPER.get()));
            double step = Signal.relayRange(space.getServer()) * 0.8;
            List<UUID> placed = new ArrayList<>();
            for (int i = 0; i < RELAYS; i++) {
                UUID id = new UUID(350_000L, i);
                Vec3 where = player.position().add((i % 20 - 10) * step, 0.0, (i / 20 - 5) * step);
                // Each row's block is far off and never loaded, so the level's sweep of gone Relays leaves it be (as in the Mapper's test).
                Relays.note(space, new RelayList.Entry(id, new BlockPos(350_000, 80, 900_000 + i), where, true, Optional.empty()));
                placed.add(id);
            }
            measure(helper, space, "relays " + RELAYS, List.of(), () -> {
                RelayList left = Relays.of(space);
                for (UUID id : placed) {
                    left = left.without(id);
                }
                space.setData(ModAttachments.RELAYS, left);
                Entity body = space.getEntity(shell);
                if (body != null) {
                    body.discard();
                }
                space.removeBlock(at, false);
                player.setData(ModAttachments.LINK, LinkState.NONE);
                TestPlayers.remove(player);
            });
        });
    }

    /**
     * {@value #GHOSTED} still ships of 12 x 12 x 2 blocks, each with {@value #GHOSTS_A_DECK} ghosts, round a player within their reach: the
     * ghost sync hashes every ghost of every vessel each second to see what changed ({@code blockwear/GhostSync}). The ships and their
     * ghosts go when it ends.
     */
    @GameTest(template = "empty", timeoutTicks = TIMEOUT, batch = "bench_9_ghosts")
    public static void twentyGhostedShipsBench(GameTestHelper helper) {
        BlockPos at = new BlockPos(351_000, 230, 21_000);
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        List<ChunkPos> held = hold(space, at, 5);
        helper.runAfterDelay(10, () -> {
            HeavyShips.removeAll(space);
            clear(space, at, 50, 4, 40);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 0.5, at.getY() + 10, at.getZ() + 0.5);
            List<UUID> vessels = new ArrayList<>();
            for (int i = 0; i < GHOSTED; i++) {
                vessels.add(ghostedDeck(space, at.offset((i % 5) * 18 - 36, 0, (i / 5) * 18 - 27), i).getUniqueId());
            }
            Map<UUID, Integer> counts = Ghosts.counts(space);
            int ghosts = vessels.stream().mapToInt(id -> counts.getOrDefault(id, 0)).sum();
            VoidReclaimer.LOGGER.info("BENCH ghosts {}: {} ghosts on {} ships, {} ships there in all", GHOSTED, ghosts, vessels.size(), shipsNear(space, at).size());
            Runnable tidy = () -> {
                vessels.forEach(id -> Ghosts.forget(space, id));
                TestPlayers.remove(player);
                // A piece that broke off a deck is a ship of its own, with no name: it goes too.
                List<dev.ryanhcode.sable.sublevel.SubLevel> near = shipsNear(space, at);
                VoidReclaimer.LOGGER.info("BENCH ghosts {}: {} ships there at the end", GHOSTED, near.size());
                var ships = dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(space);
                near.forEach(ship -> ships.removeSubLevel(ship, dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason.REMOVED));
            };
            if (ghosts != GHOSTED * GHOSTS_A_DECK) {
                tidy.run();
                HeavyShips.removeAll(space);
                held.forEach(chunk -> space.setChunkForced(chunk.x, chunk.z, false));
                helper.fail("the decks were left " + ghosts + " ghosts, not " + GHOSTED * GHOSTS_A_DECK);
                return;
            }
            measure(helper, space, "ghosts " + GHOSTED, held, tidy);
        });
    }

    /** The ships within 80 blocks of {@code at}. */
    private static List<dev.ryanhcode.sable.sublevel.SubLevel> shipsNear(ServerLevel space, BlockPos at) {
        return dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(space).getAllSubLevels().stream()
                .filter(ship -> !ship.isRemoved() && ship.logicalPose().position().distance(at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5) < 80.0)
                .collect(java.util.stream.Collectors.toList());
    }

    /**
     * A deck of iron 12 x 12 and two blocks thick, made a ship, with every other block of its top layer broken off aboard, as on a chess
     * board: each block left stands on the full layer under it, so no piece breaks away. (A one-layer deck with rows broken out of it, a
     * comb, was split into about 50 ships by Sable on later ticks, though every block left still touched the rest.)
     */
    private static ServerSubLevel ghostedDeck(ServerLevel level, BlockPos corner, int number) {
        for (BlockPos pos : BlockPos.betweenClosed(corner, corner.offset(11, 1, 11))) {
            level.setBlock(pos, Blocks.IRON_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(corner, level, 1_000, null);
        ServerSubLevel ship = SubLevelAssemblyHelper.assembleBlocks(level, corner, gathered.blocks(), gathered.boundingBox());
        if (ship == null) {
            throw new IllegalStateException("Sable would not assemble ghosted deck " + number + " at " + corner);
        }
        ship.setName(HeavyShips.PREFIX + "ghosted deck " + number);
        // The top layer's corner aboard, from the blocks: the plot's box may reach past them.
        var box = ship.getPlot().getBoundingBox();
        int minX = Integer.MAX_VALUE;
        int minZ = Integer.MAX_VALUE;
        int y = Integer.MIN_VALUE;
        for (BlockPos pos : BlockPos.betweenClosed(box.minX() - 1, box.minY() - 1, box.minZ() - 1, box.maxX() + 1, box.maxY() + 1, box.maxZ() + 1)) {
            if (level.getBlockState(pos).is(Blocks.IRON_BLOCK)) {
                minX = Math.min(minX, pos.getX());
                minZ = Math.min(minZ, pos.getZ());
                y = Math.max(y, pos.getY());
            }
        }
        if (y == Integer.MIN_VALUE) {
            throw new IllegalStateException("ghosted deck " + number + " has no iron aboard");
        }
        BlockPos first = new BlockPos(minX, y, minZ);
        for (int z = 0; z < 12; z++) {
            for (int x = (z % 2); x < 12; x += 2) {
                Ghosts.breakLeaving(level, first.offset(x, 0, z), false, null);
            }
        }
        return ship;
    }

    /** {@code count} small rocks shaped as the field shapes them, 24 blocks apart in rows of six, each lifted and set drifting. */
    private static List<?> driftingRocks(ServerLevel level, BlockPos at, int count) {
        RandomSource random = RandomSource.create(at.asLong());
        List<Object> out = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            Vec3 center = Vec3.atCenterOf(at.offset((i % 6) * 24 - 60, 0, (i / 6) * 24 - 36));
            double r = Mth.lerp(random.nextDouble(), 3, 8);
            AsteroidBody body = new AsteroidBody(center, r, r * Mth.lerp(random.nextDouble(), 0.7, 1.0), r * Mth.lerp(random.nextDouble(), 0.7, 1.0),
                    DustKinds.SILICATE, random.nextLong(), AsteroidBody.Size.SMALL);
            List<BlockPos> blocks = DriftingRocks.blocksOf(body);
            int reach = Mth.ceil(body.maxExtent()) + 1;
            clear(level, BlockPos.containing(center), reach, reach, reach);
            blocks.forEach(pos -> level.setBlock(pos, AsteroidChunkGenerator.blockFor(body.kind()), 2));
            var ship = DriftingRocks.lift(level, blocks, DriftingRocks.motion(random));
            if (ship == null) {
                throw new IllegalStateException("Sable would not lift drifting rock " + i + " at " + center);
            }
            out.add(ship);
        }
        return out;
    }

    private static void scaled(GameTestHelper helper, String name, BlockPos at, java.util.function.Function<ServerLevel, List<?>> build) {
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        List<ChunkPos> held = hold(space, at, 5);
        helper.runAfterDelay(10, () -> {
            HeavyShips.removeAll(space);
            clear(space, at, 60, 16, 70);
            build.apply(space);
            measure(helper, space, name, held);
        });
    }

    private static List<ChunkPos> hold(ServerLevel space, BlockPos at, int radius) {
        List<ChunkPos> held = new ArrayList<>();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                ChunkPos chunk = new ChunkPos((at.getX() >> 4) + dx, (at.getZ() >> 4) + dz);
                space.setChunkForced(chunk.x, chunk.z, true);
                held.add(chunk);
            }
        }
        return held;
    }

    private static void clear(ServerLevel space, BlockPos at, int x, int y, int z) {
        for (BlockPos pos : BlockPos.betweenClosed(at.offset(-x, -y, -z), at.offset(x, y, z))) {
            if (!space.getBlockState(pos).isAir()) {
                space.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            }
        }
    }

    private static void measure(GameTestHelper helper, ServerLevel space, String name, List<ChunkPos> held) {
        measure(helper, space, name, held, () -> {});
    }

    /** Settles, logs the readout as {@code BENCH name:} lines, runs {@code tidy}, takes away every heavy ship and drifting rock, lets go of {@code held}. */
    private static void measure(GameTestHelper helper, ServerLevel space, String name, List<ChunkPos> held, Runnable tidy) {
        helper.runAfterDelay(SETTLE + ShipCost.Window.SIZE, () -> {
            for (String line : ShipCost.lines(space.getServer())) {
                VoidReclaimer.LOGGER.info("BENCH {}: {}", name, line);
            }
            tidy.run();
            HeavyShips.removeAll(space);
            DriftingRocks.drifting(space).forEach(ship -> DriftingRockGameTests.remove(space, ship));
            held.forEach(chunk -> space.setChunkForced(chunk.x, chunk.z, false));
            helper.succeed();
        });
    }

    private static void run(GameTestHelper helper, String name, BlockPos origin, List<HeavyShips.Case> cases) {
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        List<ChunkPos> held = new ArrayList<>();
        for (HeavyShips.Case which : cases.isEmpty() ? List.<HeavyShips.Case>of() : cases) {
            BlockPos at = HeavyShips.spot(origin, which);
            for (int dx = -3; dx <= 3; dx++) {
                for (int dz = -3; dz <= 3; dz++) {
                    ChunkPos chunk = new ChunkPos((at.getX() >> 4) + dx, (at.getZ() >> 4) + dz);
                    space.setChunkForced(chunk.x, chunk.z, true);
                    held.add(chunk);
                }
            }
        }
        helper.runAfterDelay(10, () -> {
            HeavyShips.removeAll(space);
            for (HeavyShips.Case which : cases) {
                BlockPos at = HeavyShips.spot(origin, which);
                for (BlockPos pos : BlockPos.betweenClosed(at.offset(-30, -12, -32), at.offset(30, 12, 32))) {
                    if (!space.getBlockState(pos).isAir()) {
                        space.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
                    }
                }
                HeavyShips.build(space, at, which);
            }
            helper.runAfterDelay(SETTLE + ShipCost.Window.SIZE, () -> {
                for (String line : ShipCost.lines(space.getServer())) {
                    VoidReclaimer.LOGGER.info("BENCH {}: {}", name, line);
                }
                HeavyShips.removeAll(space);
                held.forEach(chunk -> space.setChunkForced(chunk.x, chunk.z, false));
                helper.succeed();
            });
        });
    }
}
