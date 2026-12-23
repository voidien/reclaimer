package com.voidreclaimer.gametest.control;

import com.voidreclaimer.control.ControlReach;
import com.voidreclaimer.control.ControlRows;
import com.voidreclaimer.control.Grids;
import com.voidreclaimer.control.RelayGrids;
import com.voidreclaimer.debug.ControlWriteDebug;
import com.voidreclaimer.debug.GridReadout;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestGrids;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.ships.AeronauticsGameTests;
import com.voidreclaimer.link.RelayBlockEntity;
import com.voidreclaimer.link.RelayList;
import com.voidreclaimer.link.Relays;
import com.voidreclaimer.network.ControlRowsPayload;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.Aboard;
import com.voidreclaimer.ship.MagClampBlock;
import com.voidreclaimer.ship.MagClampBlockEntity;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.space.ModDimensions;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Grid part 4 ({@code control/RelayGrids}): the grids the player's relays reach, listed below its own. A lit relay in reach puts its
 * ship's grid in the answer and lets a write through; one out of reach does not; a relay whose ship is not loaded gives a header alone and
 * loads nothing; at most 8 far grids. In a batch of their own: their lit relays are nodes of every signal read while they stand.
 */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class GridRelayGameTests {
    private static final ResourceLocation CHEST = ResourceLocation.withDefaultNamespace("chest");

    private GridRelayGameTests() {}

    private static ServerLevel space(GameTestHelper helper) {
        return helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
    }

    private static List<ControlRowsPayload.Section> sections(ServerPlayer player, ResourceLocation kind) {
        return ControlRows.of(player).sections().stream().filter(section -> section.kind().equals(kind)).toList();
    }

    /**
     * The test deck's Relay lit, a player 20 blocks off it on no grid: the deck's grid is a "VIA RELAY" section holding its chest, and a
     * write to the chest passes every gate; carried 100,000 blocks off, out of the relay's reach, the section is gone and the write stops at
     * the network's gate. {@code debug grid} names the far grid.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "grid_relays")
    public static void aLitRelayInReachListsItsShipsGridAndOneOutOfReachDoesNot(GameTestHelper helper) {
        BlockPos pos = new BlockPos(921_000, 230, 3_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            TestGrids.Grid grid = TestGrids.build(space, pos);
            RelayBlockEntity relay = null;
            BlockPos chest = null;
            for (BlockEntity entity : Ships.entitiesOf(space, grid.deck().ship())) {
                if (entity instanceof RelayBlockEntity found) {
                    relay = found;
                } else if (entity instanceof ChestBlockEntity) {
                    chest = entity.getBlockPos();
                }
            }
            RelayBlockEntity lit = relay;
            GlobalPos chestPlace = chest == null ? null : GlobalPos.of(space.dimension(), chest);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 4, pos.getZ() + 20.5);
            Function<Player, SubLevel> sables = Aboard.trackedBy;
            Aboard.trackedBy = who -> who == player ? null : sables.apply(who);
            Runnable tidy = () -> {
                Aboard.trackedBy = sables;
                TestPlayers.remove(player);
                grid.remove(space);
            };
            try {
                helper.assertTrue(lit != null && chestPlace != null, "the test deck has no Relay or chest");
                helper.assertTrue(Grids.of(player) == null, "the player is on a grid of its own");
                lit.energy().receiveEnergy(600, false);
            } catch (RuntimeException failed) {
                tidy.run();
                throw failed;
            }
            UUID id = lit.id();
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(Relays.of(space).find(id).filter(RelayList.Entry::lit).filter(entry -> entry.ship().isPresent()).isPresent(),
                            "the deck's Relay did not light up aboard"))
                    .thenExecute(() -> {
                        try {
                            List<ControlRowsPayload.Section> far = sections(player, ControlRowsPayload.RELAY_GRID);
                            helper.assertTrue(far.size() == 1, "a lit relay in reach gives " + far.size() + " far grids, not 1: " + ControlRows.of(player).sections());
                            helper.assertTrue(far.get(0).rows().stream().anyMatch(row -> row.place().equals(chestPlace)),
                                    "the far grid does not list the deck's chest: " + far.get(0).rows());
                            helper.assertTrue(far.get(0).rows().size() <= RelayGrids.MOST_ROWS && far.get(0).name().isPresent(),
                                    "the far grid is over its cap or has no name: " + far.get(0));
                            helper.assertTrue(sections(player, ControlRowsPayload.RELAY_GRID_UNLOADED).isEmpty(), "a loaded ship's grid is listed as not loaded");
                            ControlReach.Reached write = ControlReach.check(player, chestPlace, CHEST);
                            helper.assertTrue(write.reached(), "a write to a far grid's chest stopped at: " + write.gate());
                            List<String> lines = GridReadout.lines(player);
                            helper.assertTrue(lines.contains("Far grids listed: 1 (at most 8, 64 rows each)"), "debug grid does not name the far grid: " + lines);

                            // An addon's listener drops the chest from the far grid (the review's S1): still in reach, no longer listed, so
                            // the network gate's far-grid check alone refuses it.
                            player.addTag(TestEventListeners.GRID_EDIT);
                            try {
                                helper.assertTrue(sections(player, ControlRowsPayload.RELAY_GRID).stream().flatMap(section -> section.rows().stream())
                                        .noneMatch(row -> row.place().equals(chestPlace)), "the listener did not drop the chest from the far grid");
                                ControlReach.Reached unlisted = ControlReach.check(player, chestPlace, CHEST);
                                helper.assertTrue(unlisted.stoppedAt() == ControlReach.NETWORK,
                                        "a write to a chest in reach that no far grid lists stopped at: " + unlisted.gate());
                                List<String> why = ControlWriteDebug.networkLines(player, space, chestPlace, CHEST);
                                helper.assertTrue(why.size() == 2 && why.get(0).startsWith("  the network from the body: reached,")
                                        && why.get(1).startsWith("  listed on a far grid: no"), "debug control write's network lines: " + why);
                            } finally {
                                player.removeTag(TestEventListeners.GRID_EDIT);
                            }

                            player.teleportTo(pos.getX() + 100_000.5, pos.getY(), pos.getZ() + 0.5);
                            helper.assertTrue(sections(player, ControlRowsPayload.RELAY_GRID).isEmpty(), "a relay out of reach still lists its ship's grid");
                            ControlReach.Reached far2 = ControlReach.check(player, chestPlace, CHEST);
                            helper.assertTrue(far2.stoppedAt() == ControlReach.NETWORK, "a write to an unreached far grid stopped at: " + far2.gate());
                            List<String> farWhy = ControlWriteDebug.networkLines(player, space, chestPlace, CHEST);
                            helper.assertTrue(farWhy.get(0).startsWith("  the network from the body: not reached"), "out of reach, the network lines: " + farWhy);
                        } finally {
                            tidy.run();
                        }
                    })
                    .thenSucceed();
        });
    }

    /**
     * The review of grid-relays (M1): the test deck, its Relay lit, clamps a wreck with a chest and no relay of its own. The far grid lists
     * the wreck's chest after the deck's own rows, and a write to it passes every gate, as the answer lists it.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "grid_relays")
    public static void aWriteToAChestOnAShipTheRelayShipClampsPasses(GameTestHelper helper) {
        BlockPos pos = new BlockPos(926_000, 230, 3_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            // The wreck first, west of where the deck's clamp will face: an iron block and a chest, a ship of its own.
            BlockPos face = pos.offset(-TestGrids.HALF - 1, 1, 1);
            space.setBlock(face, Blocks.IRON_BLOCK.defaultBlockState(), 2);
            space.setBlock(face.west(), Blocks.AIR.defaultBlockState(), 2);
            space.setBlock(face.west(), Blocks.CHEST.defaultBlockState(), 2);
            var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(face, space, 100, null);
            ServerSubLevel wreck = SubLevelAssemblyHelper.assembleBlocks(space, face, gathered.blocks(), gathered.boundingBox());
            helper.assertTrue(wreck != null, "the wreck was not made");
            wreck.setName("vr_test_" + pos.getX() + "_wreck");
            TestGrids.Grid grid = TestGrids.build(space, pos, (level, top) -> level.setBlock(top.offset(-TestGrids.HALF, 0, 1),
                    ModBlocks.MAG_CLAMP.get().defaultBlockState().setValue(MagClampBlock.FACING, Direction.WEST), 2));
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 4, pos.getZ() + 20.5);
            Function<Player, SubLevel> sables = Aboard.trackedBy;
            Aboard.trackedBy = who -> who == player ? null : sables.apply(who);
            Runnable tidy = () -> {
                Aboard.trackedBy = sables;
                TestPlayers.remove(player);
                grid.remove(space);
                if (!wreck.isRemoved()) {
                    new HeldDecks.Deck(wreck, Vec3.ZERO).remove(space);
                }
            };
            RelayBlockEntity relay = null;
            MagClampBlockEntity clamp = null;
            BlockPos chest = null;
            try {
                for (BlockEntity entity : Ships.entitiesOf(space, grid.deck().ship())) {
                    if (entity instanceof RelayBlockEntity found) {
                        relay = found;
                    } else if (entity instanceof MagClampBlockEntity found) {
                        clamp = found;
                    }
                }
                for (BlockEntity entity : Ships.entitiesOf(space, wreck)) {
                    if (entity instanceof ChestBlockEntity) {
                        chest = entity.getBlockPos();
                    }
                }
                helper.assertTrue(relay != null && clamp != null && chest != null, "the deck has no Relay or clamp, or the wreck no chest");
                clamp.setComputerOn(true);
                MagClampBlockEntity.Status locked = clamp.lock();
                helper.assertTrue(locked == MagClampBlockEntity.Status.LOCKED && clamp.jointHolds(), "the deck's clamp did not lock to the wreck: " + locked);
                relay.energy().receiveEnergy(600, false);
            } catch (RuntimeException failed) {
                tidy.run();
                throw failed;
            }
            UUID id = relay.id();
            GlobalPos wreckChest = GlobalPos.of(space.dimension(), chest);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(Relays.of(space).find(id).filter(RelayList.Entry::lit).filter(entry -> entry.ship().isPresent()).isPresent(),
                            "the deck's Relay did not light up aboard"))
                    .thenExecute(() -> {
                        try {
                            List<ControlRowsPayload.Section> far = sections(player, ControlRowsPayload.RELAY_GRID);
                            // The batch's other lit deck may be listed too: only that some far grid lists the wreck's chest counts.
                            helper.assertTrue(far.stream().flatMap(section -> section.rows().stream()).anyMatch(row -> row.place().equals(wreckChest)),
                                    "the far grid does not list the clamped wreck's chest: " + far);
                            ControlReach.Reached write = ControlReach.check(player, wreckChest, CHEST);
                            helper.assertTrue(write.reached(), "a write to the clamped wreck's chest the far grid lists stopped at: " + write.gate());
                        } finally {
                            tidy.run();
                        }
                    })
                    .thenSucceed();
        });
    }

    /**
     * Nine lit relays on ships that are not loaded, and one dark one, all in reach: eight headers alone, "VIA RELAY" named by the relay's
     * place, the weakest left out, the dark one never listed, and no chunk is loaded for any of them.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "grid_relays")
    public static void relaysOnShipsNotLoadedGiveHeadersAloneAtMostEightAndLoadNothing(GameTestHelper helper) {
        // Far off the other relay tests: a relay lit by one of them within its 2,048 blocks would take one of the eight places.
        BlockPos pos = new BlockPos(922_000, 230, 63_000);
        ServerLevel space = space(helper);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            List<UUID> placed = new ArrayList<>();
            List<ChunkPos> chunks = new ArrayList<>();
            try {
                // The nearer, the stronger: relay 0 is nearest, relay 8 farthest, so relay 8 is the one past the cap; a dark relay
                // (number 9) stands nearer than them all, on the ship of the lowest id, so it would come first if it counted, whether the
                // signal is stronger nearer or the same at every one of them (then the ship's id decides).
                for (int i = 0; i < 10; i++) {
                    Vec3 at = new Vec3(pos.getX() + (i == 9 ? 860 : 900 + i * 40) + 0.5, pos.getY(), pos.getZ() + 0.5);
                    UUID id = new UUID(922_000L, i);
                    space.setData(ModAttachments.RELAYS, Relays.of(space).with(new RelayList.Entry(id, BlockPos.containing(at), at, i != 9,
                            Optional.of(i == 9 ? new UUID(922_000L, 9) : new UUID(922_001L, i)))));
                    placed.add(id);
                    chunks.add(new ChunkPos(BlockPos.containing(at)));
                }
                for (ChunkPos chunk : chunks) {
                    helper.assertTrue(!space.hasChunk(chunk.x, chunk.z), "a far relay's chunk is loaded before the read: " + chunk);
                }
                List<ControlRowsPayload.Section> sections = ControlRows.of(player).sections();
                List<ControlRowsPayload.Section> headers = sections.stream().filter(section -> section.kind().equals(ControlRowsPayload.RELAY_GRID_UNLOADED)).toList();
                helper.assertTrue(headers.size() == RelayGrids.MOST_GRIDS, headers.size() + " far grids, not " + RelayGrids.MOST_GRIDS + ": " + sections);
                helper.assertTrue(headers.stream().allMatch(section -> section.rows().isEmpty() && section.cut() == 0), "a ship not loaded lists rows: " + headers);
                List<String> names = headers.stream().map(section -> section.name().orElse("")).toList();
                for (int i = 0; i < 8; i++) {
                    String expected = (pos.getX() + 900 + i * 40) + ", " + pos.getY() + ", " + pos.getZ();
                    helper.assertTrue(names.get(i).equals(expected), "far grid " + i + " is named " + names.get(i) + ", not its relay's place " + expected);
                }
                helper.assertTrue(sections.stream().noneMatch(section -> section.kind().equals(ControlRowsPayload.RELAY_GRID)), "a ship not loaded is listed loaded");
                for (ChunkPos chunk : chunks) {
                    helper.assertTrue(!space.hasChunk(chunk.x, chunk.z), "reading the far grids loaded a relay's chunk: " + chunk);
                }
            } finally {
                for (UUID id : placed) {
                    space.setData(ModAttachments.RELAYS, Relays.of(space).without(id));
                }
                TestPlayers.remove(player);
            }
            helper.succeed();
        });
    }
}
