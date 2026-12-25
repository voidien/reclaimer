package com.voidreclaimer.gametest.control;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.control.BlockFinder;
import com.voidreclaimer.control.BlockIdentity;
import com.voidreclaimer.control.SetDowns;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import com.voidreclaimer.ship.Ships;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.attachment.AttachmentHolder;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A block's stable id ({@link BlockIdentity}, {@link BlockFinder}; the owner's answer {@code cp-pin-identity}) in the world: kept through a
 * save, absent on a block nothing referred to, told apart from a copy, found without loading a chunk, and kept over a restart. Through a
 * ship's assembly and back: {@code BlockIdentityShipGameTests}, in the Aeronautics suite.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BlockIdentityGameTests {
    private BlockIdentityGameTests() {}

    /** {@code entity} saved as a chunk saves it, and read back as a chunk reads it: what comes back after a restart. */
    static BlockEntity roundTrip(ServerLevel level, BlockEntity entity) {
        CompoundTag saved = entity.saveWithFullMetadata(level.registryAccess());
        return BlockEntity.loadStatic(entity.getBlockPos(), entity.getBlockState(), saved, level.registryAccess());
    }

    /**
     * A vanilla chest, a Gravity Generator and a Create depot each take an id at their first reference, give the same one when asked again,
     * and keep it through a save and load (the chunk's own round trip).
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aChestAGeneratorAndADepotKeepTheirIdThroughASave(GameTestHelper helper) {
        BlockPos pos = new BlockPos(849_008, 80, 8);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inLoadedArea(helper, pos, 3, () -> {
            List<BlockState> blocks = List.of(Blocks.CHEST.defaultBlockState(), ModBlocks.GRAVITY_GENERATOR.get().defaultBlockState(),
                    com.simibubi.create.AllBlocks.DEPOT.get().defaultBlockState());
            List<String> problems = new ArrayList<>();
            for (int i = 0; i < blocks.size(); i++) {
                BlockPos at = pos.east(i);
                space.setBlock(at, blocks.get(i), 3);
                BlockEntity entity = space.getBlockEntity(at);
                Optional<UUID> id = BlockIdentity.idOf(entity);
                String name = blocks.get(i).getBlock().getDescriptionId();
                if (id.isEmpty()) {
                    problems.add(name + " took no id");
                    continue;
                }
                if (!id.equals(BlockIdentity.idOf(entity)) || !id.equals(BlockIdentity.existing(entity))) {
                    problems.add(name + " gave another id when asked again");
                }
                BlockEntity back = roundTrip(space, entity);
                if (back == null || !id.equals(BlockIdentity.existing(back))) {
                    problems.add(name + " came back from a save with " + (back == null ? "no block entity" : BlockIdentity.existing(back)) + ", not " + id.get());
                }
            }
            helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
            helper.succeed();
        });
    }

    /**
     * A block nothing referred to has no id and saves none, and reading its id ({@code existing}) gives it none: an old save, where no
     * block has one, loads unchanged.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aBlockNothingReferredToHasNoId(GameTestHelper helper) {
        BlockPos pos = new BlockPos(851_008, 80, 8);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inLoadedArea(helper, pos, 3, () -> {
            space.setBlock(pos, Blocks.CHEST.defaultBlockState(), 3);
            BlockEntity chest = space.getBlockEntity(pos);
            helper.assertTrue(BlockIdentity.existing(chest).isEmpty() && !chest.hasData(ModAttachments.BLOCK_ID.get()),
                    "a new chest has an id, or reading it gave it one");
            CompoundTag saved = chest.saveWithFullMetadata(space.registryAccess());
            helper.assertFalse(saved.getCompound(AttachmentHolder.ATTACHMENTS_NBT_KEY).contains(VoidReclaimer.id("block_id").toString()),
                    "a chest with no id saved one: " + saved);
            BlockEntity back = roundTrip(space, chest);
            helper.assertTrue(back != null && BlockIdentity.existing(back).isEmpty(), "a chest with no id came back with one");
            helper.succeed();
        });
    }

    /**
     * The block gone from its last place, two chests nearby hold its id (one a copy, as a schematic or a Blueprint Printer makes): the
     * nearer is found and keeps the id, the other gets a fresh one; found again, the same chest comes back, at its new place.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aCopyOfAnIdBlockGetsAFreshId(GameTestHelper helper) {
        BlockPos pos = new BlockPos(852_008, 80, 8);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inLoadedArea(helper, pos, 4, () -> {
            space.setBlock(pos, Blocks.CHEST.defaultBlockState(), 3);
            UUID id = BlockIdentity.idOf(space.getBlockEntity(pos)).orElseThrow();
            CompoundTag copied = space.getBlockEntity(pos).saveWithoutMetadata(space.registryAccess());
            BlockPos near = pos.east(2);
            BlockPos far = pos.west(4);
            for (BlockPos at : List.of(near, far)) {
                space.setBlock(at, Blocks.CHEST.defaultBlockState(), 3);
                space.getBlockEntity(at).loadWithComponents(copied, space.registryAccess());
            }
            space.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            helper.assertTrue(BlockIdentity.holds(space.getBlockEntity(near), id) && BlockIdentity.holds(space.getBlockEntity(far), id),
                    "the copies do not hold the id");
            Optional<BlockFinder.Found> found = BlockFinder.find(space, id, pos, Vec3.atCenterOf(pos));
            helper.assertTrue(found.isPresent() && found.get().place().equals(near), "the nearer chest was not found: " + found);
            helper.assertTrue(BlockIdentity.holds(space.getBlockEntity(near), id), "the nearer chest lost its id");
            Optional<UUID> fresh = BlockIdentity.existing(space.getBlockEntity(far));
            helper.assertTrue(fresh.isPresent() && !fresh.get().equals(id), "the copy kept the id: " + fresh);
            Optional<BlockFinder.Found> again = BlockFinder.find(space, id, found.get().place(), found.get().world());
            helper.assertTrue(again.isPresent() && again.get().blockEntity() == space.getBlockEntity(near), "found again, another block came back: " + again);
            helper.succeed();
        });
    }

    /**
     * A search for a block whose last place and last world point are in chunks that are not loaded finds nothing and loads nothing
     * (a reference resolves again once its chunk loads).
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aSearchNeverLoadsAChunk(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos last = new BlockPos(853_008, 80, 7_400_008);
        int chunkX = last.getX() >> 4, chunkZ = last.getZ() >> 4;
        helper.assertFalse(space.hasChunk(chunkX, chunkZ), "the far chunk was loaded before the search");
        Optional<BlockFinder.Found> found = BlockFinder.find(space, UUID.randomUUID(), last, Vec3.atCenterOf(last));
        helper.assertTrue(found.isEmpty(), "a block was found in an unloaded chunk: " + found);
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                helper.assertFalse(space.hasChunk(chunkX + x, chunkZ + z), "the search loaded chunk " + (chunkX + x) + ", " + (chunkZ + z));
            }
        }
        helper.succeed();
    }

    /** Where {@link #aBlockIdOutlivesARestartBeforeRestart}'s chests stand. */
    private static final BlockPos RESTART_SPOT = new BlockPos(854_008, 80, 8);
    /** The id a reference kept for the first chest, set as {@link BlockIdentity#idOf} would. */
    private static final UUID RESTART_ID = new UUID(46L, 854L);

    /**
     * Before: a chest holds a reference's id, and a second one is given an id at its first reference. The level saves as the server
     * stops (the first half ends normally).
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aBlockIdOutlivesARestartBeforeRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inLoadedArea(helper, RESTART_SPOT, 2, () -> {
            space.setBlock(RESTART_SPOT, Blocks.CHEST.defaultBlockState(), 3);
            space.setBlock(RESTART_SPOT.east(), Blocks.CHEST.defaultBlockState(), 3);
            space.getBlockEntity(RESTART_SPOT).setData(ModAttachments.BLOCK_ID.get(), RESTART_ID);
            helper.assertTrue(BlockIdentity.idOf(space.getBlockEntity(RESTART_SPOT.east())).isPresent(), "the second chest took no id");
            helper.succeed();
        });
    }

    /** After: the first chest is found by its id at its place, and the second still has one. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aBlockIdOutlivesARestartAfterRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        int chunkX = RESTART_SPOT.getX() >> 4, chunkZ = RESTART_SPOT.getZ() >> 4;
        space.setChunkForced(chunkX, chunkZ, true);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(space.hasChunk(chunkX, chunkZ), "the chests' chunk never loaded")).thenExecute(() -> {
            Optional<BlockFinder.Found> found = BlockFinder.find(space, RESTART_ID, RESTART_SPOT, null);
            BlockEntity second = space.getBlockEntity(RESTART_SPOT.east());
            Optional<UUID> secondId = second == null ? Optional.empty() : BlockIdentity.existing(second);
            space.setBlock(RESTART_SPOT, Blocks.AIR.defaultBlockState(), 3);
            space.setBlock(RESTART_SPOT.east(), Blocks.AIR.defaultBlockState(), 3);
            space.setChunkForced(chunkX, chunkZ, false);
            helper.assertTrue(found.isPresent() && found.get().place().equals(RESTART_SPOT), "the chest was not found by its id after the restart: " + found);
            helper.assertTrue(secondId.isPresent(), "the second chest lost its id over the restart");
        }).thenSucceed();
    }

    /** Where {@link #aSetDownBlocksPlaceOutlivesARestartBeforeRestart}'s ship is said to have been set down: never loaded. */
    private static final BlockPos LANDED = new BlockPos(854_008, 80, 7_410_008);
    private static final UUID LANDED_ID = new UUID(46L, 855L);

    /** A place in the last plot of the level's grid, which no test's ship gets to. */
    private static BlockPos freePlot(ServerLevel space) {
        SubLevelContainer container = SubLevelContainer.getContainer((net.minecraft.world.level.Level) space);
        int last = (1 << container.getLogSideLength()) - 1;
        int blocks = 16 << container.getLogPlotSize();
        return new BlockPos((container.getOrigin().x() + last) * blocks + 8, 100, (container.getOrigin().y() + last) * blocks + 8);
    }

    /** Before: a block with an id is noted as set down from a plot that is empty now (set-downs-saved). */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aSetDownBlocksPlaceOutlivesARestartBeforeRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos plot = freePlot(space);
        helper.assertTrue(Ships.removedPlot(space, plot), plot + " is no empty plot");
        SetDowns.note(space, LANDED_ID, plot, LANDED);
        helper.assertTrue(LANDED.equals(SetDowns.landed(space, LANDED_ID, plot)), "it landed at " + SetDowns.landed(space, LANDED_ID, plot));
        helper.succeed();
    }

    /** After: a player who was away all the while still has their pin taken to the place it was set down at. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aSetDownBlocksPlaceOutlivesARestartAfterRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos now = SetDowns.landed(space, LANDED_ID, freePlot(space));
        helper.assertTrue(LANDED.equals(now), "after the restart it landed at " + now);
        helper.succeed();
    }
}
