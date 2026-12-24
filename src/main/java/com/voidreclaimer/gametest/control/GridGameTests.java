package com.voidreclaimer.gametest.control;

import com.voidreclaimer.Config;
import com.voidreclaimer.api.control.GridInfo;
import com.voidreclaimer.api.control.GridRow;
import com.voidreclaimer.asteroid.AsteroidTugBlockEntity;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.body.ShipMotion;
import com.voidreclaimer.control.GridCensus;
import com.voidreclaimer.control.GridRows;
import com.voidreclaimer.control.Grids;
import com.voidreclaimer.gametest.ships.AeronauticsGameTests;
import com.voidreclaimer.gametest.world.AsteroidTugGameTests;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.ships.StationGameTests;
import com.voidreclaimer.gametest.PlotTicks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestGrids;
import com.voidreclaimer.gametest.TestPlayers;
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
import com.voidreclaimer.station.StationAnchorBlockEntity;
import com.voidreclaimer.station.StationAssembly;
import com.voidreclaimer.ship.MagClampBlock;
import com.voidreclaimer.ship.MagClampBlockEntity;
import com.voidreclaimer.ship.Ships;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.ArrayList;
import com.voidreclaimer.helper.HelperDrone;
import com.voidreclaimer.helper.HelperLinks;
import java.util.Optional;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Function;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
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
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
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
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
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
     * A player held in the world's own frame on a ship's deck it rides (an airship under world gravity) is on no ship by flight's rule
     * ({@link Aboard#shipOf}), yet its grid is that deck's ship ({@code Holds.vesselOf}; the owner's answer
     * {@code n1203s-grid-world-frame-deck}), and still is while Sable counts it on a loose rock near by; a loose rock under it is still no
     * grid; and let go, it has none.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aPlayerHeldInTheWorldsFrameOnADeckHasTheDecksShipAsItsGrid(GameTestHelper helper) {
        BlockPos pos = new BlockPos(755_000, 230, 3_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 3, new Quaterniond(), (level, top) -> {});
            // A loose rock near by, one Sable may count the player on (one that brushed it), within the frame's range.
            HeldDecks.Deck rock = HeldDecks.build(space, pos.offset(16, 0, 0), 1, new Quaterniond(), (level, top) -> {});
            rock.ship().setName(AsteroidTugBlockEntity.ROCK_NAME);
            helper.runAfterDelay(5, () -> {
                Vec3 world = deck.world(deck.local(1.0, 0.0, 0.0));
                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, world.x, world.y, world.z);
                player.setData(ModAttachments.FLIGHT_INPUT, com.voidreclaimer.flight.FlightInput.NONE);
                Holds.holdInWorld(player, Direction.UP, HeldDecks.PULL, com.voidreclaimer.space.hold.HoldRule.axis(Direction.UP));
                Vec3 spot = deck.ship().logicalPose().transformPositionInverse(world);
                // Its client's claims, standing on the deck's spot: the server notes the deck under it as it takes each one.
                Runnable claim = () -> {
                    player.doTick();
                    ShipMotion.watch(player);
                    com.voidreclaimer.space.hold.Hold hold = Holds.of(player);
                    if (hold != null) {
                        Vec3 feet = deck.ship().logicalPose().transformPosition(spot);
                        Holds.acceptMove(player, new com.voidreclaimer.network.HeldMovePayload(hold.ship, hold.up, feet, Vec3.ZERO));
                    }
                };
                claims(helper, claim, 5, () -> {
                    try {
                        com.voidreclaimer.space.hold.Hold hold = Holds.of(player);
                        helper.assertTrue(hold != null && Holds.isWorld(hold.ship), "the player is not held in the world's frame");
                        helper.assertTrue(Holds.vesselOf(player) == deck.ship(), "the player held in the world's frame does not ride the deck");
                        withSable(player, null, () -> {
                            helper.assertTrue(Aboard.shipOf(player) == null, "flight's rule now puts the world-held player on a ship");
                            Grids.GridRef grid = Grids.of(player);
                            helper.assertTrue(grid != null && grid.ship() == deck.ship(),
                                    "the deck a world-held player rides is not its grid: " + (grid == null ? "none" : grid.ship()));
                            String said = debugGrid(player).get(0);
                            helper.assertTrue(said.contains("riding its deck"), "debug grid does not say the grid is the deck ridden: " + said);
                            withSable(player, rock.ship(), () -> {
                                helper.assertTrue(Aboard.shipOf(player) == rock.ship(), "Sable's rock is not what flight's rule puts the player on");
                                Grids.GridRef byRock = Grids.of(player);
                                helper.assertTrue(byRock != null && byRock.ship() == deck.ship(),
                                        "the deck is not the grid of a world-held rider Sable counts on a rock: " + (byRock == null ? "none" : byRock.ship()));
                                String rode = debugGrid(player).get(0);
                                helper.assertTrue(rode.contains("riding its deck") && rode.contains("loose rock"),
                                        "debug grid does not say the deck is ridden past Sable's rock: " + rode);
                            });
                            String name = deck.ship().getName();
                            deck.ship().setName(AsteroidTugBlockEntity.ROCK_NAME);
                            helper.assertTrue(Holds.vesselOf(player) == deck.ship(), "the player no longer rides the deck once it is a rock");
                            helper.assertTrue(Grids.of(player) == null, "a loose rock a world-held player rides is its grid");
                            String none = debugGrid(player).get(0);
                            helper.assertTrue(none.contains("loose rock"), "debug grid does not say the deck ridden is a loose rock: " + none);
                            deck.ship().setName(name);
                            Holds.release(player);
                            Grids.GridRef after = Grids.of(player);
                            helper.assertTrue(after == null, "the deck a world-held player let go of is still its grid: " + after);
                        });
                    } finally {
                        Holds.release(player);
                        TestPlayers.remove(player);
                        deck.remove(space);
                        rock.remove(space);
                    }
                    helper.succeed();
                });
            });
        });
    }

    /** {@code claim} once a tick for {@code ticks} ticks, a new task each tick, then {@code done}. */
    private static void claims(GameTestHelper helper, Runnable claim, int ticks, Runnable done) {
        if (ticks <= 0) {
            done.run();
            return;
        }
        claim.run();
        helper.runAfterDelay(1, () -> claims(helper, claim, ticks - 1, done));
    }

    /**
     * A player driving a linked shell is at the shell, so its grid is the shell's ship (the owner's answer {@code cp-shell-grid}): linked
     * into a Mech shell standing on the deck, the player's grid is the deck, and was none before.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aPlayerDrivingALinkedShellHasTheShellsShipAsItsGrid(GameTestHelper helper) {
        BlockPos pos = new BlockPos(737_000, 230, 3_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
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
                    .thenWaitUntil(() -> PlotTicks.assertAboard(helper, grid.deck().ship(), "the deck"))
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
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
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

    /** Whether {@code ship}'s grid, looked at now, lists a chest at {@code chest}. */
    private static boolean listsChest(ServerLevel space, ServerSubLevel ship, BlockPos chest) {
        return GridCensus.of(space, ship, 0).rows().rows().stream().anyMatch(row -> row.pos().equals(chest) && row.block().equals(CHEST));
    }

    @FunctionalInterface
    private interface RockBody {
        void run(ServerLevel space, AsteroidTugGameTests.Rig rig, ServerSubLevel rock, BlockPos chest, List<ServerSubLevel> made);
    }

    /** A tug's rock made by {@link #tugsRock}: the rig, the grabbed rock, and the chest on the rock (in the rock's own plot). */
    private record Towed(AsteroidTugGameTests.Rig rig, ServerSubLevel rock, BlockPos chest) {}

    /**
     * The tug's rig ({@code AsteroidTugGameTests.rig}) at {@code pos}, named {@code vr_test_<X>}: a hull block and an Asteroid Tug facing
     * east, its 27-block rock grabbed, and the rock's top middle block made a chest (in the rock's own plot). Every ship made is added to
     * {@code made}, for {@link #removeShips}.
     */
    private static Towed tugsRock(GameTestHelper helper, ServerLevel space, BlockPos pos, List<ServerSubLevel> made) {
        AsteroidTugGameTests.Rig rig = AsteroidTugGameTests.rig(helper, space, pos, "vr_test_" + pos.getX());
        made.add(rig.ship());
        helper.assertTrue(rig.tug().grab() == AsteroidTugBlockEntity.Status.HOLDING, "the tug's grab: " + rig.tug().status());
        ServerSubLevel rock = SubLevelContainer.getContainer(space).getSubLevel(rig.tug().rock()) instanceof ServerSubLevel held ? held : null;
        helper.assertTrue(rock != null, "the grabbed rock is no ship");
        made.add(rock);
        BlockPos chest = BlockPos.containing(rock.logicalPose().transformPositionInverse(Vec3.atCenterOf(pos.offset(3, 1, 0))));
        helper.assertTrue(space.getBlockState(chest).is(ModBlocks.ASTEROID_BLOCKS), "no rock at the rock's top middle, " + chest);
        space.setBlock(chest, Blocks.AIR.defaultBlockState(), 3);
        space.setBlock(chest, Blocks.CHEST.defaultBlockState(), 3);
        helper.assertTrue(rig.tug().jointHolds(), "the tug's joint does not hold its rock with the chest on it");
        return new Towed(rig, rock, chest);
    }

    /** Removes each of {@code made} not removed already. */
    private static void removeShips(ServerLevel space, List<ServerSubLevel> made) {
        SubLevelContainer ships = SubLevelContainer.getContainer(space);
        for (ServerSubLevel ship : made) {
            if (!ship.isRemoved()) {
                ships.removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
            }
        }
    }

    /** {@link #tugsRock} at {@code pos}, then {@code body} in the same tick, then the ships made, those {@code body} adds to {@code made} too, removed. */
    private static void aTugsRock(GameTestHelper helper, BlockPos pos, RockBody body) {
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            List<ServerSubLevel> made = new ArrayList<>();
            try {
                Towed towed = tugsRock(helper, space, pos, made);
                body.run(space, towed.rig(), towed.rock(), towed.chest(), made);
            } finally {
                removeShips(space, made);
            }
            helper.succeed();
        });
    }

    /**
     * A rock the ship's own Asteroid Tug holds is listed under the ship (the owner's answer {@code cp-rocks}, grid-held-rocks): a chest on
     * it is one of the tug's ship's rows, beside the tug, and once the tug lets the rock go it is not.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aRockTheShipsTugHoldsIsListedUnderTheShipTillLetGo(GameTestHelper helper) {
        aTugsRock(helper, new BlockPos(739_000, 230, 3_000), (space, rig, rock, chest, made) -> {
            helper.assertTrue(listsChest(space, rig.ship(), chest), "the chest on the rock the ship's tug holds is not listed under the ship: "
                    + GridCensus.of(space, rig.ship(), 0));
            helper.assertTrue(blocks(GridCensus.of(space, rig.ship(), 0).rows()).contains(id(ModBlocks.ASTEROID_TUG.get())), "the tug's own row is gone");
            helper.assertTrue(rig.tug().release() == AsteroidTugBlockEntity.Status.RELEASED, "the tug did not let go: " + rig.tug().status());
            helper.assertFalse(listsChest(space, rig.ship(), chest), "the chest on the rock the tug let go is still listed under the ship");
        });
    }

    /**
     * A rock another ship's Mag Clamp holds is listed under that ship, not under the ship whose tug let it go. (A ship that is no rock, held
     * by a clamp, is listed under the clamp's ship too since row {@code n1203s-grid-clamped-ship}: {@link
     * #aShipAClampHoldsIsListedAfterTheHoldersOwnRowsTillLetGo}.)
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aRockAnotherShipsClampHoldsIsListedUnderThatShipOnly(GameTestHelper helper) {
        BlockPos pos = new BlockPos(740_000, 230, 3_000);
        aTugsRock(helper, pos, (space, rig, rock, chest, made) -> {
            helper.assertTrue(rig.tug().release() == AsteroidTugBlockEntity.Status.RELEASED, "the tug did not let go: " + rig.tug().status());
            ServerSubLevel other = clampsTheRock(helper, space, pos, rock, made);
            helper.assertFalse(listsChest(space, rig.ship(), chest), "a rock another ship's clamp holds is listed under the ship whose tug let it go");
            helper.assertTrue(listsChest(space, other, chest), "a rock the ship's clamp holds is not listed under it: " + GridCensus.of(space, other, 0));
            long rows = GridCensus.of(space, other, 0).rows().rows().stream().filter(row -> row.pos().equals(chest)).count();
            helper.assertTrue(rows == 1, "the chest on the rock the clamp holds is listed " + rows + " times, not once (a rock is no held ship)");
        });
    }

    /**
     * The clamp's ship, past the east face of {@code rock} (the rock of {@link #aTugsRock} at {@code pos}, let go): a hull block and a Mag
     * Clamp facing west, made after the rock is a ship of its own, named {@code vr_test_<X>_clamp} and added to {@code made}, its clamp
     * turned on and locked to the rock.
     */
    private static ServerSubLevel clampsTheRock(GameTestHelper helper, ServerLevel space, BlockPos pos, ServerSubLevel rock, List<ServerSubLevel> made) {
        return clamps(helper, space, pos.offset(5, 0, 0), rock, "vr_test_" + pos.getX() + "_clamp", made);
    }

    /**
     * A clamp's ship: a Mag Clamp at {@code at} facing west, its face on {@code target}'s east side, and a hull block east of it, made a ship
     * after {@code target} is one, named {@code name} and added to {@code made}, its clamp turned on and locked to {@code target}.
     */
    private static ServerSubLevel clamps(GameTestHelper helper, ServerLevel space, BlockPos at, ServerSubLevel target, String name,
            List<ServerSubLevel> made) {
        space.setBlock(at.east(), Blocks.IRON_BLOCK.defaultBlockState(), 2);
        space.setBlock(at, ModBlocks.MAG_CLAMP.get().defaultBlockState().setValue(MagClampBlock.FACING, Direction.WEST), 2);
        var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(at.east(), space, 100, null);
        ServerSubLevel other = SubLevelAssemblyHelper.assembleBlocks(space, at.east(), gathered.blocks(), gathered.boundingBox());
        helper.assertTrue(other != null, "the clamp's ship was not made");
        made.add(other);
        other.setName(name);
        MagClampBlockEntity clamp = clampOf(space, other);
        helper.assertTrue(clamp != null, "no clamp aboard the clamp's ship");
        clamp.setComputerOn(true);
        MagClampBlockEntity.Status locked = clamp.lock();
        helper.assertTrue(locked == MagClampBlockEntity.Status.LOCKED && clamp.jointHolds() && target.getUniqueId().equals(clamp.held()),
                "the clamp did not lock to " + target.getName() + ": " + locked);
        return other;
    }

    /** The Mag Clamp aboard {@code ship} (the last one its blocks list), or null. */
    @Nullable
    private static MagClampBlockEntity clampOf(ServerLevel space, ServerSubLevel ship) {
        MagClampBlockEntity clamp = null;
        for (BlockPos at : Ships.blocksOf(space, ship)) {
            if (space.getBlockEntity(at) instanceof MagClampBlockEntity found) {
                clamp = found;
            }
        }
        return clamp;
    }

    /** Where in {@code rows} the row of a {@code block} at {@code pos} is, or -1. */
    private static int rowAt(List<GridRows.Row> rows, BlockPos pos, ResourceLocation block) {
        for (int at = 0; at < rows.size(); at++) {
            if (rows.get(at).pos().equals(pos) && rows.get(at).block().equals(block)) {
                return at;
            }
        }
        return -1;
    }

    /**
     * A ship that is no rock, held by another ship's Mag Clamp (a shuttle clamped to a station), is listed under the holder's grid (row
     * {@code n1203s-grid-clamped-ship}): the chest on it is one of the clamp's ship's rows, after the holder's own clamp (the holder's own
     * rows first, row {@code n1203s-grid-clamped-ship-cap}; by block id alone the chest would come first), and not one of the ship whose
     * tug let it go; the held ship's own grid does not list the holder's clamp; a player Sable counts on the held ship keeps that ship's own
     * grid (row {@code n1203s-grid-clamped-ship-stand}); marked a station assembled as a ship, the held ship is not listed (row {@code
     * n1203s-grid-clamped-ship-direction}); and once the clamp lets go the chest is not listed under the holder, even by the look a write
     * reads ({@link GridCensus#MAX_AGE}), taken the same tick while it still held (the review: a let-go retakes the look at once).
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aShipAClampHoldsIsListedAfterTheHoldersOwnRowsTillLetGo(GameTestHelper helper) {
        BlockPos pos = new BlockPos(786_000, 230, 3_000);
        ServerSubLevel[] holder = new ServerSubLevel[1];
        aTugsRockLater(helper, pos, (space, towed, made) -> {
            helper.assertTrue(towed.rig().tug().release() == AsteroidTugBlockEntity.Status.RELEASED, "the tug did not let go: " + towed.rig().tug().status());
            towed.rock().setName("vr_test_" + pos.getX() + "_held");
            holder[0] = clampsTheRock(helper, space, pos, towed.rock(), made);
        }, (space, towed, made, players) -> {
            ServerSubLevel held = towed.rock();
            MagClampBlockEntity clamp = clampOf(space, holder[0]);
            helper.assertTrue(clamp != null && clamp.jointHolds(), "the clamp no longer holds the ship five ticks on");
            List<GridRows.Row> rows = GridCensus.of(space, holder[0], 0).rows().rows();
            int chest = rowAt(rows, towed.chest(), CHEST);
            int own = rowAt(rows, clamp.getBlockPos(), id(ModBlocks.MAG_CLAMP.get()));
            helper.assertTrue(chest >= 0, "the chest on the ship the clamp holds is not listed under the clamp's ship: " + rows);
            helper.assertTrue(own >= 0 && own < chest, "the holder's own clamp is not listed before the held ship's chest: " + rows);
            helper.assertFalse(listsChest(space, towed.rig().ship(), towed.chest()), "the held ship's chest is listed under the ship whose tug let it go");
            helper.assertTrue(rowAt(GridCensus.of(space, held, 0).rows().rows(), clamp.getBlockPos(), id(ModBlocks.MAG_CLAMP.get())) < 0,
                    "the held ship's own grid lists the clamp's ship's clamp");
            ServerPlayer player = onTheRock(helper, pos, 3.5);
            players.add(player);
            withSable(player, held, () -> {
                Grids.GridRef grid = Grids.of(player);
                helper.assertTrue(grid != null && grid.ship() == held,
                        "a player on the clamped ship does not keep its own ship's grid: " + (grid == null ? "none" : grid.ship()));
            });
            CompoundTag data = held.getUserDataTag() == null ? new CompoundTag() : held.getUserDataTag();
            data.putBoolean("void_reclaimer_station", true);
            held.setUserDataTag(data);
            helper.assertTrue(StationAssembly.isStation(held), "the held ship was not marked a station");
            helper.assertFalse(listsChest(space, holder[0], towed.chest()), "a station assembled as a ship, held by the clamp, is listed under the clamp's ship");
            data.remove("void_reclaimer_station");
            held.setUserDataTag(data);
            helper.assertTrue(listsChest(space, holder[0], towed.chest()), "the held ship, no station again, is not listed under the clamp's ship");
            helper.assertTrue(GridCensus.of(space, holder[0], GridCensus.MAX_AGE).tick() == space.getGameTime(), "the look a write reads is not this tick's");
            helper.assertTrue(clamp.release() == MagClampBlockEntity.Status.RELEASED, "the clamp did not let go: " + clamp.status());
            helper.assertFalse(GridCensus.of(space, holder[0], GridCensus.MAX_AGE).rows().rows().stream().anyMatch(row -> row.pos().equals(towed.chest())),
                    "the chest on the ship the clamp let go is still listed by the look a write reads, taken before the let-go in the same tick");
            helper.assertFalse(listsChest(space, holder[0], towed.chest()), "the chest on the ship the clamp let go is still listed under the clamp's ship");
        });
    }

    /**
     * A chain is not followed (row {@code n1203s-grid-clamped-ship-chain}): a ship clamped to a ship that is itself clamped to a third is
     * listed under the ship holding it, and its own clamp's ship under the outer holder, but the inner ship's chest is not listed under the
     * outer holder.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aShipClampedToAClampedShipIsNotListedUnderTheOuterHolder(GameTestHelper helper) {
        BlockPos pos = new BlockPos(787_000, 230, 3_000);
        aTugsRock(helper, pos, (space, rig, rock, chest, made) -> {
            helper.assertTrue(rig.tug().release() == AsteroidTugBlockEntity.Status.RELEASED, "the tug did not let go: " + rig.tug().status());
            rock.setName("vr_test_" + pos.getX() + "_held");
            ServerSubLevel inner = clampsTheRock(helper, space, pos, rock, made);
            ServerSubLevel outer = clamps(helper, space, pos.offset(7, 0, 0), inner, "vr_test_" + pos.getX() + "_outer", made);
            helper.assertTrue(listsChest(space, inner, chest), "the chest on the ship the inner clamp holds is not listed under it");
            List<GridRows.Row> rows = GridCensus.of(space, outer, 0).rows().rows();
            helper.assertTrue(rowAt(rows, clampOf(space, inner).getBlockPos(), id(ModBlocks.MAG_CLAMP.get())) >= 0,
                    "the ship the outer clamp holds is not listed under the outer holder: " + rows);
            helper.assertFalse(listsChest(space, outer, chest), "a ship clamped to a clamped ship is listed under the outer holder: " + rows);
        });
    }

    /** A test player standing on top of the rock of {@link #tugsRock} at {@code pos}, {@code east} blocks east of the rig's hull block. */
    private static ServerPlayer onTheRock(GameTestHelper helper, BlockPos pos, double east) {
        return TestPlayers.survivalInDeepSpace(helper, pos.getX() + east, pos.getY() + 2.0, pos.getZ() + 0.5);
    }

    /**
     * {@link #tugsRock} at {@code pos}, {@code setUp} in the same tick, then, five ticks later (Sable gives a ship made this tick its bounds
     * on its next ticks, and both {@code Aboard.shipOf}'s range and {@code Grids.holderOf}'s nearest holder read them), {@code body}; then the
     * ships made and the players {@code setUp} or {@code body} adds are removed.
     */
    private static void aTugsRockLater(GameTestHelper helper, BlockPos pos, RockSetUp setUp, RockLater body) {
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            List<ServerSubLevel> made = new ArrayList<>();
            List<ServerPlayer> players = new ArrayList<>();
            Runnable tidy = () -> {
                for (ServerPlayer player : players) {
                    Holds.release(player);
                    TestPlayers.remove(player);
                }
                removeShips(space, made);
            };
            Towed towed;
            try {
                towed = tugsRock(helper, space, pos, made);
                setUp.run(space, towed, made);
            } catch (RuntimeException | Error e) {
                tidy.run();
                throw e;
            }
            helper.runAfterDelay(5, () -> {
                try {
                    body.run(space, towed, made, players);
                } finally {
                    tidy.run();
                }
                helper.succeed();
            });
        });
    }

    @FunctionalInterface
    private interface RockSetUp {
        void run(ServerLevel space, Towed towed, List<ServerSubLevel> made);
    }

    @FunctionalInterface
    private interface RockLater {
        void run(ServerLevel space, Towed towed, List<ServerSubLevel> made, List<ServerPlayer> players);
    }

    /**
     * A player Sable counts on a rock its ship's Asteroid Tug holds has that ship's grid (the owner's answer {@code n1203s-grid-towed-rock}),
     * the chest on the rock among the rows it is listed and debug grid naming the rock; once the tug lets the rock go, the rock is no grid
     * again and the player, off any ship and away from any station, has none.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aPlayerOnARockItsShipsTugHoldsHasTheShipsGrid(GameTestHelper helper) {
        BlockPos pos = new BlockPos(768_000, 230, 3_000);
        aTugsRockLater(helper, pos, (space, towed, made) -> {}, (space, towed, made, players) -> {
            ServerPlayer player = onTheRock(helper, pos, 3.5);
            players.add(player);
            AsteroidTugGameTests.Rig rig = towed.rig();
            withSable(player, towed.rock(), () -> {
                helper.assertTrue(Aboard.shipOf(player) == towed.rock(), "flight's rule does not put the player on the rock");
                Grids.GridRef grid = Grids.of(player);
                helper.assertTrue(grid != null && grid.ship() == rig.ship(),
                        "the ship whose tug holds the rock the player is on is not its grid: " + (grid == null ? "none" : grid.ship()));
                helper.assertTrue(blocks(GridCensus.gather(player, grid).rows()).contains(CHEST),
                        "the chest on the held rock is not listed to the player on it");
                // One walk of who holds which rock serves every ask in the tick (a write sent again and again costs one walk a tick).
                int walked = Grids.holderWalks();
                for (int ask = 0; ask < 3; ask++) {
                    helper.assertTrue(Grids.of(player) != null && Grids.of(player).ship() == rig.ship(), "the grid changed within the tick");
                }
                helper.assertTrue(Grids.holderWalks() == walked,
                        "asking again in the same tick walked the loaded ships again: " + (Grids.holderWalks() - walked) + " more walks");
                String said = debugGrid(player).get(0);
                helper.assertTrue(said.contains("a loose rock it holds"), "debug grid does not say the grid is the ship holding the rock: " + said);
                helper.assertTrue(rig.tug().release() == AsteroidTugBlockEntity.Status.RELEASED, "the tug did not let go: " + rig.tug().status());
                Grids.GridRef after = Grids.of(player);
                helper.assertTrue(after == null, "a rock no ship holds gives the player on it a grid: " + (after == null ? "none" : after.ship()));
                String none = debugGrid(player).get(0);
                helper.assertTrue(none.contains("no ship holds now"), "debug grid does not say no ship holds the rock: " + none);
            });
        });
    }

    /**
     * On a rock its ship's tug holds, beside a station standing in the world within {@code station.range}, the holding ship's grid comes
     * first (row {@code n1203s-grid-towed-rock-before-station}); once the tug lets the rock go, the rock is no grid and the station is.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aPlayerOnAHeldRockBesideAWorldStationHasTheHoldersGrid(GameTestHelper helper) {
        BlockPos pos = new BlockPos(770_000, 230, 3_000);
        BlockPos heartAt = pos.offset(3, 6, 0);
        StationAnchorBlockEntity[] anchor = new StationAnchorBlockEntity[1];
        aTugsRockLater(helper, pos, (space, towed, made) -> anchor[0] = worldAnchor(space, heartAt, "Rockwatch"), (space, towed, made, players) -> {
            try {
                ServerPlayer player = onTheRock(helper, pos, 3.5);
                players.add(player);
                AsteroidTugGameTests.Rig rig = towed.rig();
                helper.assertTrue(anchor[0].worldSpot().distanceToSqr(player.position()) <= Config.STATION_RANGE.get() * Config.STATION_RANGE.get()
                        && Grids.nearestWorldStation(player) == anchor[0], "the world-standing anchor is not the station beside the player");
                withSable(player, towed.rock(), () -> {
                    Grids.GridRef grid = Grids.of(player);
                    helper.assertTrue(grid != null && grid.ship() == rig.ship(),
                            "beside a world station, the ship whose tug holds the rock is not the grid of the player on it: " + grid);
                    helper.assertTrue(rig.tug().release() == AsteroidTugBlockEntity.Status.RELEASED, "the tug did not let go: " + rig.tug().status());
                    Grids.GridRef after = Grids.of(player);
                    helper.assertTrue(after != null && after.heart() == anchor[0],
                            "on a rock no ship holds, beside a world station, the grid is not the station's: " + after);
                });
            } finally {
                space.setBlock(heartAt, Blocks.AIR.defaultBlockState(), 3);
            }
        });
    }

    /**
     * A player held in the frame of a rock another ship's Mag Clamp holds has the clamp's ship as its grid, not the ship whose tug let the
     * rock go; held by both again (the tug grabs it back), the grid is the holder whose bounds lie nearest the player.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aPlayerOnARockTwoShipsHoldHasTheNearestHoldersGrid(GameTestHelper helper) {
        BlockPos pos = new BlockPos(769_000, 230, 3_000);
        ServerSubLevel[] other = new ServerSubLevel[1];
        aTugsRockLater(helper, pos, (space, towed, made) -> {
            helper.assertTrue(towed.rig().tug().release() == AsteroidTugBlockEntity.Status.RELEASED, "the tug did not let go: " + towed.rig().tug().status());
            other[0] = clampsTheRock(helper, space, pos, towed.rock(), made);
        }, (space, towed, made, players) -> {
            AsteroidTugGameTests.Rig rig = towed.rig();
            ServerPlayer player = onTheRock(helper, pos, 2.5);
            players.add(player);
            Holds.hold(player, towed.rock(), Direction.UP, HeldDecks.PULL);
            withSable(player, null, () -> {
                helper.assertTrue(Aboard.shipOf(player) == towed.rock(), "the player held in the rock's frame is not on it by flight's rule");
                Grids.GridRef clamped = Grids.of(player);
                helper.assertTrue(clamped != null && clamped.ship() == other[0],
                        "the ship whose clamp holds the rock is not the grid of the player on it: " + (clamped == null ? "none" : clamped.ship()));
                helper.assertTrue(rig.tug().grab() == AsteroidTugBlockEntity.Status.HOLDING && rig.tug().jointHolds(),
                        "the tug did not take the clamped rock again: " + rig.tug().status());
                Grids.GridRef byTug = Grids.of(player);
                helper.assertTrue(byTug != null && byTug.ship() == rig.ship(),
                        "the tug's ship, nearer the player, is not its grid: " + (byTug == null ? "none" : byTug.ship()));
                player.setPos(pos.getX() + 4.5, pos.getY() + 2.0, pos.getZ() + 0.5);
                Grids.GridRef byClamp = Grids.of(player);
                helper.assertTrue(byClamp != null && byClamp.ship() == other[0],
                        "the clamp's ship, nearer the player, is not its grid: " + (byClamp == null ? "none" : byClamp.ship()));
            });
        });
    }

    /**
     * A rock its tug names but whose joint does not hold, as while either is not loaded, is not listed, and a tug naming a rock that is not
     * loaded at all lists only its own ship: neither census loads a chunk.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aRockNotHeldNowIsNotListedAndLoadsNothing(GameTestHelper helper) {
        aTugsRock(helper, new BlockPos(741_000, 230, 3_000), (space, rig, rock, chest, made) -> {
            UUID id = rock.getUniqueId();
            helper.assertTrue(rig.tug().release() == AsteroidTugBlockEntity.Status.RELEASED, "the tug did not let go: " + rig.tug().status());
            CompoundTag named = new CompoundTag();
            named.putUUID("rock_ship", id);
            named.putInt("held_blocks", 27);
            named.putString("rock_level", space.dimension().location().toString());
            rig.tug().loadWithComponents(named, space.registryAccess());
            helper.assertTrue(id.equals(rig.tug().rock()) && !rig.tug().jointHolds(), "the tug does not name its rock without a joint");
            int before = space.getChunkSource().getLoadedChunksCount();
            helper.assertFalse(listsChest(space, rig.ship(), chest), "a rock its tug names but no joint holds is listed under the ship");
            named.putUUID("rock_ship", UUID.randomUUID());
            rig.tug().loadWithComponents(named, space.registryAccess());
            helper.assertTrue(rig.tug().isHolding(), "the made-up rock didn't load");
            GridCensus.Look look = GridCensus.of(space, rig.ship(), 0);
            helper.assertTrue(look.seen() == 1, "a tug naming a rock not loaded lists more than its own ship's tug: " + look);
            int after = space.getChunkSource().getLoadedChunksCount();
            helper.assertTrue(after == before, "the census loaded " + (after - before) + " chunks");
        });
    }

    /** Runs {@code void_reclaimer debug grid} as {@code player} and returns its plain lines. */
    private static List<String> debugGrid(ServerPlayer player) {
        List<String> lines = new ArrayList<>();
        net.minecraft.commands.CommandSource capture = new net.minecraft.commands.CommandSource() {
            @Override
            public void sendSystemMessage(net.minecraft.network.chat.Component message) {
                if (message.getContents() instanceof net.minecraft.network.chat.contents.PlainTextContents line) {
                    lines.add(line.text());
                }
            }

            @Override
            public boolean acceptsSuccess() {
                return true;
            }

            @Override
            public boolean acceptsFailure() {
                return true;
            }

            @Override
            public boolean shouldInformAdmins() {
                return false;
            }
        };
        var source = player.createCommandSourceStack().withSource(capture).withPermission(net.minecraft.commands.Commands.LEVEL_GAMEMASTERS);
        player.getServer().getCommands().performPrefixedCommand(source, "void_reclaimer debug grid");
        return lines;
    }

    /**
     * {@code debug grid} (debug-grid) on the {@link TestGrids} deck says what the grid walk found: the deck's ship and that the player is
     * held in its frame, as many block entities seen and hidden as the deck carries, its rows kept and none cut, as many listed after
     * {@code GridGatherEvent} (and 256 with 47 cut once a listener adds 300 rows), and the kept rows by block (the generator, chest and
     * relay, no wired plate and no Jukebox). Let go and counted on no ship by Sable, the player has no grid and
     * the readout says why.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void debugGridSaysWhatTheGridWalkFound(GameTestHelper helper) {
        heldOnTheDeck(helper, new BlockPos(749_000, 230, 3_000), (space, grid, player) -> {
            ServerSubLevel ship = grid.deck().ship();
            List<net.minecraft.world.level.block.entity.BlockEntity> entities = Ships.entitiesOf(space, ship);
            long hidden = entities.stream().filter(entity -> entity.getBlockState().is(ModBlocks.CONTROL_PANEL_HIDDEN)).count();
            helper.assertTrue(hidden >= 10, "the deck carries " + hidden + " hidden block entities, not its 7 plates, conduit, lamp and Jukebox");
            // What an earlier test leaves when this deck gets its ship's old plot: a drone linked into the plot, gone but in the index.
            HelperDrone.spawn(space, player.position().add(0.0, 2.0, 0.0), new HelperLinks(Optional.of(entities.get(0).getBlockPos()), Optional.empty()), player.getUUID()).discard();
            String old = debugGrid(player).get(5);
            helper.assertTrue(old.startsWith("Drones: 1 linked here (0 loaded"), "with an old drone linked into the plot debug grid wrote " + old);
            TestGrids.forgetOldDrones(space, ship);
            List<String> lines = debugGrid(player);
            helper.assertTrue(lines.size() >= 6 && lines.get(5).startsWith("Drones: 0 linked here"), "debug grid on the deck wrote " + lines);
            String name = player.getGameProfile().getName();
            helper.assertTrue(lines.get(0).startsWith(name + "'s grid: ship " + ship.getUniqueId().toString().substring(0, 8))
                    && lines.get(0).endsWith(", held in its frame"), "the grid line does not name the deck held in its frame: " + lines.get(0));
            java.util.regex.Matcher walk = java.util.regex.Pattern.compile("Walked now in [0-9.]+ ms: (\\d+) block entities seen .*, (\\d+) hidden").matcher(lines.get(1));
            helper.assertTrue(walk.matches() && Integer.parseInt(walk.group(1)) == entities.size() && Integer.parseInt(walk.group(2)) == hidden,
                    "the walk line does not say " + entities.size() + " seen and " + hidden + " hidden: " + lines.get(1));
            helper.assertTrue(lines.get(2).equals("Rows: " + (entities.size() - hidden) + " kept, 0 cut (at most 256)"),
                    "the rows line does not say " + (entities.size() - hidden) + " kept and none cut: " + lines.get(2));
            long kept = entities.size() - hidden;
            helper.assertTrue(lines.get(3).equals("After GridGatherEvent: " + kept + " rows listed to " + name + " (" + kept + " before its listeners), 0 cut"),
                    "the gather line does not say " + kept + " rows listed and none cut: " + lines.get(3));
            for (var block : List.of(ModBlocks.GRAVITY_GENERATOR.get(), Blocks.CHEST, ModBlocks.RELAY.get())) {
                helper.assertTrue(lines.get(4).contains("1 " + id(block)), "the kept rows do not count one " + id(block) + ": " + lines.get(4));
            }
            for (var block : List.of(ModBlocks.WIRED_HULL_PLATE.get(), Blocks.JUKEBOX)) {
                helper.assertFalse(lines.get(4).contains(id(block).toString()), "the kept rows name a hidden " + id(block) + ": " + lines.get(4));
            }
            player.addTag(TestEventListeners.GRID_FLOOD);
            String flooded = debugGrid(player).get(3);
            player.removeTag(TestEventListeners.GRID_FLOOD);
            long all = kept + TestEventListeners.GRID_FLOOD_ROWS;
            helper.assertTrue(flooded.equals("After GridGatherEvent: " + GridRows.CAP + " rows listed to " + name + " (" + kept + " before its listeners), "
                    + (all - GridRows.CAP) + " cut"), "with a listener's 300 rows added the gather line does not say 256 listed and " + (all - GridRows.CAP)
                    + " cut: " + flooded);
            Holds.release(player);
            List<String> none = debugGrid(player);
            // The relay lines (grid-relays) follow with no grid too.
            helper.assertTrue(none.get(0).equals(name + "'s grid: none, held in no frame, at no Helm, Sable counts it as on no ship, and no station stands"
                    + " in the world within 8.0 blocks") && none.stream().anyMatch(line -> line.startsWith("Relays: ")),
                    "a player let go and on no ship is not told why it has no grid: " + none);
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
        heldOnTheDeck(helper, new BlockPos(742_000, 230, 3_000), (space, grid, player) -> {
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
        heldOnTheDeck(helper, new BlockPos(743_000, 230, 3_000), (space, grid, player) -> {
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
        heldOnTheDeck(helper, new BlockPos(744_000, 230, 3_000), (space, grid, player) -> {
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

    /**
     * A listener sees every row of a full grid, past the 256 the census cuts, and the cap cuts once, after the listeners (the owner's
     * answer {@code cp-grid-cap}): a deck of 289 chests and 17 furnaces lists an untagged player 256 chests and cuts 50, the census's own
     * cut; a player whose listener drops the chests is listed the 17 furnaces the census cut and the listener's row, none cut; and a
     * player whose listener adds 300 rows is listed 256 and cut the 350 past them.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aListenerSeesAFullGridsCutRowsAndTheCapCutsOnceAfterIt(GameTestHelper helper) {
        BlockPos pos = new BlockPos(745_000, 230, 3_000);
        ServerLevel space = space(helper);
        int half = 8;
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, half, new Quaterniond(), (level, top) -> {
                for (int x = -half; x <= half; x++) {
                    level.setBlock(top.offset(x, -1, half), Blocks.FURNACE.defaultBlockState(), 3);
                    for (int z = -half; z <= half; z++) {
                        level.setBlock(top.offset(x, 0, z), Blocks.CHEST.defaultBlockState(), 3);
                    }
                }
            });
            helper.runAfterDelay(5, () -> {
                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + half + 3, pos.getZ() + 0.5);
                ServerPlayer edit = beside(helper, player, TestEventListeners.GRID_EDIT);
                ServerPlayer flood = beside(helper, player, TestEventListeners.GRID_FLOOD);
                try {
                    Grids.GridRef ref = new Grids.GridRef(space, deck.ship());
                    GridCensus.Look look = GridCensus.of(ref);
                    helper.assertTrue(look.seen() == 289 + 17 && look.rows().cut() == 50 && look.listed().size() == 306,
                            "the census saw " + look.seen() + ", cut " + look.rows().cut() + " and listed " + look.listed().size()
                                    + ", not 306 seen, 50 cut and 306 listed uncut");
                    GridCensus.Gathered mine = GridCensus.gather(player, ref);
                    helper.assertTrue(mine.rows().size() == GridRows.CAP && mine.cut() == look.rows().cut(),
                            "the untagged player is listed " + mine.rows().size() + " rows and cut " + mine.cut() + ", not 256 and the census's 50");
                    GridCensus.Gathered edited = GridCensus.gather(edit, ref);
                    long furnaces = edited.rows().stream().filter(row -> row.block().equals(id(Blocks.FURNACE))).count();
                    helper.assertTrue(furnaces == 17 && edited.rows().size() == 18 && edited.cut() == 0,
                            "with the chests dropped the player is listed " + furnaces + " furnaces of " + edited.rows().size() + " rows and cut "
                                    + edited.cut() + ", not the 17 furnaces the census cut, the listener's row and none cut");
                    GridCensus.Gathered flooded = GridCensus.gather(flood, ref);
                    int all = 306 + TestEventListeners.GRID_FLOOD_ROWS;
                    helper.assertTrue(flooded.rows().size() == GridRows.CAP && flooded.cut() == all - GridRows.CAP,
                            "with 300 rows added the player is listed " + flooded.rows().size() + " and cut " + flooded.cut() + ", not 256 and "
                                    + (all - GridRows.CAP));
                } finally {
                    TestPlayers.remove(edit);
                    TestPlayers.remove(flood);
                    TestPlayers.remove(player);
                    deck.remove(space);
                }
                helper.succeed();
            });
        });
    }

    /** Places a Station Anchor named {@code name} standing in the world at {@code pos}, nothing assembled. */
    private static StationAnchorBlockEntity worldAnchor(ServerLevel space, BlockPos pos, String name) {
        space.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        space.setBlock(pos, ModBlocks.STATION_ANCHOR.get().defaultBlockState(), 3);
        StationAnchorBlockEntity anchor = (StationAnchorBlockEntity) space.getBlockEntity(pos);
        anchor.setStationName(name);
        return anchor;
    }

    private static boolean lists(GridCensus.Look look, BlockPos pos) {
        return look.rows().rows().stream().anyMatch(row -> row.pos().equals(pos));
    }

    /**
     * Off any ship, a player within {@code station.range} (8) of a Station Anchor standing in the world has its station as the grid
     * (grid-world-station, the owner's answer {@code cp-no-ship}): the rows are the block entities a fill from the heart reaches, the
     * anchor, a chest and a Gravity Generator, not a wired plate (hidden) nor a chest one air block apart; the grid is a world station by
     * its name; {@code debug grid} gives the heart line and the walk's count. A player 8.5 blocks off has no grid.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aWorldStandingAnchorsMachinesAreListed(GameTestHelper helper) {
        BlockPos pos = new BlockPos(750_000, 230, 3_000);
        TestAreas.inLoadedArea(helper, pos, 5, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            StationAnchorBlockEntity anchor = worldAnchor(space, pos, "Waystone");
            space.setBlock(pos.east(), Blocks.CHEST.defaultBlockState(), 3);
            space.setBlock(pos.east(2), ModBlocks.GRAVITY_GENERATOR.get().defaultBlockState(), 3);
            space.setBlock(pos.west(), ModBlocks.WIRED_HULL_PLATE.get().defaultBlockState(), 3);
            BlockPos apart = pos.east(4);
            space.setBlock(apart, Blocks.CHEST.defaultBlockState(), 3);
            ServerPlayer near = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY(), pos.getZ() + 6.5);
            ServerPlayer far = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY(), pos.getZ() + 9.0);
            // A block entity placed now loads (and the anchor joins the station hearts) as the level next ticks its block entities.
            helper.runAfterDelay(2, () -> {
                try {
                    withSable(near, null, () -> withSable(far, null, () -> {
                        Grids.GridRef ref = Grids.of(near);
                        helper.assertTrue(ref != null && ref.heart() == anchor && ref.ship() == null,
                                "a player 6 blocks from a world-standing anchor has the grid " + ref + ", not the anchor's (hearts loaded here: "
                                        + com.voidreclaimer.station.Stations.hearts(space).size() + ")");
                        helper.assertTrue(Grids.of(far) == null, "a player 8.5 blocks from the anchor has the grid " + Grids.of(far));
                        GridCensus.Look look = GridCensus.of(space, anchor, 0);
                        helper.assertTrue(lists(look, pos) && lists(look, pos.east()) && lists(look, pos.east(2)),
                                "the station's anchor, chest and generator are not all listed: " + look);
                        helper.assertFalse(lists(look, pos.west()), "the wired plate, hidden, is listed: " + look);
                        helper.assertFalse(lists(look, apart), "the chest an air block apart is listed: " + look);
                        helper.assertTrue(look.reached() == 4 && look.seen() == 4, "the fill reached " + look.reached() + " blocks and saw "
                                + look.seen() + " block entities, not the anchor, chest, generator and plate: " + look);
                        GridCensus.Gathered gathered = GridCensus.gather(near, ref);
                        helper.assertTrue(gathered.grid().kind().equals(GridInfo.WORLD_STATION) && gathered.grid().name().equals(java.util.Optional.of("Waystone")),
                                "the grid is not the world station Waystone: " + gathered.grid());
                        String name = near.getGameProfile().getName();
                        List<String> lines = debugGrid(near);
                        helper.assertTrue(lines.size() >= 6 && lines.get(5).startsWith("Drones: 0 linked here") && lines.get(0).equals(name + "'s grid: station \"Waystone\" standing in the world, its heart a "
                                + id(ModBlocks.STATION_ANCHOR.get()) + " at 750000 230 3000, 6.0 blocks off (a station's range is 8.0)"),
                                "debug grid's heart line is wrong: " + lines);
                        helper.assertTrue(lines.get(1).matches("Walked now in [0-9.]+ ms: 4 block entities seen \\(in 4 blocks reached from its heart, at most "
                                + anchor.maxBlocks() + ", and 0 carriers and joined places walked past them, loaded chunks only\\), 1 hidden"), "debug grid's walk line is wrong: " + lines.get(1));
                    }));
                    helper.succeed();
                } finally {
                    TestPlayers.remove(near);
                    TestPlayers.remove(far);
                    for (BlockPos at : List.of(pos.west(), pos, pos.east(), pos.east(2), apart)) {
                        space.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                    }
                }
            });
        });
    }

    /**
     * The fill from a world station's heart stops at a chunk that is not loaded, and loads nothing: a line of blocks from the anchor to
     * the last block of the loaded area lists the chest at its end, and the chunk past it is still not loaded after the walk.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aWorldStationsFillStopsAtAnUnloadedChunk(GameTestHelper helper) {
        BlockPos pos = new BlockPos(751_000, 230, 3_000);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            int cz = pos.getZ() >> 4;
            int edge = (pos.getX() >> 4) + 1;
            while (edge <= (pos.getX() >> 4) + 8 && space.getChunkSource().getChunkNow(edge, cz) != null) {
                edge++;
            }
            int unloaded = edge;
            helper.assertTrue(space.getChunkSource().getChunkNow(unloaded, cz) == null, "no chunk within 8 east of the test is unloaded");
            int endX = (unloaded << 4) - 1;
            BlockPos chest = new BlockPos(endX, pos.getY(), pos.getZ());
            StationAnchorBlockEntity anchor = worldAnchor(space, pos, "Edgeward");
            // No neighbour or shape updates (2 | 16): those read the next block over, which past the line would load its chunk.
            int quiet = net.minecraft.world.level.block.Block.UPDATE_CLIENTS | net.minecraft.world.level.block.Block.UPDATE_KNOWN_SHAPE;
            for (int x = pos.getX() + 1; x <= endX; x++) {
                BlockPos at = new BlockPos(x, pos.getY(), pos.getZ());
                space.setBlock(at, Blocks.AIR.defaultBlockState(), quiet);
                space.setBlock(at, x == endX ? Blocks.CHEST.defaultBlockState() : Blocks.IRON_BLOCK.defaultBlockState(), quiet);
            }
            Runnable tidy = () -> {
                for (int x = pos.getX() + 1; x <= endX; x++) {
                    space.setBlock(new BlockPos(x, pos.getY(), pos.getZ()), Blocks.AIR.defaultBlockState(), quiet);
                }
                space.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            };
            // Whatever placing the line touched past it is let go first: the walk starts with the chunk past the line not loaded.
            fillPastTheEdge(helper, space, anchor, unloaded, cz, chest, endX - pos.getX() + 1, tidy, 100);
        });
    }

    /** Waits (at most {@code left} ticks) for chunk {@code unloaded} to be let go, then walks the station and checks the fill stopped there. */
    private static void fillPastTheEdge(GameTestHelper helper, ServerLevel space, StationAnchorBlockEntity anchor, int unloaded, int cz, BlockPos chest,
            int line, Runnable tidy, int left) {
        if (space.getChunkSource().getChunkNow(unloaded, cz) != null || space.getChunkSource().hasChunk(unloaded, cz)) {
            if (left <= 0) {
                tidy.run();
                helper.fail("the chunk past the line stayed loaded for 100 ticks after the line was placed");
                return;
            }
            helper.runAfterDelay(1, () -> fillPastTheEdge(helper, space, anchor, unloaded, cz, chest, line, tidy, left - 1));
            return;
        }
        try {
            GridCensus.Look look = GridCensus.of(space, anchor, 0);
            helper.assertFalse(space.getChunkSource().hasChunk(unloaded, cz) || space.getChunkSource().getChunkNow(unloaded, cz) != null,
                    "the station's fill loaded the chunk past the loaded area");
            helper.assertTrue(lists(look, chest), "the chest at the loaded area's edge is not listed: " + look);
            helper.assertTrue(look.reached() >= line, "the fill reached " + look.reached() + " blocks, short of the line's " + line);
            helper.succeed();
        } finally {
            tidy.run();
        }
    }

    /**
     * Two asks within {@link GridCensus#MAX_AGE} share one fill of a world station: the second, through a fresh grid, is the same look,
     * which does not list a chest placed in between; a look taken now does.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void twoAsksOfAWorldStationShareOneFill(GameTestHelper helper) {
        BlockPos pos = new BlockPos(752_000, 230, 3_000);
        TestAreas.inLoadedArea(helper, pos, 3, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            StationAnchorBlockEntity anchor = worldAnchor(space, pos, "Twice");
            space.setBlock(pos.east(), Blocks.CHEST.defaultBlockState(), 3);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY(), pos.getZ() + 3.5);
            helper.runAfterDelay(2, () -> {
                try {
                    withSable(player, null, () -> {
                        helper.assertTrue(Grids.of(player) != null, "a player 3 blocks from a world-standing anchor has no grid");
                        GridCensus.Look first = GridCensus.of(Grids.of(player));
                        space.setBlock(pos.west(), Blocks.CHEST.defaultBlockState(), 3);
                        GridCensus.Look second = GridCensus.of(Grids.of(player));
                        helper.assertTrue(second == first, "a second ask in the same tick filled the station again: " + first + " then " + second);
                        helper.assertFalse(lists(second, pos.west()), "the shared look lists a chest placed after it was taken");
                        GridCensus.Look now = GridCensus.of(space, anchor, 0);
                        helper.assertTrue(now != first && lists(now, pos.west()), "a look taken now does not list the chest placed since: " + now);
                    });
                    helper.succeed();
                } finally {
                    TestPlayers.remove(player);
                    for (BlockPos at : List.of(pos.west(), pos, pos.east())) {
                        space.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                    }
                }
            });
        });
    }
}
