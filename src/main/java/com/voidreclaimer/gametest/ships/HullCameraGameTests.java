package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.shipcam.CameraIds;
import com.voidreclaimer.shipcam.HullCameraBlock;
import com.voidreclaimer.shipcam.HullCameraBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Hull Camera (ship cameras PR 2, {@code cam-block}): its facing, and its id, unique in the world, kept by a copy of its saved data
 * (as a Sable ship lifts it) and new for a camera placed again. Its peripheral is in {@code CCPeripheralGameTests}; its id through a
 * ship's assembly and a restart in {@code HullCameraShipGameTests}.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class HullCameraGameTests {
    private HullCameraGameTests() {}

    /** Placed against each of the six faces of a block, a camera looks out from that face. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aHullCameraLooksOutFromTheFaceItIsPlacedOn(GameTestHelper helper) {
        BlockPos pos = new BlockPos(923_000, 120, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ItemStack stack = new ItemStack(ModItems.HULL_CAMERA.get());
            for (Direction face : Direction.values()) {
                // A click on the face of the block behind the camera's place that looks toward it.
                BlockPos clicked = pos.relative(face.getOpposite());
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(clicked, Blocks.STONE.defaultBlockState(), 3);
                BlockPlaceContext context = new BlockPlaceContext(level, null, InteractionHand.MAIN_HAND, stack,
                        new BlockHitResult(Vec3.atCenterOf(clicked).relative(face, 0.5), face, clicked, false));
                BlockState state = ModBlocks.HULL_CAMERA.get().getStateForPlacement(context);
                helper.assertTrue(context.getClickedPos().equals(pos), "the camera goes at " + context.getClickedPos() + ", not " + pos);
                helper.assertTrue(state != null && state.getValue(HullCameraBlock.FACING) == face,
                        "placed on a block's " + face + " face, the camera looks " + (state == null ? "nowhere" : state.getValue(HullCameraBlock.FACING)));
                level.setBlock(clicked, Blocks.AIR.defaultBlockState(), 3);
            }
            helper.succeed();
        });
    }

    /**
     * Two cameras get two ids, the world's counter up to both; a player's placing gives the id at once; a copy of a camera's saved data
     * (what a Sable ship does as it lifts one) keeps its id without a new one given; a camera broken and placed again gets a new one.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void eachHullCameraHasAnIdOfItsOwnAndACopyKeepsIt(GameTestHelper helper) {
        BlockPos pos = new BlockPos(923_000, 120, 40);
        TestAreas.inLoadedArea(helper, pos, 6, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var registries = level.registryAccess();
            BlockPos first = pos, second = pos.east(2), copy = pos.east(4);
            for (BlockPos p : new BlockPos[] {first, second, copy}) {
                level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
            }
            BlockState state = ModBlocks.HULL_CAMERA.get().defaultBlockState();
            level.setBlock(first, state, 3);
            level.setBlock(second, state, 3);
            HullCameraBlockEntity a = (HullCameraBlockEntity) level.getBlockEntity(first);
            HullCameraBlockEntity b = (HullCameraBlockEntity) level.getBlockEntity(second);
            helper.assertTrue(!a.saveCustomOnly(registries).contains("camera_id"), "a camera set by a command has no id until something reads it");
            ModBlocks.HULL_CAMERA.get().setPlacedBy(level, first, state, null, new ItemStack(ModItems.HULL_CAMERA.get()));
            helper.assertTrue(a.saveCustomOnly(registries).contains("camera_id"), "a camera a player placed has its id at once");
            int idA = a.id(), idB = b.id();
            helper.assertTrue(idA > 0 && idB > 0 && idA != idB, "two cameras' ids: " + idA + " and " + idB);
            helper.assertTrue(a.id() == idA, "a camera's id stays as it is when read again: " + a.id() + ", was " + idA);
            helper.assertTrue(CameraIds.last(level) >= Math.max(idA, idB), "the world's counter " + CameraIds.last(level) + " is behind ids it gave");

            CompoundTag saved = a.saveWithFullMetadata(registries);
            int before = CameraIds.last(level);
            level.setBlock(copy, state, 3);
            HullCameraBlockEntity moved = (HullCameraBlockEntity) level.getBlockEntity(copy);
            moved.loadWithComponents(saved, registries);
            helper.assertTrue(moved.id() == idA, "a copy of camera " + idA + "'s saved data reads id " + moved.id());
            helper.assertTrue(CameraIds.last(level) == before, "copying a camera gave a new id: the counter went from " + before + " to " + CameraIds.last(level));
            ModBlocks.HULL_CAMERA.get().setPlacedBy(level, copy, state, null, new ItemStack(ModItems.HULL_CAMERA.get()));
            int placedCopy = moved.id();
            helper.assertTrue(placedCopy != idA && placedCopy > before,
                    "a camera placed from an item carrying camera " + idA + "'s data kept an old id: " + placedCopy + " (counter was " + before + ")");

            CompoundTag ahead = a.saveWithFullMetadata(registries);
            int far = CameraIds.last(level) + 50;
            ahead.putInt("camera_id", far);
            moved.loadWithComponents(ahead, registries);
            helper.assertTrue(CameraIds.last(level) >= far, "a camera loaded with id " + far + " left the counter behind it, at " + CameraIds.last(level));
            before = CameraIds.last(level);

            level.setBlock(first, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(first, state, 3);
            int again = ((HullCameraBlockEntity) level.getBlockEntity(first)).id();
            helper.assertTrue(again != idA && again != idB && again > before, "a camera placed again where camera " + idA + " was got id " + again);
            for (BlockPos p : new BlockPos[] {first, second, copy}) {
                level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
            }
            helper.succeed();
        });
    }

    /**
     * A camera read from disk with an id past the world's counter (its chunk written before a crash lost the counter's last steps)
     * raises the counter once it is in the level, so a new camera is past it; and one counter covers every dimension.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aCameraLoadedPastTheCounterRaisesItForEveryDimension(GameTestHelper helper) {
        BlockPos pos = new BlockPos(923_000, 120, 80);
        TestAreas.inLoadedArea(helper, pos, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var registries = level.registryAccess();
            BlockState state = ModBlocks.HULL_CAMERA.get().defaultBlockState();
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(pos, state, 3);
            CompoundTag saved = level.getBlockEntity(pos).saveWithFullMetadata(registries);
            int far = CameraIds.last(level) + 40;
            saved.putInt("camera_id", far);
            // As a chunk read from disk makes it: loaded with no level, then added to the level, which calls onLoad before its next tick.
            HullCameraBlockEntity fromDisk = (HullCameraBlockEntity) net.minecraft.world.level.block.entity.BlockEntity.loadStatic(pos, state, saved, registries);
            level.setBlockEntity(fromDisk);
            helper.runAfterDelay(2, () -> {
                int counter = CameraIds.last(level);
                BlockPos here = helper.absolutePos(new BlockPos(1, 2, 1));
                helper.getLevel().setBlock(here, state, 3);
                int overworldId = ((HullCameraBlockEntity) helper.getLevel().getBlockEntity(here)).id();
                level.setBlock(pos.east(2), state, 3);
                int deepSpaceId = ((HullCameraBlockEntity) level.getBlockEntity(pos.east(2))).id();
                helper.getLevel().setBlock(here, Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(pos.east(2), Blocks.AIR.defaultBlockState(), 3);
                helper.assertTrue(fromDisk.existingId() == far, "the camera read from disk holds " + fromDisk.existingId() + ", not " + far);
                helper.assertTrue(counter >= far, "a camera read from disk with id " + far + " left the counter at " + counter);
                helper.assertTrue(overworldId > far && deepSpaceId > far && overworldId != deepSpaceId,
                        "cameras in two dimensions after it: " + overworldId + " and " + deepSpaceId + " (past " + far + ", and apart)");
                helper.succeed();
            });
        });
    }
}
