package com.voidreclaimer.gametest.control;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.control.ControlReach;
import com.voidreclaimer.control.GridCensus;
import com.voidreclaimer.control.Grids;
import com.voidreclaimer.gametest.ships.AeronauticsGameTests;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestGrids;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.link.FarScreenPlaces;
import com.voidreclaimer.link.FarScreens;
import com.voidreclaimer.link.RelayList;
import com.voidreclaimer.link.Relays;
import com.voidreclaimer.probe.ProbeLauncherBlockEntity;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.Aboard;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.space.hold.Holds;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/**
 * The Control Panel's reach check ({@code control/ControlReach}), the gates every write from afar passes: each test asks it of one place
 * and reads the gate it stopped at, and the refusal's words, which state the rule. The network comes from a lit relay row noted where the
 * body is (its block in a chunk far off, so nothing sweeps it), taken off again at the end and after the batch. The tests stand 10,000
 * blocks apart along z, past two relays' reach, so one test's relay never reaches another's place.
 */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class ControlReachGameTests {
    private ControlReachGameTests() {}

    private static final String BATCH = "control_reach";
    private static final UUID FAR_ROW_RELAY = new UUID(751_000L, 1L);
    private static final UUID SHIP_RELAY = new UUID(753_000L, 1L);
    private static final UUID GRID_RELAY = new UUID(754_000L, 1L);

    @AfterBatch(batch = BATCH)
    public static void afterReach(ServerLevel level) {
        ServerLevel space = level.getServer().getLevel(ModDimensions.DEEP_SPACE);
        if (space != null) {
            forget(space);
        }
    }

    private static void forget(ServerLevel space) {
        space.setData(ModAttachments.RELAYS, Relays.of(space).without(FAR_ROW_RELAY).without(SHIP_RELAY).without(GRID_RELAY));
    }

    /** A lit relay row where {@code at} is, its block in a chunk far off that no test loads. */
    private static void relayAt(ServerLevel space, UUID id, Vec3 at) {
        Relays.note(space, new RelayList.Entry(id, new BlockPos((int) at.x, 80, 900_000), at, true, Optional.empty()));
    }

    private static ResourceLocation id(Block block) {
        return BuiltInRegistries.BLOCK.getKey(block);
    }

    private static String key(ControlReach.Reached reached) {
        return reached.refusal() == null ? "nothing (reached)"
                : reached.refusal().getContents() instanceof TranslatableContents translatable ? translatable.getKey() : reached.refusal().getString();
    }

    /** That the check of {@code place} stopped at {@code gate}, saying {@code why} (a key under {@code message.void_reclaimer.control.}). */
    private static void refused(GameTestHelper helper, ServerPlayer player, GlobalPos place, ResourceLocation block, int gate, String why, String what) {
        ControlReach.Reached reached = ControlReach.check(player, place, block);
        helper.assertTrue(reached.stoppedAt() == gate, what + " stopped at \"" + reached.gate() + "\", not \"" + ControlReach.GATES.get(gate) + "\"");
        String want = "message.void_reclaimer.control." + why;
        helper.assertTrue(want.equals(key(reached)), what + " said " + key(reached) + ", want " + want);
        helper.assertTrue(reached.block() == null, what + " was refused but handed a block to write to");
    }

    /**
     * A Probe Launcher on the far screens list is reached only while it is listed and the network reaches it: unlisted it is refused as
     * not listed, listed with no relay as out of reach, and over a relay it is reached, handing its own block entity. A spectator and a
     * dead body are refused the same block at the first gate, and a check off the server thread is refused loudly, never walked. A block
     * the row names rightly but with no block entity (a stone) is "gone".
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = BATCH)
    public static void aFarListRowIsReachedOnlyListedAndInReachAndNotBySpectatorsOrTheDead(GameTestHelper helper) {
        BlockPos pos = new BlockPos(751_000, 80, 3_000);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(pos, ModBlocks.PROBE_LAUNCHER.get().defaultBlockState(), 3);
            BlockPos bare = pos.above();
            level.setBlock(bare, Blocks.STONE.defaultBlockState(), 3);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 2, pos.getZ() + 20.5);
            GlobalPos place = GlobalPos.of(level.dimension(), pos);
            ResourceLocation launcher = id(ModBlocks.PROBE_LAUNCHER.get());
            try {
                player.setData(ModAttachments.FAR_SCREENS, FarScreens.NONE);
                level.setData(ModAttachments.RELAYS, Relays.of(level).without(FAR_ROW_RELAY));
                refused(helper, player, place, launcher, ControlReach.LISTED, "not_listed", "a launcher on no list");
                FarScreenPlaces.note(player, place);
                refused(helper, player, place, launcher, ControlReach.NETWORK, "out_of_reach", "a listed launcher no relay reaches");
                relayAt(level, FAR_ROW_RELAY, player.position());
                ControlReach.Reached reached = ControlReach.check(player, place, launcher);
                helper.assertTrue(reached.reached() && reached.stoppedAt() == ControlReach.GATES.size(),
                        "a listed launcher in reach was refused at \"" + reached.gate() + "\": " + key(reached));
                helper.assertTrue(reached.block() instanceof ProbeLauncherBlockEntity && reached.block() == level.getBlockEntity(pos) && reached.level() == level,
                        "a reached launcher handed " + reached.block() + " in " + reached.level());
                player.setGameMode(GameType.SPECTATOR);
                refused(helper, player, place, launcher, ControlReach.ALIVE, "out_of_reach", "a spectator's write");
                player.setGameMode(GameType.SURVIVAL);
                player.setHealth(0f);
                refused(helper, player, place, launcher, ControlReach.ALIVE, "out_of_reach", "a dead body's write");
                player.setHealth(player.getMaxHealth());

                refused(helper, player, GlobalPos.of(level.dimension(), bare), id(Blocks.STONE), ControlReach.SAME, "gone",
                        "a stone, the block its row names but with no block entity");

                CompletableFuture<ControlReach.Reached> off = CompletableFuture.supplyAsync(() -> ControlReach.check(player, place, launcher));
                try {
                    ControlReach.Reached walked = off.join();
                    helper.fail("a check off the server thread was walked, to \"" + walked.gate() + "\"");
                } catch (CompletionException thrown) {
                    helper.assertTrue(thrown.getCause() instanceof IllegalStateException, "a check off the server thread threw " + thrown.getCause());
                }
                helper.succeed();
            } finally {
                level.setData(ModAttachments.RELAYS, Relays.of(level).without(FAR_ROW_RELAY));
                player.setData(ModAttachments.FAR_SCREENS, FarScreens.NONE);
                level.removeBlock(bare, false);
                level.removeBlock(pos, false);
                TestPlayers.remove(player);
            }
        });
    }

    /**
     * A listed place whose chunk is not loaded is refused as not loaded, and the check loads nothing: the chunk is not there before or
     * after, and the level holds as many chunks. A place in a dimension that is not loaded is refused at its own gate.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = BATCH)
    public static void anUnloadedPlaceIsRefusedAndNothingIsLoadedForIt(GameTestHelper helper) {
        BlockPos pos = new BlockPos(752_000, 80, 13_000);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 2, pos.getZ() + 0.5);
            BlockPos far = new BlockPos(752_000, 80, 913_000);
            ChunkPos chunk = new ChunkPos(far);
            GlobalPos place = GlobalPos.of(level.dimension(), far);
            ResourceLocation launcher = id(ModBlocks.PROBE_LAUNCHER.get());
            try {
                player.setData(ModAttachments.FAR_SCREENS, FarScreens.NONE);
                FarScreenPlaces.note(player, place);
                helper.assertTrue(player.getData(ModAttachments.FAR_SCREENS).has(place), "the unloaded place did not join the list");
                helper.assertFalse(level.getChunkSource().hasChunk(chunk.x, chunk.z), "the far place's chunk was loaded before the check");
                int before = level.getChunkSource().getLoadedChunksCount();
                refused(helper, player, place, launcher, ControlReach.CHUNK, "not_loaded", "a listed place in a chunk not loaded");
                int after = level.getChunkSource().getLoadedChunksCount();
                helper.assertFalse(level.getChunkSource().hasChunk(chunk.x, chunk.z), "the check loaded the far place's chunk");
                helper.assertTrue(after == before, "the check loaded " + (after - before) + " chunks");

                GlobalPos nowhere = GlobalPos.of(ResourceKey.create(Registries.DIMENSION, VoidReclaimer.id("control_reach_nowhere")), pos);
                refused(helper, player, nowhere, launcher, ControlReach.DIMENSION, "not_loaded", "a place in a dimension not loaded");
                helper.succeed();
            } finally {
                player.setData(ModAttachments.FAR_SCREENS, FarScreens.NONE);
                TestPlayers.remove(player);
            }
        });
    }

    /**
     * A listed launcher aboard a ship is reached while the ship is there; the moment the ship is removed its plot lingers, and the launcher
     * is refused as not loaded at the lingering gate, before its chunk is asked: its blocks are nowhere in the world now. A row that names
     * another ship (as when Sable hands a removed ship's plot to a new one, its own launcher at the same place) is not listed, and leaves
     * the list; noted again, the row keeps this ship.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = BATCH)
    public static void aBlockInARemovedShipsLingeringPlotIsRefused(GameTestHelper helper) {
        BlockPos pos = new BlockPos(753_000, 80, 23_000);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 1, new Quaterniond(), (level, top) -> level.setBlock(top, ModBlocks.PROBE_LAUNCHER.get().defaultBlockState(), 3));
            boolean removed = false;
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 3, pos.getZ() + 20.5);
            try {
                BlockPos plot = null;
                for (BlockEntity entity : Ships.entitiesOf(space, deck.ship())) {
                    if (entity instanceof ProbeLauncherBlockEntity) {
                        plot = entity.getBlockPos();
                    }
                }
                helper.assertTrue(plot != null, "no launcher aboard the deck");
                GlobalPos place = GlobalPos.of(space.dimension(), plot);
                ResourceLocation launcher = id(ModBlocks.PROBE_LAUNCHER.get());
                relayAt(space, SHIP_RELAY, player.position());
                player.setData(ModAttachments.FAR_SCREENS, FarScreens.NONE.with(place, Optional.of(launcher), Optional.of(new UUID(753_000L, 9L))));
                refused(helper, player, place, launcher, ControlReach.LISTED, "not_listed", "a launcher listed aboard another ship, in the plot it had");
                helper.assertFalse(player.getData(ModAttachments.FAR_SCREENS).has(place), "the row naming another ship stayed on the list");
                FarScreenPlaces.note(player, place);
                helper.assertTrue(player.getData(ModAttachments.FAR_SCREENS).ship(place).equals(Optional.of(deck.ship().getUniqueId())),
                        "the noted row keeps " + player.getData(ModAttachments.FAR_SCREENS).ship(place) + ", not the deck " + deck.ship().getUniqueId());
                ControlReach.Reached aboard = ControlReach.check(player, place, launcher);
                helper.assertTrue(aboard.reached(), "a listed launcher aboard a ship in reach was refused at \"" + aboard.gate() + "\": " + key(aboard));
                deck.remove(space);
                removed = true;
                // In the same tick: another test's new ship could take the freed plot a few ticks later.
                helper.assertTrue(Ships.lingering(space, plot), "the removed deck's plot is not lingering at " + plot);
                refused(helper, player, place, launcher, ControlReach.LINGERING, "not_loaded", "a launcher in a removed ship's plot");
                helper.succeed();
            } finally {
                if (!removed) {
                    deck.remove(space);
                }
                space.setData(ModAttachments.RELAYS, Relays.of(space).without(SHIP_RELAY));
                player.setData(ModAttachments.FAR_SCREENS, FarScreens.NONE);
                TestPlayers.remove(player);
            }
        });
    }

    /**
     * A block of the player's grid (the {@link TestGrids} deck they are held on), on no far list, is reached with no relay, the ship being
     * the one the body is aboard, its Control row in reach at full signal (n1211w-idea-cp-reach-aboard), and over a relay too; a wired plate of the same ship, which the grid hides, is not listed; a bell an addon's listener lists as a row of its own
     * kind ({@link TestEventListeners#GRID_EDIT}) is not listed, the row being shown and not written through. The chest swapped for a wired
     * plate is not listed while the census (up to {@link GridCensus#MAX_AGE} ticks old) still names the chest there; swapped for a barrel,
     * the chest is "gone" and the barrel not listed until the next census lists it, then reached.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = BATCH)
    public static void aGridBlockIsReachedAndOneSwappedHiddenOrAddedIsNot(GameTestHelper helper) {
        BlockPos pos = new BlockPos(754_000, 230, 33_000);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            TestGrids.Grid grid = TestGrids.build(space, pos);
            helper.runAfterDelay(5, () -> {
                Vec3 at = grid.deck().world(grid.deck().local(1.0, 0.0, 1.0));
                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.x, at.y, at.z);
                Function<Player, SubLevel> sables = Aboard.trackedBy;
                Runnable done = () -> {
                    Aboard.trackedBy = sables;
                    space.setData(ModAttachments.RELAYS, Relays.of(space).without(GRID_RELAY));
                    Holds.release(player);
                    TestPlayers.remove(player);
                    grid.remove(space);
                };
                boolean later = false;
                try {
                    player.setData(ModAttachments.FAR_SCREENS, FarScreens.NONE);
                    Holds.hold(player, grid.deck().ship(), Direction.UP, HeldDecks.PULL);
                    // Sable counts the player on no ship: the hold is the only way onto the grid.
                    Aboard.trackedBy = who -> who == player ? null : sables.apply(who);
                    helper.assertTrue(Grids.of(player) != null && Grids.of(player).ship() == grid.deck().ship(), "the held player has no grid");
                    BlockPos chest = null;
                    BlockPos plate = null;
                    for (BlockEntity entity : Ships.entitiesOf(space, grid.deck().ship())) {
                        if (entity.getBlockState().is(Blocks.CHEST)) {
                            chest = entity.getBlockPos();
                        } else if (entity.getBlockState().is(ModBlocks.WIRED_HULL_PLATE.get())) {
                            plate = entity.getBlockPos();
                        }
                    }
                    helper.assertTrue(chest != null && plate != null, "the deck has no chest or no wired plate: " + chest + ", " + plate);
                    GlobalPos chestAt = GlobalPos.of(space.dimension(), chest);
                    // The ship the body is aboard is in reach with no relay (n1211w-idea-cp-reach-aboard), and its row says so.
                    ControlReach.Reached aboard = ControlReach.check(player, chestAt, id(Blocks.CHEST));
                    helper.assertTrue(aboard.reached(), "a chest of the ship the body is aboard, with no relay, was refused at \"" + aboard.gate() + "\": " + key(aboard));
                    helper.assertTrue(ControlReach.aboard(player, chestAt, id(Blocks.CHEST)::equals), "the chest is not counted aboard");
                    com.voidreclaimer.network.ControlRowsPayload.Row chestRow = com.voidreclaimer.control.ControlRows.of(player).sections().get(0).rows().stream()
                            .filter(row -> row.place().equals(chestAt)).findFirst().orElse(null);
                    helper.assertTrue(chestRow != null && com.voidreclaimer.link.FarScreenRow.READY.equals(chestRow.status()) && chestRow.strength() == 1f,
                            "the chest's row aboard, with no relay, is not in reach at full signal: " + chestRow);
                    relayAt(space, GRID_RELAY, player.position());
                    ControlReach.Reached reached = ControlReach.check(player, chestAt, id(Blocks.CHEST));
                    helper.assertTrue(reached.reached() && reached.block() == space.getBlockEntity(chest),
                            "a grid chest in reach was refused at \"" + reached.gate() + "\": " + key(reached));
                    refused(helper, player, GlobalPos.of(space.dimension(), plate), id(ModBlocks.WIRED_HULL_PLATE.get()), ControlReach.LISTED, "not_listed",
                            "a wired plate the grid hides");

                    // The listener adds a bell row of its own kind where the player stands, in the world.
                    BlockPos bell = player.blockPosition();
                    BlockState was = space.getBlockState(bell);
                    space.setBlock(bell, Blocks.BELL.defaultBlockState(), 3);
                    player.addTag(TestEventListeners.GRID_EDIT);
                    try {
                        refused(helper, player, GlobalPos.of(space.dimension(), bell), id(Blocks.BELL), ControlReach.LISTED, "not_listed",
                                "a bell an addon's row of its own kind lists");
                    } finally {
                        player.removeTag(TestEventListeners.GRID_EDIT);
                        space.setBlock(bell, was, 3);
                    }

                    space.setBlock(chest, Blocks.AIR.defaultBlockState(), 3);
                    space.setBlock(chest, ModBlocks.WIRED_HULL_PLATE.get().defaultBlockState(), 3);
                    refused(helper, player, chestAt, id(ModBlocks.WIRED_HULL_PLATE.get()), ControlReach.LISTED, "not_listed",
                            "a wired plate the grid hides, set where a listed chest stood, inside the census's age");

                    space.setBlock(chest, Blocks.AIR.defaultBlockState(), 3);
                    space.setBlock(chest, Blocks.BARREL.defaultBlockState(), 3);
                    refused(helper, player, chestAt, id(Blocks.CHEST), ControlReach.SAME, "gone", "a chest swapped for a barrel since it was listed");
                    refused(helper, player, chestAt, id(Blocks.BARREL), ControlReach.LISTED, "not_listed", "the barrel while the census still names the chest");
                    BlockPos barrelAt = chest;
                    helper.runAfterDelay(GridCensus.MAX_AGE + 1, () -> {
                        try {
                            ControlReach.Reached barrel = ControlReach.check(player, chestAt, id(Blocks.BARREL));
                            helper.assertTrue(barrel.reached() && barrel.block() == space.getBlockEntity(barrelAt),
                                    "the barrel in the chest's place, after a new census, was refused at \"" + barrel.gate() + "\": " + key(barrel));
                            helper.succeed();
                        } finally {
                            done.run();
                        }
                    });
                    later = true;
                } finally {
                    if (!later) {
                        done.run();
                    }
                }
            });
        });
    }
}
