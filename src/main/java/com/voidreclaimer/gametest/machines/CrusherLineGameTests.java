package com.voidreclaimer.gametest.machines;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.logistics.depot.DepotBlockEntity;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.Rigs;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Rig {@code crusher_line}: two Crushing Wheels on one Solar Tracker (the replay of 2026-11-25, row n1125b-tracker-one-way: a tracker turns
 * one way, and the wheels must turn opposite ways). The wheel on the east sits on the tracker's line; a chain of two small cogwheels and a large
 * one carries the turn round to the wheel on the west, which it reverses: three meshes. The Ponder scene {@code crusher_line} is built on this
 * structure, so what it says is read from the game: the wheels turn opposite ways, the controller stands in the gap, and a Raw Ice Shard put in
 * comes out crushed on the Depot under it.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CrusherLineGameTests {
    private CrusherLineGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 900)
    public static void twoCrushingWheelsOnOneSolarTrackerCrushThroughACogReverse(GameTestHelper helper) {
        BlockPos area = new BlockPos(235_000, 80, 0);
        BlockPos west = area.offset(1, 2, 2);
        BlockPos east = area.offset(3, 2, 2);
        BlockPos gap = area.offset(2, 2, 2);
        BlockPos depot = area.offset(2, 1, 2);
        TestAreas.inLoadedArea(helper, area, 6, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            Rigs.place(level, area, "crusher_line");
            helper.startSequence()
                    .thenWaitUntil(() -> {
                        float a = ((KineticBlockEntity) level.getBlockEntity(west)).getSpeed();
                        float b = ((KineticBlockEntity) level.getBlockEntity(east)).getSpeed();
                        // The east wheel is on the tracker's line at its +16 RPM, the west one at -8. The other way round the controller faced up and
                        // threw the crushed item out of the gap (the first draft of this rig).
                        helper.assertTrue(a < 0f && b > 0f && Math.abs(a) * 2f == Math.abs(b),
                                "the west wheel should turn the other way at half the east wheel's speed, and they turn " + a + " and " + b);
                    })
                    .thenWaitUntil(() -> helper.assertTrue(level.getCapability(Capabilities.ItemHandler.BLOCK, gap, Direction.UP) != null,
                            "no controller between the wheels: " + level.getBlockState(gap)))
                    .thenExecute(() -> {
                        var wheels = level.getCapability(Capabilities.ItemHandler.BLOCK, gap, Direction.UP);
                        helper.assertTrue(wheels.insertItem(0, new ItemStack(ModMaterials.RAW_ICE_SHARDS.get()), false).isEmpty(), "the wheels refused the shards");
                    })
                    .thenWaitUntil(() -> {
                        ItemStack made = ((DepotBlockEntity) level.getBlockEntity(depot)).getHeldItem();
                        helper.assertTrue(made.is(ModMaterials.CRUSHED_CRYO_ICE.get()), "the Depot should hold crushed ice, it holds " + made + "; wheels turn "
                                + ((KineticBlockEntity) level.getBlockEntity(west)).getSpeed() + " and " + ((KineticBlockEntity) level.getBlockEntity(east)).getSpeed()
                                + "; controller " + level.getBlockState(gap) + "; items near: "
                                + level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(gap).inflate(6))
                                        .stream().map(item -> item.getItem() + " at " + item.blockPosition().subtract(area)).toList());
                    })
                    .thenExecute(() -> ((DepotBlockEntity) level.getBlockEntity(depot)).setHeldItem(ItemStack.EMPTY))
                    .thenSucceed();
        });
    }
}
