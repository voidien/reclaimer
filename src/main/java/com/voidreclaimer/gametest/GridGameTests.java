package com.voidreclaimer.gametest;

import com.voidreclaimer.api.control.GridInfo;
import com.voidreclaimer.api.control.GridRow;
import com.voidreclaimer.asteroid.AsteroidTugBlockEntity;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.body.ShipMotion;
import com.voidreclaimer.control.GridCensus;
import com.voidreclaimer.control.GridRows;
import com.voidreclaimer.control.Grids;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.HostRole;
import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.link.Links;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.Aboard;
import com.voidreclaimer.ship.HelmSeat;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.space.hold.Holds;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/**
 * The Control Panel's grid, part 1 ({@code control/Grids}, {@code control/GridCensus}): the ship or station a player is on or seated at,
 * and its own block entities as rows, less the hidden carriers, capped at 256. Each test that does not test Sable's own tracking says
 * Sable counts the player as on no ship ({@link Aboard#trackedBy}), so the case under test is the only way onto the grid.
 */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class GridGameTests {
    private GridGameTests() {}

    private static final ResourceLocation CHEST = BuiltInRegistries.BLOCK.getKey(Blocks.CHEST);
    private static final ResourceLocation JUKEBOX = BuiltInRegistries.BLOCK.getKey(Blocks.JUKEBOX);

    private static ServerLevel space(GameTestHelper helper) {
        return helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
    }

    /** Runs {@code body} with Sable saying {@code says} for {@code player} (every other body as Sable says), then puts Sable's answer back. */
    private static void withSable(Player player, @Nullable SubLevel says, Runnable body) {
        Function<Player, SubLevel> sables = Aboard.trackedBy;
        Aboard.trackedBy = who -> who == player ? says : sables.apply(who);
        try {
            body.run();
        } finally {
            Aboard.trackedBy = sables;
        }
    }

    private static Set<ResourceLocation> blocks(GridRows.Rows rows) {
        Set<ResourceLocation> blocks = new TreeSet<>();
        rows.rows().forEach(row -> blocks.add(row.block()));
        return blocks;
    }

    private static ResourceLocation id(net.minecraft.world.level.block.Block block) {
        return BuiltInRegistries.BLOCK.getKey(block);
    }

    /**
     * Builds the {@link TestGrids} deck at {@code pos} with a player held on it, then runs {@code body} with Sable counting the player as
     * on no ship, and tidies up.
     */
    private static void heldOnTheDeck(GameTestHelper helper, BlockPos pos, Body body) {
        ServerLevel space = space(helper);
        NaniteGameTests.inEntityTickingArea(helper, space, pos, 2, () -> {
            TestGrids.Grid grid = TestGrids.build(space, pos);
            helper.runAfterDelay(5, () -> {
                Vec3 at = grid.deck().world(grid.deck().local(1.0, 0.0, 1.0));
                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.x, at.y, at.z);
                try {
                    Holds.hold(player, grid.deck().ship(), Direction.UP, HeldDecks.PULL);
                    withSable(player, null, () -> body.run(space, grid, player));
                } finally {
                    Holds.release(player);
                    TestPlayers.remove(player);
                    grid.remove(space);
                }
                helper.succeed();
            });
        });
    }

    @FunctionalInterface
    private interface Body {
        void run(ServerLevel space, TestGrids.Grid grid, ServerPlayer player);
    }

    /** The deck's grid lists its Gravity Generator, chest and Relay, and none of the wired plates, conduit or lamp of its hull. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aDecksGridListsItsMachinesNotItsPlates(GameTestHelper helper) {
        heldOnTheDeck(helper, new BlockPos(731_000, 230, 3_000), (space, grid, player) -> {
            Grids.GridRef ref = Grids.of(player);
            helper.assertTrue(ref != null && ref.ship() == grid.deck().ship(), "a player held on the deck has the grid " + ref + ", not the deck");
            GridCensus.Look look = GridCensus.of(ref);
            Set<ResourceLocation> listed = blocks(look.rows());
            helper.assertTrue(listed.contains(id(ModBlocks.GRAVITY_GENERATOR.get())) && listed.contains(CHEST)
                    && listed.contains(id(ModBlocks.RELAY.get())), "the deck's grid does not list its generator, chest and relay: " + listed);
            for (var hidden : List.of(ModBlocks.WIRED_HULL_PLATE.get(), ModBlocks.WIRED_CONDUIT.get(), ModBlocks.HULL_LAMP.get())) {
                helper.assertFalse(listed.contains(id(hidden)), "the deck's grid lists a " + id(hidden) + ": " + listed);
            }
            helper.assertTrue(look.seen() > look.rows().rows().size(), "the census saw no hidden block entity: " + look);
            helper.assertTrue(look.rows().cut() == 0, "a grid of a few rows was cut: " + look);
        });
    }

    /** A vanilla Jukebox the GameTest pack adds to {@code #void_reclaimer:control_panel_hidden} is hidden from the grid; a chest is not. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aBlockADatapackTagsHiddenIsNotListed(GameTestHelper helper) {
        heldOnTheDeck(helper, new BlockPos(732_000, 230, 3_000), (space, grid, player) -> {
            helper.assertTrue(Blocks.JUKEBOX.defaultBlockState().is(ModBlocks.CONTROL_PANEL_HIDDEN), "the GameTest pack does not tag the jukebox hidden");
            boolean aboard = com.voidreclaimer.ship.Ships.entitiesOf(space, grid.deck().ship()).stream()
                    .anyMatch(entity -> entity.getBlockState().is(Blocks.JUKEBOX));
            helper.assertTrue(aboard, "the deck has no jukebox to hide");
            Set<ResourceLocation> listed = blocks(GridCensus.of(Grids.of(player)).rows());
            helper.assertFalse(listed.contains(JUKEBOX), "the jukebox a datapack tags hidden is listed: " + listed);
            helper.assertTrue(listed.contains(CHEST), "the chest is not listed: " + listed);
        });
    }

    /** Asking for the grid and its rows loads no chunk: the level holds as many as before, and a chunk off the deck stays unloaded. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aGridsCensusLoadsNoChunk(GameTestHelper helper) {
        BlockPos pos = new BlockPos(733_000, 230, 3_000);
        heldOnTheDeck(helper, pos, (space, grid, player) -> {
            ChunkPos far = new ChunkPos(new BlockPos(pos.getX() + 640, pos.getY(), pos.getZ() + 640));
            helper.assertFalse(space.getChunkSource().hasChunk(far.x, far.z), "the far chunk was loaded before the census");
            int before = space.getChunkSource().getLoadedChunksCount();
            GridCensus.Look look = GridCensus.of(space, Grids.of(player).ship(), 0);
            int after = space.getChunkSource().getLoadedChunksCount();
            helper.assertFalse(space.getChunkSource().hasChunk(far.x, far.z), "the census loaded the far chunk");
            helper.assertTrue(after == before, "the census loaded " + (after - before) + " chunks");
            helper.assertTrue(!look.rows().rows().isEmpty(), "the census listed nothing: " + look);
        });
    }

    /** A Helm seat's rider has the Helm's ship as its grid, and the Helm is one of its rows. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aHelmSeatsRiderHasTheHelmsShipAsItsGrid(GameTestHelper helper) {
        BlockPos pos = new BlockPos(734_000, 200, 13_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = space(helper);
        AeronauticsGameTests.helmShip(helper, pos, log -> helper.runAfterDelay(1, () -> {
            AeronauticsGameTests.nameShip(server, space, pos);
            var ship = StationGameTests.shipNamed(space, "vr_test_" + pos.getX());
            ServerPlayer player = AeronauticsGameTests.pilot(helper, space, pos, com.voidreclaimer.ship.PilotInput.NONE);
            try {
                helper.assertTrue(player.getVehicle() instanceof HelmSeat, "the pilot rides " + player.getVehicle() + ", not a Helm's seat");
                withSable(player, null, () -> {
                    Grids.GridRef ref = Grids.of(player);
                    helper.assertTrue(ref != null && ref.ship() == ship, "a Helm seat's rider has the grid " + ref + ", not the Helm's ship");
                    Set<ResourceLocation> listed = blocks(GridCensus.of(ref).rows());
                    helper.assertTrue(listed.contains(id(ModBlocks.HELM.get())), "the Helm's ship does not list its Helm: " + listed);
                });
            } finally {
                player.stopRiding();
                TestPlayers.remove(player);
                AeronauticsGameTests.removeShip(server, space, pos);
            }
            helper.succeed();
        }));
    }

    /** A ship Sable still counts the player as on, further off than {@code flight.shipFrameRange}, is no grid; within it, it is. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aShipSableCountsThePlayerOnPastTheRangeIsNoGrid(GameTestHelper helper) {
        BlockPos pos = new BlockPos(735_000, 230, 3_000);
        ServerLevel space = space(helper);
        NaniteGameTests.inEntityTickingArea(helper, space, pos, 2, () -> {
            TestGrids.Grid grid = TestGrids.build(space, pos);
            helper.runAfterDelay(5, () -> {
                double range = com.voidreclaimer.Config.SHIP_FRAME_RANGE.get();
                Vec3 middle = grid.deck().world(grid.deck().local(0.0, 0.0, 0.0));
                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, middle.x + 4.0 + range * 0.5, middle.y + 1.0, middle.z);
                try {
                    withSable(player, grid.deck().ship(), () -> {
                        Grids.GridRef near = Grids.of(player);
                        helper.assertTrue(near != null && near.ship() == grid.deck().ship(), "a ship Sable counts the player on, within range, is not its grid");
                        player.setPos(middle.x + 4.0 + range + 40.0, middle.y + 1.0, middle.z);
                        helper.assertTrue(Grids.of(player) == null, "a ship " + (range + 40) + " blocks off is the player's grid because Sable counts it on it");
                    });
                } finally {
                    TestPlayers.remove(player);
                    grid.remove(space);
                }
                helper.succeed();
            });
        });
    }

    /** A loose rock is no grid, even held on it: a rock the ship holds is listed with the ship's rows instead (grid-held-rocks). */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aLooseRockIsNoGrid(GameTestHelper helper) {
        heldOnTheDeck(helper, new BlockPos(736_000, 230, 3_000), (space, grid, player) -> {
            helper.assertTrue(Grids.of(player) != null, "the deck is no grid before it is a rock");
            grid.deck().ship().setName(AsteroidTugBlockEntity.ROCK_NAME);
            helper.assertTrue(Grids.of(player) == null, "a loose rock is the grid of a player held on it");
        });
    }

    /**
     * A player driving a linked shell is at the shell, so its grid is the shell's ship (the owner's answer {@code cp-shell-grid}): linked
     * into a Mech shell standing on the deck, the player's grid is the deck, and was none before.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aPlayerDrivingALinkedShellHasTheShellsShipAsItsGrid(GameTestHelper helper) {
        BlockPos pos = new BlockPos(737_000, 230, 3_000);
        ServerLevel space = space(helper);
        NaniteGameTests.inEntityTickingArea(helper, space, pos, 2, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 20, pos.getZ() + 0.5);
            TestGrids.Grid grid = TestGrids.build(space, pos);
            BodyHost[] shell = new BodyHost[1];
            Runnable tidy = () -> {
                Holds.release(player);
                if (shell[0] != null && !shell[0].isRemoved()) {
                    shell[0].discard();
                }
                grid.remove(space);
                player.setData(ModAttachments.LINK, LinkState.NONE);
                TestPlayers.remove(player);
            };
            helper.startSequence()
                    .thenIdle(5)
                    .thenExecute(() -> {
                        Vec3 at = grid.deck().world(grid.deck().local(1.0, 0.0, 1.0));
                        shell[0] = BodyHost.spawn(space, at, HostRole.SHELL, Bodies.preset(BuiltinBodies.MECH), player.getUUID());
                        shell[0].setDeltaMovement(ShipMotion.speedAt(space, grid.deck().ship(), at));
                        Holds.standOn(shell[0], grid.deck().ship(), Direction.UP);
                    })
                    .thenIdle(10)
                    .thenExecute(() -> {
                        try {
                            withSable(player, null, () -> helper.assertTrue(Grids.of(player) == null, "the player off the deck has a grid before the link"));
                            Vec3 stood = shell[0].position();
                            Links.Result linked = Links.link(player, shell[0]);
                            helper.assertTrue(linked == Links.Result.LINKED, "the link failed: " + linked);
                            helper.assertTrue(player.position().distanceTo(stood) < 1.0,
                                    "the player driving the shell is at " + player.position() + ", not where the shell stood, " + stood);
                            Grids.GridRef ref = Grids.of(player);
                            helper.assertTrue(ref != null && ref.ship() == grid.deck().ship(),
                                    "a player driving a shell on the deck has the grid " + ref + ", not the deck");
                        } finally {
                            tidy.run();
                        }
                    })
                    .thenSucceed();
        });
    }

    /**
     * A grid lists at most 256 rows and says how many more it cut (the owner's answer {@code cp-grid-cap}): a deck carrying 289 barrels
     * and a strip of 17 wired plates lists 256 barrels and cuts 33; the hidden plates take no row and are not counted as cut.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aGridListsAtMost256RowsAndCountsTheCut(GameTestHelper helper) {
        BlockPos pos = new BlockPos(738_000, 230, 3_000);
        ServerLevel space = space(helper);
        int half = 8;
        NaniteGameTests.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, half, new Quaterniond(), (level, top) -> {
                for (int x = -half; x <= half; x++) {
                    level.setBlock(top.offset(x, -1, half), ModBlocks.WIRED_HULL_PLATE.get().defaultBlockState(), 3);
                    for (int z = -half; z <= half; z++) {
                        level.setBlock(top.offset(x, 0, z), Blocks.BARREL.defaultBlockState(), 3);
                    }
                }
            });
            helper.runAfterDelay(5, () -> {
                try {
                    GridCensus.Look look = GridCensus.of(space, deck.ship(), 0);
                    helper.assertTrue(look.seen() == 289 + 17, "the census saw " + look.seen() + " block entities, not 289 barrels and 17 plates");
                    helper.assertTrue(look.rows().rows().size() == GridRows.CAP && GridRows.CAP == 256, "the grid lists " + look.rows().rows().size() + " rows, not 256");
                    helper.assertTrue(look.rows().cut() == 33, "the grid cut " + look.rows().cut() + " rows, not the 33 barrels past 256");
                    helper.assertTrue(look.rows().rows().stream().allMatch(row -> row.block().equals(id(Blocks.BARREL))),
                            "a hidden plate took a row: " + blocks(look.rows()));
                } finally {
                    deck.remove(space);
                }
                helper.succeed();
            });
        });
    }

    private static Set<ResourceLocation> blocks(List<GridRow> rows) {
        Set<ResourceLocation> blocks = new TreeSet<>();
        rows.forEach(row -> blocks.add(row.block()));
        return blocks;
    }

    /** A second test player beside {@code player}, with {@code tags}, on the same grid (asked for by the grid, not by its own place). */
    private static ServerPlayer beside(GameTestHelper helper, ServerPlayer player, String... tags) {
        ServerPlayer other = TestPlayers.survivalInDeepSpace(helper, player.getX(), player.getY(), player.getZ());
        for (String tag : tags) {
            other.addTag(tag);
        }
        return other;
    }

    /**
     * A {@code GridGatherEvent} listener drops a row and adds one for its tagged player ({@link TestEventListeners#GRID_EDIT}): the
     * player's rows lose the deck's chest and gain the listener's row, the grid is the deck, a ship in deep space (a station once the
     * deck is marked one), and the census the next ask is given still lists the chest.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aGridGatherListenerAddsAndDropsRowsForItsPlayer(GameTestHelper helper) {
        heldOnTheDeck(helper, new BlockPos(739_000, 230, 3_000), (space, grid, player) -> {
            ServerPlayer tagged = beside(helper, player, TestEventListeners.GRID_EDIT);
            try {
                Grids.GridRef ref = Grids.of(player);
                GridCensus.Gathered gathered = GridCensus.gather(tagged, ref);
                Set<ResourceLocation> listed = blocks(gathered.rows());
                helper.assertFalse(listed.contains(CHEST), "the listener dropped the chest, but it is listed: " + listed);
                helper.assertTrue(listed.contains(id(ModBlocks.GRAVITY_GENERATOR.get())), "the generator went with the chest: " + listed);
                List<GridRow> added = gathered.rows().stream().filter(row -> row.kind().equals(TestEventListeners.GRID_ADDED)).toList();
                helper.assertTrue(added.size() == 1 && added.get(0).place().pos().equals(tagged.blockPosition()),
                        "the listener's one row is not listed at the player: " + added);
                helper.assertTrue(gathered.rows().stream().filter(row -> !row.kind().equals(TestEventListeners.GRID_ADDED))
                        .allMatch(row -> row.kind().equals(GridRow.BLOCK) && row.place().dimension() == space.dimension()),
                        "a census row is not a block row in deep space: " + gathered.rows());
                helper.assertTrue(gathered.grid().kind().equals(GridInfo.SHIP) && gathered.grid().dimension() == space.dimension()
                        && gathered.grid().name().equals(java.util.Optional.ofNullable(grid.deck().ship().getName())),
                        "the grid is not the deck, a ship in deep space: " + gathered.grid());
                helper.assertTrue(blocks(GridCensus.of(ref).rows()).contains(CHEST), "the listener took the chest out of the shared census");
                com.voidreclaimer.station.StationAssembly.mark(grid.deck().ship(), new com.voidreclaimer.station.StationCoreBlockEntity(
                        BlockPos.ZERO, ModBlocks.STATION_CORE.get().defaultBlockState()));
                helper.assertTrue(GridCensus.gather(tagged, ref).grid().kind().equals(GridInfo.STATION),
                        "a deck marked a station is not a station's grid");
            } finally {
                TestPlayers.remove(tagged);
            }
        });
    }

    /**
     * In the same tick, a tagged player's listener changes nothing for an untagged one: the untagged player is listed the census's rows,
     * in its order, as block rows at their places, with no row added.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void anUntaggedPlayersGridRowsAreUnchangedInTheSameTick(GameTestHelper helper) {
        heldOnTheDeck(helper, new BlockPos(740_000, 230, 3_000), (space, grid, player) -> {
            ServerPlayer tagged = beside(helper, player, TestEventListeners.GRID_EDIT, TestEventListeners.GRID_FLOOD);
            try {
                Grids.GridRef ref = Grids.of(player);
                long tick = space.getGameTime();
                GridCensus.Gathered theirs = GridCensus.gather(tagged, ref);
                GridCensus.Gathered mine = GridCensus.gather(player, ref);
                helper.assertTrue(space.getGameTime() == tick, "the two asks were not in one tick");
                helper.assertFalse(blocks(theirs.rows()).contains(CHEST), "the tagged player's listener did not run");
                GridCensus.Look look = GridCensus.of(ref);
                List<GridRow> census = look.rows().rows().stream().map(row -> GridRow.block(net.minecraft.core.GlobalPos.of(space.dimension(), row.pos()),
                        row.block())).toList();
                helper.assertTrue(mine.rows().equals(census), "the untagged player's rows are not the census's: " + mine.rows() + " vs " + census);
                helper.assertTrue(mine.cut() == look.rows().cut(), "the untagged player's cut is " + mine.cut() + ", not the census's");
                helper.assertTrue(blocks(mine.rows()).contains(CHEST), "the untagged player lost the chest: " + blocks(mine.rows()));
            } finally {
                TestPlayers.remove(tagged);
            }
        });
    }

    /**
     * Rows a listener adds past the grid's 256 are cut and counted (the owner's answer {@code cp-grid-cap}), and a null it adds is left
     * out: the deck's few rows and 300 more list 256, with the rest counted as cut.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void rowsAListenerAddsPastTheCapAreCutAndCounted(GameTestHelper helper) {
        heldOnTheDeck(helper, new BlockPos(741_000, 230, 3_000), (space, grid, player) -> {
            ServerPlayer tagged = beside(helper, player, TestEventListeners.GRID_FLOOD);
            try {
                Grids.GridRef ref = Grids.of(player);
                int census = GridCensus.of(ref).rows().rows().size();
                GridCensus.Gathered gathered = GridCensus.gather(tagged, ref);
                int all = census + TestEventListeners.GRID_FLOOD_ROWS;
                helper.assertTrue(gathered.rows().size() == GridRows.CAP, "the player is listed " + gathered.rows().size() + " rows, not 256");
                helper.assertTrue(gathered.cut() == all - GridRows.CAP, "the cut is " + gathered.cut() + ", not the " + (all - GridRows.CAP)
                        + " rows past 256 of " + all);
                helper.assertTrue(gathered.rows().stream().noneMatch(java.util.Objects::isNull), "a null row is listed");
                helper.assertTrue(gathered.rows().subList(0, census).stream().allMatch(row -> row.kind().equals(GridRow.BLOCK)),
                        "the census's own rows did not come first");
            } finally {
                TestPlayers.remove(tagged);
            }
        });
    }
}
