package com.voidreclaimer.gametest.debug;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestCommands;
import com.voidreclaimer.gametest.TestPlayers;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** {@code debug use <pos> [face]} and {@code debug faces <pos>} on a block whose face nearest the eyes is buried (aim-face, 2026-12-20). */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DebugUseFacesGameTests {
    private DebugUseFacesGameTests() {}

    /**
     * Stone with stone on top, and a player above it and a little east, holding stone: the up face is nearest the eyes and buried.
     * {@code debug faces} says so and names east as the face the use takes; {@code debug use <pos> up} is refused and places nothing;
     * a bare {@code debug use} places against the east face, and {@code debug use <pos> west} against the west one.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void debugUseSkipsABuriedFaceAndRefusesOneNamed(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_573_000, 120, 6_000);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inLoadedArea(helper, pos, 4, () -> {
            space.setBlock(pos, Blocks.STONE.defaultBlockState(), 3);
            space.setBlock(pos.above(), Blocks.STONE.defaultBlockState(), 3);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.8, pos.getY() + 3, pos.getZ() + 0.5);
            try {
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STONE, 16));
                CommandSourceStack from = player.createCommandSourceStack().withPermission(Commands.LEVEL_GAMEMASTERS);
                String at = pos.getX() + " " + pos.getY() + " " + pos.getZ();

                List<String> faces = TestCommands.run(from, "void_reclaimer debug faces " + at);
                helper.assertTrue(faces.size() == 1 && faces.get(0).contains("up buried (Stone), east open")
                        && faces.get(0).endsWith("debug use takes its east face"), "debug faces: " + faces);

                List<String> refused = TestCommands.run(from, "void_reclaimer debug use " + at + " up");
                helper.assertTrue(refused.size() == 1 && refused.get(0).startsWith("Not used: the up face of Stone")
                        && refused.get(0).contains("is buried"), "debug use on a buried face named should be refused: " + refused);
                helper.assertTrue(space.getBlockState(pos.east()).isAir() && space.getBlockState(pos.above(2)).isAir(),
                        "a refused use placed a block");

                List<String> bare = TestCommands.run(from, "void_reclaimer debug use " + at);
                helper.assertTrue(space.getBlockState(pos.east()).is(Blocks.STONE),
                        "a bare debug use should place against the open east face, not the buried up one: " + bare);

                List<String> west = TestCommands.run(from, "void_reclaimer debug use " + at + " west");
                helper.assertTrue(space.getBlockState(pos.west()).is(Blocks.STONE), "debug use <pos> west should place against the west face: " + west);
            } finally {
                TestPlayers.remove(player);
            }
            helper.succeed();
        });
    }
}
