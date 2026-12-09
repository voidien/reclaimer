package com.voidreclaimer.gametest.ships;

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
     * and well off them, is looked up both ways. {@code debug sunlight}'s look, with its steps said, still walks the whole column, and its first line says whether the quick check answered.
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
                    StringBuilder says = new StringBuilder();
                    for (int dx = -REACH; dx <= REACH; dx++) {
                        for (int dz = -REACH; dz <= REACH; dz++) {
                            Vec3 from = new Vec3(pos.getX() + dx + 0.5, pos.getY() + 1.0, pos.getZ() + dz + 0.5);
                            boolean quick = Ships.hullOverhead(space, from);
                            java.util.List<String> steps = new java.util.ArrayList<>();
                            boolean whole = Ships.hullOverhead(space, from, steps::add);
                            boolean saysQuick = !steps.isEmpty() && steps.get(0).startsWith("No ship's bounds cross the column");
                            boolean middle = dx == 0 && dz == 0;
                            boolean corner = Math.abs(dx) == REACH && Math.abs(dz) == REACH;
                            if (saysQuick && whole || middle && saysQuick || corner && !saysQuick) {
                                says.append(" (").append(dx).append(", ").append(dz).append("): ").append(steps.isEmpty() ? "no lines" : steps.get(0));
                            }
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
                    // debug sunlight's first line: the quick check answers well off the deck, never over a hull, and not under its middle.
                    helper.assertTrue(says.isEmpty(), "debug sunlight's first line says otherwise than the quick check at" + says);
                    helper.assertTrue(shaded >= 20 && open >= 2 * REACH * REACH,
                            "the whole look found the deck's hull over " + shaded + " columns and open sky over " + open + ", so this test proves less");
                    helper.succeed();
                });
            });
        });
    }

    /**
     * A test's own clear of its area takes no other test's ship (the full CI on b6c6f2bc2, 2026-12-02): {@code AeronauticsGameTests.clearArea}
     * once cleared every loaded ship in the level at a run's first call, and in the main suite that first call came from the test above,
     * five ticks in, while the jump drive and block wear tests of its batch already stood on their decks. Here a ship is made, an area two
     * thousand blocks off is cleared, and the ship must still be there. Ships an earlier run left go at the server's start instead.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aClearedAreaLeavesAnotherTestsShipStanding(GameTestHelper helper) {
        BlockPos at = new BlockPos(657_000, 200, 3_000);
        BlockPos far = new BlockPos(659_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        space.setChunkForced(at.getX() >> 4, at.getZ() >> 4, true);
        for (int x = 0; x <= 2; x++) {
            space.setBlock(at.east(x), Blocks.STONE.defaultBlockState(), 3);
        }
        var gathered = dev.ryanhcode.sable.api.SubLevelAssemblyHelper.gatherConnectedBlocks(at, space, 100, null);
        dev.ryanhcode.sable.sublevel.ServerSubLevel ship = dev.ryanhcode.sable.api.SubLevelAssemblyHelper.assembleBlocks(space, at,
                gathered.blocks(), gathered.boundingBox());
        AeronauticsGameTests.clearArea(server, space, far);
        boolean standing = ship != null && !ship.isRemoved();
        if (ship != null && !ship.isRemoved()) {
            dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(space).removeSubLevel(ship,
                    dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason.REMOVED);
        }
        for (int x = 0; x <= 2; x++) {
            space.setBlock(at.east(x), Blocks.AIR.defaultBlockState(), 3);
        }
        space.setChunkForced(at.getX() >> 4, at.getZ() >> 4, false);
        helper.assertTrue(ship != null, "the ship was not made");
        helper.assertTrue(standing, "clearing an area two thousand blocks off took another test's ship");
        helper.succeed();
    }
}
