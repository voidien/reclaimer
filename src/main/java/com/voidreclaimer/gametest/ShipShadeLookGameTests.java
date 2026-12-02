package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.space.ModDimensions;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The look for a ship's hull over a block in the world ({@code Ships.hullOverhead}), which every sunlight block makes once a second. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ShipShadeLookGameTests {
    private ShipShadeLookGameTests() {}

    /** Columns each way from the test's spot: well past the deck's bounds, which reach two blocks each way. */
    private static final int REACH = 6;

    /**
     * The look first asks Sable for a ship over the column and says no at once when there is none (2026-12-01,
     * {@code sunlight-ray-to-build-top}); it answers as the whole look does. A deck of stone five blocks square, with a pane of glass and
     * a gap in it, floats six blocks up: each column of a square of 13 round it, under its stone, its glass and its gap, beside its bounds
     * and well off them, is looked up both ways. {@code debug sunlight}'s look, with its steps said, still walks the whole column.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theQuickLookForAHullAnswersAsTheWholeLookDoes(GameTestHelper helper) {
        BlockPos pos = new BlockPos(645_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        BlockPos roof = pos.offset(0, 6, 0);
        helper.runAfterDelay(5, () -> {
            AeronauticsGameTests.clearArea(server, space, pos);
            AeronauticsGameTests.command(server, space, pos, "fill " + (roof.getX() - 2) + " " + roof.getY() + " " + (roof.getZ() - 2) + " "
                    + (roof.getX() + 2) + " " + roof.getY() + " " + (roof.getZ() + 2) + " minecraft:stone");
            space.setBlock(roof.offset(1, 0, 1), Blocks.GLASS.defaultBlockState(), 3);
            space.setBlock(roof.offset(-1, 0, 1), Blocks.AIR.defaultBlockState(), 3);
            helper.runAfterDelay(2, () -> {
                AeronauticsGameTests.command(server, space, pos, "sable assemble connected " + roof.getX() + " " + roof.getY() + " " + roof.getZ());
                AeronauticsGameTests.nameShip(server, space, roof);
                helper.runAfterDelay(20, () -> {
                    int shaded = 0;
                    int open = 0;
                    StringBuilder differ = new StringBuilder();
                    for (int dx = -REACH; dx <= REACH; dx++) {
                        for (int dz = -REACH; dz <= REACH; dz++) {
                            Vec3 from = new Vec3(pos.getX() + dx + 0.5, pos.getY() + 1.0, pos.getZ() + dz + 0.5);
                            boolean quick = Ships.hullOverhead(space, from);
                            boolean whole = Ships.hullOverhead(space, from, line -> {});
                            if (quick != whole) {
                                differ.append(" (").append(dx).append(", ").append(dz).append("): ").append(quick).append(" not ").append(whole);
                            }
                            if (whole) {
                                shaded++;
                            } else {
                                open++;
                            }
                        }
                    }
                    AeronauticsGameTests.removeShip(server, space, roof);
                    AeronauticsGameTests.clearArea(server, space, pos);
                    helper.assertTrue(differ.isEmpty(), "the quick look for a hull answers otherwise than the whole look at" + differ);
                    helper.assertTrue(shaded >= 20 && open >= 2 * REACH * REACH,
                            "the whole look found the deck's hull over " + shaded + " columns and open sky over " + open + ", so this test proves less");
                    helper.succeed();
                });
            });
        });
    }
}
