package com.voidreclaimer.gametest.control;

import com.voidreclaimer.Config;
import com.voidreclaimer.api.control.GridInfo;
import com.voidreclaimer.api.control.GridRow;
import com.voidreclaimer.api.event.GridGatherEvent;
import com.voidreclaimer.control.BlockIdentity;
import com.voidreclaimer.control.BlockNames;
import com.voidreclaimer.control.BlockReadouts;
import com.voidreclaimer.control.ControlRows;
import com.voidreclaimer.control.GridCensus;
import com.voidreclaimer.control.Grids;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestGrids;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.ships.AeronauticsGameTests;
import com.voidreclaimer.link.FarScreenPlaces;
import com.voidreclaimer.link.FarScreenRow;
import com.voidreclaimer.link.FarScreens;
import com.voidreclaimer.link.Signal;
import com.voidreclaimer.network.AskControlRowsPayload;
import com.voidreclaimer.network.ControlRowsPayload;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.Aboard;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.station.GravityGeneratorBlockEntity;
import com.voidreclaimer.space.GravityMode;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.space.hold.Holds;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Control tab's rows on their own payloads ({@code control-rows-payload}): {@link AskControlRowsPayload} is answered with a {@link
 * ControlRowsPayload} built by {@link ControlRows}, the grid's section first and the far screens list's after, a place on both listed in the
 * grid's only; a row aboard a ship that is not loaded says so and loads nothing; a spectator is sent no section; asks are answered at most
 * once in {@link AskControlRowsPayload#ANSWER_TICKS} ticks. A loaded block row carries its own name and lines of state ({@code
 * control-rows-state}) and its settings shown now, in row order ({@code control-setting-rows}). In the Aeronautics suite, as its decks are
 * Sable ships.
 */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class ControlRowsGameTests {
    private ControlRowsGameTests() {}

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

    /**
     * Builds the {@link TestGrids} deck at {@code pos} with a player held on it and an empty far list, then runs {@code body} with Sable
     * counting the player as on no ship (the deck is its grid by the held rule), and tidies up.
     */
    private static void heldOnTheDeck(GameTestHelper helper, BlockPos pos, Body body) {
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            TestGrids.Grid grid = TestGrids.build(space, pos);
            helper.runAfterDelay(5, () -> {
                Vec3 at = grid.deck().world(grid.deck().local(1.0, 0.0, 1.0));
                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.x, at.y, at.z);
                player.setData(ModAttachments.FAR_SCREENS, FarScreens.NONE);
                try {
                    Holds.hold(player, grid.deck().ship(), Direction.UP, HeldDecks.PULL);
                    withSable(player, null, () -> body.run(space, grid, player));
                } finally {
                    Holds.release(player);
                    player.setData(ModAttachments.FAR_SCREENS, FarScreens.NONE);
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

    /** {@code player}'s one answer to one ask, as the client is sent it. */
    private static ControlRowsPayload asked(GameTestHelper helper, ServerPlayer player) {
        TestPlayers.Recorder got = TestPlayers.record(player, ControlRowsPayload.TYPE);
        AskControlRowsPayload.ask(player);
        helper.assertTrue(got.count(ControlRowsPayload.class) == 1, "one ask was answered " + got.count(ControlRowsPayload.class) + " times");
        return got.all(ControlRowsPayload.class).get(0);
    }

    @Nullable
    private static ControlRowsPayload.Row rowAt(ControlRowsPayload.Section section, GlobalPos place) {
        return section.rows().stream().filter(row -> row.place().equals(place)).findFirst().orElse(null);
    }

    /**
     * The answer holds the deck's rows, as the grid's census lists them, in their order, under the deck's grid, and then the player's far
     * screens list as the Remote section; the deck's Gravity Generator, on both, is listed in the grid's section only, and a Probe
     * Launcher in the world only in Remote, with its kind. Every row is read where it stands.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theAnswerHoldsTheDecksRowsAndThePlayersFarRows(GameTestHelper helper) {
        BlockPos pos = new BlockPos(795_000, 230, 3_000);
        heldOnTheDeck(helper, pos, (space, grid, player) -> {
            BlockPos launcherPos = pos.offset(0, 0, -12);
            space.setBlock(launcherPos, Blocks.AIR.defaultBlockState(), 3);
            space.setBlock(launcherPos, ModBlocks.PROBE_LAUNCHER.get().defaultBlockState(), 3);
            try {
                Grids.GridRef ref = Grids.of(player);
                helper.assertTrue(ref != null && ref.ship() == grid.deck().ship(), "a player held on the deck has the grid " + ref);
                List<GridRow> census = GridCensus.gather(player, ref).rows();
                GlobalPos generator = census.stream().filter(row -> row.block().equals(BuiltInRegistries.BLOCK.getKey(ModBlocks.GRAVITY_GENERATOR.get())))
                        .map(GridRow::place).findFirst().orElse(null);
                helper.assertTrue(generator != null, "the deck's census lists no Gravity Generator: " + census);
                GlobalPos launcher = GlobalPos.of(space.dimension(), launcherPos);
                FarScreenPlaces.note(player, generator);
                FarScreenPlaces.note(player, launcher);

                ControlRowsPayload answer = asked(helper, player);
                helper.assertTrue(answer.sections().size() == 2, "the answer is not the grid and Remote: " + answer.sections());
                ControlRowsPayload.Section deck = answer.sections().get(0);
                ControlRowsPayload.Section remote = answer.sections().get(1);
                helper.assertTrue(deck.kind().equals(GridInfo.SHIP) && remote.kind().equals(ControlRowsPayload.REMOTE),
                        "the sections are " + deck.kind() + " and " + remote.kind());
                helper.assertTrue(deck.rows().stream().map(ControlRowsPayload.Row::place).toList().equals(census.stream().map(GridRow::place).toList()),
                        "the grid's section is not the census's rows in their order: " + deck.rows() + " against " + census);
                for (int i = 0; i < census.size(); i++) {
                    helper.assertTrue(deck.rows().get(i).block().equals(Optional.of(census.get(i).block()))
                            && deck.rows().get(i).kind().equals(GridRow.BLOCK), "the grid's row " + i + " is not its block's: " + deck.rows().get(i));
                }
                helper.assertTrue(deck.cut() == 0, "a deck of a few rows was cut " + deck.cut());
                ControlRowsPayload.Row onDeck = rowAt(deck, generator);
                helper.assertTrue(onDeck != null && !onDeck.status().equals(FarScreenRow.NOT_LOADED) && onDeck.distance() >= 0,
                        "the deck's generator is not read where it stands: " + onDeck);
                helper.assertTrue(rowAt(remote, generator) == null, "the generator, on the grid and the far list, is in Remote too: " + remote.rows());
                ControlRowsPayload.Row far = rowAt(remote, launcher);
                helper.assertTrue(remote.rows().size() == 1 && far != null
                        && far.block().equals(Optional.of(BuiltInRegistries.BLOCK.getKey(ModBlocks.PROBE_LAUNCHER.get())))
                        && far.kind().equals(GridRow.BLOCK)
                        && Math.abs(far.distance() - Vec3.atCenterOf(launcherPos).distanceTo(player.position())) < 1e-6,
                        "Remote is not the launcher alone, at its distance: " + remote.rows());
            } finally {
                space.removeBlock(launcherPos, false);
            }
        });
    }

    /**
     * A row an addon's {@code GridGatherEvent} listener adds is sent with its own kind and block, and only a block row of ours stands for
     * its place: a far machine at the place of the addon's row stays in Remote, a row of ours.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void anAddonsRowKeepsItsKindAndLeavesAFarMachineInRemote(GameTestHelper helper) {
        heldOnTheDeck(helper, new BlockPos(799_000, 230, 3_000), (space, grid, player) -> {
            BlockPos at = player.blockPosition();
            space.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
            space.setBlock(at, ModBlocks.PROBE_LAUNCHER.get().defaultBlockState(), 3);
            try {
                player.addTag(TestEventListeners.GRID_EDIT);
                GlobalPos launcher = GlobalPos.of(space.dimension(), at);
                FarScreenPlaces.note(player, launcher);
                ControlRowsPayload answer = ControlRows.of(player);
                helper.assertTrue(answer.sections().size() == 2, "the answer is not the grid and Remote: " + answer.sections());
                ControlRowsPayload.Row added = rowAt(answer.sections().get(0), launcher);
                helper.assertTrue(added != null && added.kind().equals(TestEventListeners.GRID_ADDED)
                        && added.block().equals(Optional.of(BuiltInRegistries.BLOCK.getKey(Blocks.BELL))),
                        "the listener's row is not sent with its own kind and block: " + added);
                ControlRowsPayload.Row far = rowAt(answer.sections().get(1), launcher);
                helper.assertTrue(far != null && far.kind().equals(GridRow.BLOCK),
                        "the launcher at the listener's row left Remote, or is not a block row: " + answer.sections().get(1).rows());
            } finally {
                player.removeTag(TestEventListeners.GRID_EDIT);
                space.removeBlock(at, false);
            }
        });
    }

    /**
     * A row aboard a ship that is not loaded (a place in Sable's plots whose chunk is not loaded, with no ship there now) says {@code
     * not_loaded}, at no distance, and asking loads nothing: neither that chunk nor a far machine's in the world is loaded, and the level
     * holds as many chunks as before.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aRowAboardAShipNotLoadedIsNotLoadedAndLoadsNothing(GameTestHelper helper) {
        heldOnTheDeck(helper, new BlockPos(796_000, 230, 3_000), (space, grid, player) -> {
            BlockPos aboard = GridCensus.gather(player, Grids.of(player)).rows().get(0).place().pos();
            BlockPos away = unloadedPlot(space, aboard);
            helper.assertTrue(away != null, "no place in the plots near " + aboard + " has its chunk unloaded");
            ChunkPos chunk = new ChunkPos(away);
            GlobalPos place = GlobalPos.of(space.dimension(), away);
            // A machine in the world whose chunk is not loaded either: asking must not load it.
            BlockPos far = new BlockPos(796_000, 80, 900_000);
            ChunkPos farChunk = new ChunkPos(far);
            helper.assertFalse(space.getChunkSource().hasChunk(farChunk.x, farChunk.z), "the far chunk was loaded before the ask");
            FarScreenPlaces.note(player, place);
            FarScreenPlaces.note(player, GlobalPos.of(space.dimension(), far));
            int before = space.getChunkSource().getLoadedChunksCount();
            ControlRowsPayload answer = asked(helper, player);
            int after = space.getChunkSource().getLoadedChunksCount();
            helper.assertFalse(space.getChunkSource().hasChunk(chunk.x, chunk.z), "the answer loaded the unloaded ship's chunk");
            helper.assertFalse(space.getChunkSource().hasChunk(farChunk.x, farChunk.z), "the answer loaded the far machine's chunk");
            helper.assertTrue(after == before, "the answer loaded " + (after - before) + " chunks");
            ControlRowsPayload.Section remote = answer.sections().get(answer.sections().size() - 1);
            ControlRowsPayload.Row row = rowAt(remote, place);
            helper.assertTrue(row != null && row.status().equals(FarScreenRow.NOT_LOADED) && row.distance() == FarScreenRow.NOT_HERE
                    && row.strength() == 0f, "the row aboard a ship not loaded says " + row);
        });
    }

    /** The place of the first row of {@code player}'s grid census whose block is {@code block}; fails the test when there is none. */
    private static GlobalPos censusPlace(GameTestHelper helper, ServerPlayer player, net.minecraft.world.level.block.Block block) {
        List<GridRow> census = GridCensus.gather(player, Grids.of(player)).rows();
        GlobalPos place = census.stream().filter(row -> row.block().equals(BuiltInRegistries.BLOCK.getKey(block))).map(GridRow::place).findFirst()
                .orElse(null);
        helper.assertTrue(place != null, "the deck's census lists no " + block + ": " + census);
        return place;
    }

    /**
     * A mapped machine's row carries the lines its readout reads for that block, its title left out (the Gravity Generator on the deck); an
     * unmapped block with no energy or fluid (the deck's chest) carries none.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aMappedMachinesRowCarriesItsLinesAndAnUnmappedOneNone(GameTestHelper helper) {
        heldOnTheDeck(helper, new BlockPos(800_000, 230, 3_000), (space, grid, player) -> {
            GlobalPos generator = censusPlace(helper, player, ModBlocks.GRAVITY_GENERATOR.get());
            GlobalPos chest = censusPlace(helper, player, Blocks.CHEST);
            List<String> expected = BlockReadouts.rowLines(space, generator.pos());
            helper.assertFalse(expected.isEmpty(), "the Gravity Generator reads no lines of its own");
            ControlRowsPayload.Section deck = asked(helper, player).sections().get(0);
            ControlRowsPayload.Row machine = rowAt(deck, generator);
            helper.assertTrue(machine != null && machine.lines().equals(expected),
                    "the generator's row does not carry its lines " + expected + ": " + machine);
            ControlRowsPayload.Row unmapped = rowAt(deck, chest);
            helper.assertTrue(unmapped != null && unmapped.lines().isEmpty(), "the chest's row carries lines: " + unmapped);
        });
    }

    /** A block renamed through {@link BlockNames} (the deck's chest) carries its name; a block with no name of its own carries none. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aBlockRenamedThroughBlockNamesCarriesItsName(GameTestHelper helper) {
        heldOnTheDeck(helper, new BlockPos(801_000, 230, 3_000), (space, grid, player) -> {
            GlobalPos chest = censusPlace(helper, player, Blocks.CHEST);
            GlobalPos relay = censusPlace(helper, player, ModBlocks.RELAY.get());
            helper.assertTrue(BlockNames.rename(space.getBlockEntity(chest.pos()), "Ore bin", player), "the chest was not renamed");
            ControlRowsPayload.Section deck = asked(helper, player).sections().get(0);
            ControlRowsPayload.Row named = rowAt(deck, chest);
            helper.assertTrue(named != null && named.name().equals(Optional.of("Ore bin")), "the chest's row does not carry its name: " + named);
            ControlRowsPayload.Row plain = rowAt(deck, relay);
            helper.assertTrue(plain != null && plain.name().isEmpty(), "the Relay's row carries a name: " + plain);
        });
    }

    /**
     * A block whose block entity already has a stable id ({@link BlockIdentity#idOf}, as a pin gives it; the deck's chest) carries it; a
     * block with none (the deck's Relay) carries none, and the answer gives it none ({@code control-rows-ids}).
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aRowCarriesItsBlocksIdOnlyWhenItHasOne(GameTestHelper helper) {
        heldOnTheDeck(helper, new BlockPos(807_000, 230, 3_000), (space, grid, player) -> {
            GlobalPos chest = censusPlace(helper, player, Blocks.CHEST);
            GlobalPos relay = censusPlace(helper, player, ModBlocks.RELAY.get());
            Optional<UUID> given = BlockIdentity.idOf(space.getBlockEntity(chest.pos()));
            helper.assertTrue(given.isPresent(), "the chest took no id");
            ControlRowsPayload.Section deck = asked(helper, player).sections().get(0);
            ControlRowsPayload.Row held = rowAt(deck, chest);
            helper.assertTrue(held != null && held.id().equals(given), "the chest's row does not carry its id " + given + ": " + held);
            ControlRowsPayload.Row plain = rowAt(deck, relay);
            helper.assertTrue(plain != null && plain.id().isEmpty(), "the Relay's row carries an id: " + plain);
            helper.assertTrue(BlockIdentity.existing(space.getBlockEntity(relay.pos())).isEmpty(), "asking for the rows gave the Relay an id");
        });
    }

    /**
     * A {@code not_loaded} row (a place in Sable's plots whose chunk is not loaded) and a far machine's row in a world chunk that is not
     * loaded carry neither a name nor lines, and reading them loads neither chunk.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aNotLoadedRowReadsNothingAndLoadsNothing(GameTestHelper helper) {
        heldOnTheDeck(helper, new BlockPos(802_000, 230, 3_000), (space, grid, player) -> {
            BlockPos away = unloadedPlot(space, censusPlace(helper, player, Blocks.CHEST).pos());
            helper.assertTrue(away != null, "no place in the plots has its chunk unloaded");
            BlockPos far = new BlockPos(802_000, 80, 900_000);
            GlobalPos plotPlace = GlobalPos.of(space.dimension(), away);
            GlobalPos farPlace = GlobalPos.of(space.dimension(), far);
            FarScreenPlaces.note(player, plotPlace);
            FarScreenPlaces.note(player, farPlace);
            int before = space.getChunkSource().getLoadedChunksCount();
            ControlRowsPayload.Section remote = asked(helper, player).sections().get(1);
            helper.assertTrue(space.getChunkSource().getLoadedChunksCount() == before, "the answer loaded a chunk");
            helper.assertFalse(space.getChunkSource().hasChunk(far.getX() >> 4, far.getZ() >> 4), "the answer loaded the far machine's chunk");
            ControlRowsPayload.Row plot = rowAt(remote, plotPlace);
            helper.assertTrue(plot != null && plot.status().equals(FarScreenRow.NOT_LOADED) && plot.name().isEmpty() && plot.lines().isEmpty(),
                    "the row not loaded reads something: " + plot);
            ControlRowsPayload.Row world = rowAt(remote, farPlace);
            helper.assertTrue(world != null && world.name().isEmpty() && world.lines().isEmpty(), "the unloaded far row reads something: " + world);
        });
    }

    /** One ask costs one census of the grid ({@code GridGatherEvent} once) and one read of the body's signal, however many rows it has. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void oneAskCostsOneCensusAndOneSignalRead(GameTestHelper helper) {
        heldOnTheDeck(helper, new BlockPos(803_000, 230, 3_000), (space, grid, player) -> {
            FarScreenPlaces.note(player, GlobalPos.of(space.dimension(), new BlockPos(803_000, 80, 900_000)));
            FarScreenPlaces.note(player, GlobalPos.of(space.dimension(), new BlockPos(803_000, 80, 901_000)));
            int[] gathers = {0};
            java.util.function.Consumer<GridGatherEvent> count = event -> {
                if (event.getPlayer() == player) {
                    gathers[0]++;
                }
            };
            NeoForge.EVENT_BUS.addListener(count);
            try {
                long reads = Signal.bodyReads;
                ControlRowsPayload answer = asked(helper, player);
                helper.assertTrue(answer.sections().get(0).rows().size() > 1 && answer.sections().get(1).rows().size() == 2,
                        "the answer is not several rows in each section: " + answer.sections());
                helper.assertTrue(gathers[0] == 1, "one ask took " + gathers[0] + " censuses");
                helper.assertTrue(Signal.bodyReads - reads == 1, "one ask read the body's signal " + (Signal.bodyReads - reads) + " times");
            } finally {
                NeoForge.EVENT_BUS.unregister(count);
            }
        });
    }

    /** A place in Sable's plots of {@code level}, some plots from {@code from}, whose chunk is not loaded and holds no ship now; or null. */
    @Nullable
    private static BlockPos unloadedPlot(ServerLevel level, BlockPos from) {
        SubLevelContainer container = SubLevelContainer.getContainer(level);
        int plot = 16 << container.getLogPlotSize();
        for (int k = 3; k < 64; k++) {
            for (BlockPos at : List.of(from.offset(k * plot, 0, 0), from.offset(0, 0, k * plot), from.offset(-k * plot, 0, 0), from.offset(0, 0, -k * plot))) {
                ChunkPos chunk = new ChunkPos(at);
                if (Ships.inPlots(level, at) && !level.getChunkSource().hasChunk(chunk.x, chunk.z)) {
                    return at;
                }
            }
        }
        return null;
    }

    /**
     * A spectator is sent no section at all, even held on a grid with machines on its far list, so a tab that asked is never left waiting
     * and shows none of them; the same player, playing, is sent its grid and Remote.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aSpectatorIsSentNoSection(GameTestHelper helper) {
        heldOnTheDeck(helper, new BlockPos(797_000, 230, 3_000), (space, grid, player) -> {
            FarScreenPlaces.note(player, GlobalPos.of(space.dimension(), new BlockPos(797_000, 80, 900_000)));
            ControlRowsPayload playing = ControlRows.of(player);
            helper.assertTrue(playing.sections().size() == 2 && !playing.sections().get(0).rows().isEmpty()
                    && playing.sections().get(1).rows().size() == 1, "the player, playing, has " + playing.sections());
            player.setGameMode(GameType.SPECTATOR);
            try {
                ControlRowsPayload watching = asked(helper, player);
                helper.assertTrue(watching.sections().isEmpty(), "a spectator was sent sections: " + watching.sections());
            } finally {
                player.setGameMode(GameType.SURVIVAL);
            }
        });
    }

    /**
     * Two asks in one tick get one answer, and nothing more as the window ends; an ask after the window is answered at once. A player
     * who logs out is let go at once.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void twoAsksInATickGetOneAnswer(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 798_000.5, 80, 0.5);
        player.setData(ModAttachments.FAR_SCREENS, FarScreens.NONE);
        TestPlayers.Recorder got = TestPlayers.record(player, ControlRowsPayload.TYPE);
        int window = AskControlRowsPayload.ANSWER_TICKS;
        Runnable leave = () -> {
            if (player.getServer().getPlayerList().getPlayer(player.getUUID()) == player) {
                TestPlayers.remove(player);
            }
        };
        try {
            AskControlRowsPayload.ask(player);
            AskControlRowsPayload.ask(player);
            helper.assertTrue(got.count(ControlRowsPayload.class) == 1, "two asks in one tick were answered " + got.count(ControlRowsPayload.class) + " times");
            helper.assertTrue(got.all(ControlRowsPayload.class).get(0).sections().size() == 1
                    && got.all(ControlRowsPayload.class).get(0).sections().get(0).kind().equals(ControlRowsPayload.REMOTE),
                    "a player on no grid was not sent Remote alone: " + got.all(ControlRowsPayload.class).get(0));
        } catch (RuntimeException | Error failed) {
            leave.run();
            throw failed;
        }
        helper.runAfterDelay(window + 2, () -> {
            try {
                helper.assertTrue(got.count(ControlRowsPayload.class) == 1, "the second ask of an answer's tick got an answer of its own as the window ended");
                AskControlRowsPayload.ask(player);
                helper.assertTrue(got.count(ControlRowsPayload.class) == 2, "an ask after the window was not answered at once");
                helper.assertTrue(AskControlRowsPayload.held(player.getUUID()), "the limit forgot an open window");
                leave.run();
                helper.assertTrue(!AskControlRowsPayload.held(player.getUUID()), "the limit still holds a player who logged out");
            } finally {
                leave.run();
            }
            helper.succeed();
        });
    }

    // A row's settings (control-setting-rows).

    private static final String RANGE = "control_rows_setting_range";

    @AfterBatch(batch = RANGE)
    public static void afterRange(ServerLevel level) {
        Config.GRAVITY_MAX_RADIUS.set(Config.GRAVITY_MAX_RADIUS.getDefault());
    }

    /** The ids of {@code row}'s settings, in the order it carries them. */
    private static List<String> ids(ControlRowsPayload.Row row) {
        return row.settings().stream().map(setting -> setting.id().getPath()).toList();
    }

    @Nullable
    private static ControlRowsPayload.Setting setting(ControlRowsPayload.Row row, String path) {
        return row.settings().stream().filter(setting -> setting.id().getPath().equals(path)).findFirst().orElse(null);
    }

    /** The deck's Gravity Generator's row as {@code player} would be sent it now ({@link ControlRows#of}, which an ask answers with). */
    private static ControlRowsPayload.Row generatorRow(GameTestHelper helper, ServerPlayer player, GlobalPos generator) {
        ControlRowsPayload.Row row = rowAt(ControlRows.of(player).sections().get(0), generator);
        helper.assertTrue(row != null, "the answer has no row for the deck's generator");
        return row;
    }

    /**
     * A Gravity Generator's row carries its switch, mode, shape, radius and strength, in that order, each with its kind and what it is
     * now; in point mode its shape is shown but not active; the box's sides appear only once it is a box, after the strength, and the
     * shape is active in plane mode. A chest's row carries none.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aGeneratorsRowCarriesItsSettingsInOrderAndTheSidesOnlyForABox(GameTestHelper helper) {
        heldOnTheDeck(helper, new BlockPos(808_000, 230, 3_000), (space, grid, player) -> {
            GlobalPos place = censusPlace(helper, player, ModBlocks.GRAVITY_GENERATOR.get());
            GravityGeneratorBlockEntity generator = (GravityGeneratorBlockEntity) space.getBlockEntity(place.pos());
            generator.setMode(GravityMode.POINT);
            generator.setBoxShape(false);
            generator.setOn(true);
            ControlRowsPayload.Row point = generatorRow(helper, player, place);
            helper.assertTrue(ids(point).equals(List.of("gravity_generator/on", "gravity_generator/mode", "gravity_generator/shape",
                    "gravity_generator/radius", "gravity_generator/strength")), "the point generator's row carries " + ids(point));
            ControlRowsPayload.Setting on = setting(point, "gravity_generator/on");
            helper.assertTrue(on.kind().equals(new ControlRowsPayload.Kind.Toggle(true)) && on.active(), "the switch is sent as " + on);
            ControlRowsPayload.Setting mode = setting(point, "gravity_generator/mode");
            helper.assertTrue(mode.kind().equals(new ControlRowsPayload.Kind.Choice(List.of("point", "plane"), 0)) && mode.active()
                    && mode.display().equals(Component.translatable("control_setting.void_reclaimer.gravity_generator.mode.point")),
                    "the mode is sent as " + mode);
            ControlRowsPayload.Setting shape = setting(point, "gravity_generator/shape");
            helper.assertTrue(!shape.active(), "the shape is active in point mode: " + shape);
            ControlRowsPayload.Setting radius = setting(point, "gravity_generator/radius");
            helper.assertTrue(radius.kind() instanceof ControlRowsPayload.Kind.Slider slider && slider.min() == 1
                    && slider.max() == GravityGeneratorBlockEntity.maxRadius() && slider.step() == 1 && slider.value() == generator.radius(),
                    "the radius is sent as " + radius);
            ControlRowsPayload.Setting strength = setting(point, "gravity_generator/strength");
            helper.assertTrue(strength.kind() instanceof ControlRowsPayload.Kind.Slider slider && slider.min() == -1 && slider.max() == 1
                    && slider.step() == 0.1 && slider.value() == generator.strength(), "the strength is sent as " + strength);
            generator.setMode(GravityMode.PLANE);
            generator.setBoxShape(true);
            ControlRowsPayload.Row box = generatorRow(helper, player, place);
            helper.assertTrue(ids(box).equals(List.of("gravity_generator/on", "gravity_generator/mode", "gravity_generator/shape",
                    "gravity_generator/radius", "gravity_generator/strength", "gravity_generator/width", "gravity_generator/height",
                    "gravity_generator/depth")), "the box generator's row carries " + ids(box));
            ControlRowsPayload.Setting boxShape = setting(box, "gravity_generator/shape");
            helper.assertTrue(boxShape.active() && boxShape.kind().equals(new ControlRowsPayload.Kind.Choice(List.of("sphere", "box"), 1)),
                    "the box's shape is sent as " + boxShape);
            ControlRowsPayload.Row chest = rowAt(ControlRows.of(player).sections().get(0), censusPlace(helper, player, Blocks.CHEST));
            helper.assertTrue(chest != null && chest.settings().isEmpty(), "the chest's row carries settings: " + chest);
        });
    }

    /** A number's range on a row is read when the row is sent: the generator's radius runs to the configured largest, 20 and then 40. */
    @GameTest(template = "empty", timeoutTicks = 200, batch = RANGE)
    public static void aRowsRangeFollowsTheConfig(GameTestHelper helper) {
        heldOnTheDeck(helper, new BlockPos(809_000, 230, 3_000), (space, grid, player) -> {
            GlobalPos place = censusPlace(helper, player, ModBlocks.GRAVITY_GENERATOR.get());
            try {
                for (int largest : List.of(20, 40)) {
                    Config.GRAVITY_MAX_RADIUS.set(largest);
                    ControlRowsPayload.Setting radius = setting(generatorRow(helper, player, place), "gravity_generator/radius");
                    helper.assertTrue(radius != null && radius.kind() instanceof ControlRowsPayload.Kind.Slider slider && slider.max() == largest,
                            "at " + largest + " the radius is sent as " + radius);
                }
            } finally {
                Config.GRAVITY_MAX_RADIUS.set(Config.GRAVITY_MAX_RADIUS.getDefault());
            }
        });
    }
}
