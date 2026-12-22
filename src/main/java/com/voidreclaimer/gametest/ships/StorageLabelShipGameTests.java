package com.voidreclaimer.gametest.ships;

import com.simibubi.create.AllItems;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringBehaviour;
import com.voidreclaimer.fabricator.StorageLabelBlock;
import com.voidreclaimer.fabricator.StorageLabelBlockEntity;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.ships.RemovalPaths.Path;
import com.voidreclaimer.gametest.ships.RemovalPaths.Subject;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.station.StationAssembly;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/** The Storage Label aboard a station: its filter is there once, and it turns with the container it is on. */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class StorageLabelShipGameTests {
    private StorageLabelShipGameTests() {}

    private static void fill(net.minecraft.world.level.block.entity.BlockEntity label) {
        BlockEntityBehaviour.get(label, FilteringBehaviour.TYPE).setFilter(new ItemStack(AllItems.FILTER.get()));
    }

    /** A real filter in a label comes out once however the label goes, at rest in zero-G, and is there once aboard and set down again. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aFilterInALabelIsThereOnceThroughEveryRemoval(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_613_000, 200, 3_000);
        TestAreas.inLoadedArea(helper, pos, 3, () -> RemovalPaths.run(helper, pos,
                Subject.of("storage label", () -> ModBlocks.STORAGE_LABEL.get().defaultBlockState(), StorageLabelShipGameTests::fill)
                        .skip(Path.SALVAGE, "not in #void_reclaimer:salvageable")));
    }

    /** On a chest's side aboard a station set down a quarter turn on, the label is still on that chest, with its filter and overflow mark. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aLabelTurnsWithItsVessel(GameTestHelper helper) {
        BlockPos anchor = new BlockPos(1_614_000, 200, 3_000);
        String name = "Label " + anchor.getX();
        TestAreas.inLoadedArea(helper, anchor, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var server = level.getServer();
            var result = StationRigs.anchorStation(server, level, anchor, name, StationRigs.DECK, (space, deck) -> {
                space.setBlock(deck.above(), Blocks.CHEST.defaultBlockState(), 3);
                space.setBlock(deck.above().south(), ModBlocks.STORAGE_LABEL.get().defaultBlockState()
                        .setValue(StorageLabelBlock.FACING, Direction.SOUTH).setValue(StorageLabelBlock.OVERFLOW, true), 3);
                fill(space.getBlockEntity(deck.above().south()));
            });
            helper.assertTrue(result == StationAssembly.Result.ASSEMBLED, "assembly said " + result);
            helper.runAfterDelay(5, () -> {
                var aboard = StationRigs.anchorOf(level, name);
                var ship = com.voidreclaimer.ship.Ships.shipAt(level, aboard.getBlockPos());
                dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of((dev.ryanhcode.sable.sublevel.ServerSubLevel) ship)
                        .teleport(new Vector3d(ship.logicalPose().position()), new Quaterniond().rotateY(Math.PI / 2));
                helper.runAfterDelay(5, () -> {
                    BlockPos plotLabel = aboard.getBlockPos().south(2).above();
                    boolean there = level.getBlockState(plotLabel).is(ModBlocks.STORAGE_LABEL.get());
                    BlockPos spot = BlockPos.containing(ship.logicalPose().transformPosition(Vec3.atCenterOf(plotLabel)));
                    var down = there ? StationAssembly.disassemble(aboard) : null;
                    if (down != StationAssembly.Result.DISASSEMBLED) {
                        StationRigs.remove(server, level, anchor, name);
                    }
                    helper.assertTrue(there, "no label aboard at " + plotLabel);
                    helper.assertTrue(down == StationAssembly.Result.DISASSEMBLED, "setting down said " + down);
                    helper.runAfterDelay(5, () -> {
                        var state = level.getBlockState(spot);
                        boolean label = state.is(ModBlocks.STORAGE_LABEL.get());
                        String was = state + (label ? " on " + level.getBlockState(StorageLabelBlock.labelled(spot, state)) : "");
                        boolean ok = label && state.getValue(StorageLabelBlock.FACING) == Direction.EAST && state.getValue(StorageLabelBlock.OVERFLOW)
                                && level.getBlockState(StorageLabelBlock.labelled(spot, state)).is(Blocks.CHEST)
                                && level.getBlockEntity(spot) instanceof StorageLabelBlockEntity back && back.filter().is(AllItems.FILTER.get());
                        if (level.getBlockEntity(spot) instanceof StorageLabelBlockEntity back) {
                            back.clearContent();
                        }
                        AeronauticsGameTests.clearArea(server, level, anchor);
                        helper.assertTrue(ok, "a quarter turn on, at " + spot + ": " + was);
                        helper.succeed();
                    });
                });
            });
        });
    }
}
