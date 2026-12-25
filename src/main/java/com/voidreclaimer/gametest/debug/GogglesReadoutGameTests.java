package com.voidreclaimer.gametest.debug;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.GogglesReadout;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModBlocks;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/** The readout behind {@code /vrclient goggles} (block-says-command): it finds a block aboard a turned vessel by its place in the world. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class GogglesReadoutGameTests {
    private GogglesReadoutGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theGogglesReadoutFindsABlockAboardAVesselByItsPlace(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_711_000, 230, 0);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 2, new Quaterniond().rotateY(Math.PI / 2),
                    (level, top) -> level.setBlock(top.east(2), ModBlocks.INTAKE.get().defaultBlockState(), 3));
            BlockPos loose = pos.above(6);
            space.setBlock(loose, ModBlocks.INTAKE.get().defaultBlockState(), 3);
            helper.runAfterDelay(5, () -> {
                try {
                    BlockPos aboard = BlockPos.containing(deck.local(2, 0.5, 0));
                    Vec3 world = deck.world(Vec3.atCenterOf(aboard));
                    String name = ModBlocks.INTAKE.get().getName().getString();
                    String there = "Goggles on void_reclaimer:intake at " + aboard.getX() + " " + aboard.getY() + " " + aboard.getZ() + ", aboard a vessel, in the world ";
                    List<String> near = GogglesReadout.nearest(space, world, ModBlocks.INTAKE.get(), 16);
                    helper.assertTrue(near.size() >= 4 && near.get(0).startsWith(there) && near.get(0).endsWith("the nearest of 2:"), "the nearest to the one aboard: " + near);
                    helper.assertTrue(near.get(1).equals("  " + name) && near.get(2).length() > 2 && near.getLast().equals("  (the same sneaking)"), "its lines: " + near);
                    List<String> close = GogglesReadout.nearest(space, world, ModBlocks.INTAKE.get(), 2);
                    helper.assertTrue(!close.isEmpty() && close.get(0).endsWith("the nearest of 1:"), "within 2 blocks: " + close);
                    List<String> plot = GogglesReadout.at(space, aboard);
                    helper.assertTrue(plot.get(0).startsWith(there) && plot.get(1).equals("  " + name), "by its place in the plot: " + plot);
                    List<String> seen = GogglesReadout.at(space, BlockPos.containing(world));
                    helper.assertTrue(seen.equals(plot), "by its place in the world: " + seen);
                    List<String> free = GogglesReadout.at(space, loose);
                    helper.assertTrue(free.get(0).equals("Goggles on void_reclaimer:intake at " + loose.getX() + " " + loose.getY() + " " + loose.getZ() + ":")
                            && free.get(1).equals("  " + name), "one on no vessel: " + free);
                    List<String> iron = GogglesReadout.at(space, BlockPos.containing(deck.world(deck.local(0, -0.5, 0))));
                    helper.assertTrue(iron.get(0).startsWith("Goggles on minecraft:iron_block") && iron.getLast().equals("  nothing"), "a block that says nothing: " + iron);
                } finally {
                    deck.remove(space);
                    space.setBlock(loose, Blocks.AIR.defaultBlockState(), 3);
                }
                helper.succeed();
            });
        });
    }
}
