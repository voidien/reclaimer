package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.blockwear.Ghosts;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.VesselReloads;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.station.BayCopies;
import com.voidreclaimer.station.RepairBayBlockEntity;
import com.voidreclaimer.station.RepairBayBlockEntity.Status;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/**
 * A Repair Bay saves the vessels it let go, and those it repaired and let go, with its block (bay-save-done): one still inside when the
 * bay is loaded again is not held again with nothing to do. The rig is {@link BayWorkGameTests}'.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BaySaveGameTests {
    private BaySaveGameTests() {}

    /**
     * A deck with a ghost is repaired and let go, still inside; the bay is saved and a fresh one loaded from what it saved put in its place,
     * as a reload does: the fresh bay reads it done and does not hold it.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aRepairedVesselStaysLetGoWhenTheBayLoadsAgain(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_547_008, 120, 8);
        ServerLevel space = TestPlayers.deepSpace(helper);
        Block plating = BayWorkGameTests.plating();
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 1, new Quaterniond(), (level, top) -> level.setBlock(top.east(), plating.defaultBlockState(), 3));
            helper.runAfterDelay(5, () -> {
                Ghosts.breakLeaving(space, BayWorkGameTests.plot(deck, 1, 0), false, null);
                RepairBayBlockEntity bay = BayWorkGameTests.bay(space, pos);
                BlockPos at = BayWorkGameTests.min(pos);
                RepairBayBlockEntity[] fresh = new RepairBayBlockEntity[1];
                Object[] seen = new Object[2];
                helper.startSequence()
                        .thenWaitUntil(() -> helper.assertTrue(bay.status() == Status.SHORT, "the bay is " + bay.status()))
                        .thenExecute(() -> {
                            BayWorkGameTests.chest(space, pos).setItem(0, new ItemStack(plating, 1));
                            bay.energy().receiveEnergy(1_000, false);
                        })
                        .thenWaitUntil(() -> helper.assertTrue(bay.status() == Status.DONE, "the bay is not done: " + bay.status()))
                        .thenExecute(() -> {
                            CompoundTag saved = bay.saveWithFullMetadata(space.registryAccess());
                            seen[0] = saved.contains("bay_let_go") + " " + saved.contains("bay_done");
                            fresh[0] = new RepairBayBlockEntity(at, space.getBlockState(at));
                            fresh[0].loadWithComponents(saved, space.registryAccess());
                            space.setBlockEntity(fresh[0]);
                        })
                        .thenIdle(10)
                        .thenExecute(() -> seen[1] = (space.getBlockEntity(at) == fresh[0]) + " " + fresh[0].status() + " " + fresh[0].held())
                        .thenExecute(() -> {
                            String afterLoad = (String) seen[1];
                            BayCopies.forget(space, deck.ship().getUniqueId());
                            BayWorkGameTests.tidy(space, pos, deck);
                            helper.assertTrue("true true".equals(seen[0]), "the saved bay keeps let go and done: " + seen[0]);
                            helper.assertTrue(afterLoad.equals("true DONE null"), "loaded again, the bay (in place, status, held) is " + afterLoad);
                        })
                        .thenSucceed();
            });
        });
    }

    private static final BlockPos RELOADED = new BlockPos(1_547_400, 120, 8);

    /**
     * A repaired vessel Sable unloads while its bay stays loaded (Sable's own holding map, at a far chunk not loaded, as when the vessel's chunk unloads first), then
     * loads again: while it is away the bay keeps it let go, since it is not loaded yet rather than gone, and once it is back the bay does not
     * hold it. A real unload of the world chunk too was tried and dropped: in a GameTest the chunk came back newly made (the stretch note of
     * 2026-12-19). Its own batch, as it moves a vessel out of the loaded world.
     */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "bay_save_reload")
    public static void aRepairedVesselStaysLetGoWhileSableHasItUnloaded(GameTestHelper helper) {
        BlockPos pos = RELOADED;
        ServerLevel space = TestPlayers.deepSpace(helper);
        Block plating = BayWorkGameTests.plating();
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 1, new Quaterniond(), (level, top) -> level.setBlock(top.east(), plating.defaultBlockState(), 3));
            helper.runAfterDelay(5, () -> {
                Ghosts.breakLeaving(space, BayWorkGameTests.plot(deck, 1, 0), false, null);
                RepairBayBlockEntity bay = BayWorkGameTests.bay(space, pos);
                java.util.UUID id = deck.ship().getUniqueId();
                var map = SubLevelContainer.getContainer(space).getHoldingChunkMap();
                String[] away = new String[1];
                String[] right = new String[1];
                helper.startSequence()
                        .thenWaitUntil(() -> helper.assertTrue(bay.status() == Status.SHORT, "the bay is " + bay.status()))
                        .thenExecute(() -> {
                            BayWorkGameTests.chest(space, pos).setItem(0, new ItemStack(plating, 1));
                            bay.energy().receiveEnergy(1_000, false);
                        })
                        .thenWaitUntil(() -> helper.assertTrue(bay.status() == Status.DONE, "the bay is not done: " + bay.status()))
                        .thenExecute(() -> {
                            // Held at a far chunk no one loads, so Sable does not load it straight back as it would in a loaded chunk.
                            var at = deck.ship().logicalPose().position();
                            net.minecraft.world.level.ChunkPos near = new net.minecraft.world.level.ChunkPos(BlockPos.containing(at.x, at.y, at.z));
                            map.moveToUnloaded(deck.ship(), new net.minecraft.world.level.ChunkPos(near.x + 4_000, near.z));
                            right[0] = (VesselReloads.loaded(space, id) == null) + " " + (map.getHoldingSubLevel(id) != null) + " " + deck.ship().isRemoved();
                            // Sable loads it back within a few ticks, so the bay is ticked here, in the same tick, while Sable holds it.
                            RepairBayBlockEntity.serverTick(space, bay.getBlockPos(), bay.getBlockState(), bay);
                            away[0] = bay.status() + " " + bay.held();
                            if (VesselReloads.loaded(space, id) == null && map.getHoldingSubLevel(id) != null) {
                                map.loadHoldingSubLevel(map.getHoldingSubLevel(id));
                            }
                        })
                        .thenWaitUntil(() -> helper.assertTrue(VesselReloads.loaded(space, id) != null, "Sable has not loaded the vessel again"))
                        .thenIdle(20)
                        .thenExecute(() -> {
                            ServerSubLevel back = VesselReloads.loaded(space, id);
                            String seen = bay.status() + " " + bay.held();
                            HeldDecks.Deck again = new HeldDecks.Deck(back, deck.top());
                            BayCopies.forget(space, id);
                            BayWorkGameTests.tidy(space, pos, again);
                            helper.assertTrue(right[0].equals("true true true"), "right after the move (gone, held by Sable, removed) " + right[0]);
                            helper.assertTrue(seen.equals("DONE null"), "once it was back the bay (status, held) is " + seen
                                    + "; while Sable had it (status, held) " + away[0]);
                        })
                        .thenSucceed();
            });
        });
    }

    private static final BlockPos REAL = new BlockPos(1_554_000, 120, 8);

    /**
     * A repaired vessel and its bay, in one chunk, unloaded and loaded again for real ({@link VesselReloads}, whose chunks the harness saves
     * since chunk-reload-keep): the bay loaded from its chunk is a new block entity, reads the vessel done and does not hold it again, and
     * the copy and the frame came back with it. The case {@link #aRepairedVesselStaysLetGoWhileSableHasItUnloaded} stood in for. Its own
     * batch, as the reload lets go of the forced chunks near it.
     */
    @GameTest(template = "empty", timeoutTicks = 1200, batch = "bay_save_real_reload")
    public static void aRepairedVesselStaysLetGoThroughARealReload(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        Block plating = BayWorkGameTests.plating();
        TestAreas.inEntityTickingArea(helper, space, REAL, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, REAL, 1, new Quaterniond(), (level, top) -> level.setBlock(top.east(), plating.defaultBlockState(), 3));
            helper.runAfterDelay(5, () -> {
                Ghosts.breakLeaving(space, BayWorkGameTests.plot(deck, 1, 0), false, null);
                RepairBayBlockEntity bay = BayWorkGameTests.bay(space, REAL);
                BlockPos at = BayWorkGameTests.min(REAL);
                java.util.UUID id = deck.ship().getUniqueId();
                var steps = helper.startSequence()
                        .thenWaitUntil(() -> helper.assertTrue(bay.status() == Status.SHORT, "the bay is " + bay.status()))
                        .thenExecute(() -> {
                            BayWorkGameTests.chest(space, REAL).setItem(0, new ItemStack(plating, 1));
                            bay.energy().receiveEnergy(1_000, false);
                        })
                        .thenWaitUntil(() -> helper.assertTrue(bay.status() == Status.DONE, "the bay is not done: " + bay.status()));
                VesselReloads.Reload reload = VesselReloads.reload(helper, steps, space, deck::ship);
                steps.thenIdle(20)
                        .thenExecute(() -> {
                            String seen = space.getBlockEntity(at) instanceof RepairBayBlockEntity back
                                    ? (back != bay) + " " + back.isFormed() + " " + back.status() + " " + back.held()
                                    : "no bay but " + space.getBlockState(at);
                            ServerSubLevel again = reload.after();
                            BayCopies.forget(space, id);
                            BayWorkGameTests.tidy(space, REAL, new HeldDecks.Deck(again, deck.top()));
                            helper.assertTrue(seen.equals("true true DONE null"), "the bay loaded from its chunk (new, formed, status, held) is " + seen);
                        })
                        .thenSucceed();
            });
        });
    }

    /** Removes the deck the real reload test left, after a failure too. */
    @AfterBatch(batch = "bay_save_real_reload")
    public static void afterBaySaveRealReload(ServerLevel level) {
        ServerLevel space = level.getServer().getLevel(ModDimensions.DEEP_SPACE);
        if (space == null) {
            return;
        }
        net.minecraft.world.level.ChunkPos chunk = new net.minecraft.world.level.ChunkPos(REAL);
        space.setChunkForced(chunk.x, chunk.z, true);
        for (var one : java.util.List.copyOf(SubLevelContainer.getContainer(space).getAllSubLevels())) {
            if (one instanceof ServerSubLevel ship && !ship.isRemoved() && ("Held deck " + REAL.getX()).equals(ship.getName())) {
                SubLevelContainer.getContainer(space).removeSubLevel(ship, dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason.REMOVED);
            }
        }
        RepairBayGameTests.clear(space, BayWorkGameTests.min(REAL), BayWorkGameTests.max(REAL));
        space.setChunkForced(chunk.x, chunk.z, false);
    }


    /** Removes a deck the reload test left unloaded or loaded, after a failure too. */
    @AfterBatch(batch = "bay_save_reload")
    public static void afterBaySaveReload(ServerLevel level) {
        ServerLevel space = level.getServer().getLevel(ModDimensions.DEEP_SPACE);
        if (space == null) {
            return;
        }
        net.minecraft.world.level.ChunkPos chunk = new net.minecraft.world.level.ChunkPos(RELOADED);
        space.setChunkForced(chunk.x, chunk.z, true);
        for (var one : java.util.List.copyOf(SubLevelContainer.getContainer(space).getAllSubLevels())) {
            if (one instanceof ServerSubLevel ship && !ship.isRemoved() && ("Held deck " + RELOADED.getX()).equals(ship.getName())) {
                SubLevelContainer.getContainer(space).removeSubLevel(ship, dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason.REMOVED);
            }
        }
        space.setChunkForced(chunk.x, chunk.z, false);
    }
}
