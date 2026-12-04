package com.voidreclaimer.gametest.held;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.TestPlayers;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * {@code debug anchor} with no position reads the Station Anchor under the crosshair (the owner's yes of 2026-11-22 on
 * n1116z-debug-anchor-look), an Anchor on a station in its plot included.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class AnchorLookGameTests {
    private AnchorLookGameTests() {}

    private static final BlockPos DECK = new BlockPos(447_000, 230, 0);

    /** What the command said and whether it ran. */
    private record Said(int result, List<String> lines) {}

    private static Said run(ServerPlayer player) {
        List<String> lines = new ArrayList<>();
        CommandSource sink = new CommandSource() {
            @Override
            public void sendSystemMessage(Component message) {
                lines.add(message.getString());
            }

            @Override
            public boolean acceptsSuccess() {
                return true;
            }

            @Override
            public boolean acceptsFailure() {
                return true;
            }

            @Override
            public boolean shouldInformAdmins() {
                return false;
            }
        };
        var source = player.createCommandSourceStack().withPermission(Commands.LEVEL_GAMEMASTERS).withSource(sink);
        try {
            return new Said(player.server.getCommands().getDispatcher().execute("void_reclaimer debug anchor", source), lines);
        } catch (CommandSyntaxException e) {
            throw new IllegalStateException("debug anchor did not run: " + e.getMessage());
        }
    }

    /** {@code player} three blocks north of {@code target}, its eyes level with it, looking south at it. */
    private static void lookAt(ServerPlayer player, Vec3 target) {
        player.moveTo(target.x, target.y - player.getEyeHeight(), target.z - 2.5, 0f, 0f);
    }

    /**
     * An Anchor on its station's deck, in the plot: with the player looking at it, {@code debug anchor} says what {@code debugLines} says
     * and gives 1. Looking at an iron block beside the deck, it fails and names the block and where it is; looking at the sky, it fails and
     * says it looks at nothing.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "anchor_look")
    public static void debugAnchorReadsTheAnchorYouLookAt(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        AnchorHoldGameTests.withAnchoredDeck(helper, DECK, (deck, anchor) -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, DECK.getX() + 0.5, DECK.getY(), DECK.getZ() + 0.5);
            StringBuilder wrong = new StringBuilder();
            try {
                Vec3 at = deck.ship().logicalPose().transformPosition(Vec3.atCenterOf(anchor.getBlockPos()));
                lookAt(player, at);
                Said anchored = run(player);
                if (anchored.result() != 1 || !anchored.lines().equals(anchor.debugLines())) {
                    wrong.append(" looking at the Anchor: ").append(anchored).append(" (it reads ").append(anchor.debugLines()).append(");");
                }
                BlockPos iron = DECK.offset(12, 0, 0);
                space.setBlock(iron, Blocks.IRON_BLOCK.defaultBlockState(), 3);
                lookAt(player, Vec3.atCenterOf(iron));
                Said other = run(player);
                if (other.result() != 0 || other.lines().size() != 1 || !other.lines().get(0).startsWith("Look at a Station Anchor")
                        || !other.lines().get(0).contains("you look at minecraft:iron_block at " + iron.toShortString())) {
                    wrong.append(" looking at iron: ").append(other).append(';');
                }
                space.setBlock(iron, Blocks.AIR.defaultBlockState(), 3);
                player.moveTo(DECK.getX() + 30.5, DECK.getY(), DECK.getZ() + 0.5, 0f, -90f);
                Said sky = run(player);
                if (sky.result() != 0 || sky.lines().size() != 1 || !sky.lines().get(0).endsWith("you look at nothing")) {
                    wrong.append(" looking at the sky: ").append(sky).append(';');
                }
            } finally {
                TestPlayers.remove(player);
                deck.remove(space);
            }
            helper.assertTrue(wrong.isEmpty(), "debug anchor did not read what is looked at:" + wrong);
            helper.succeed();
        });
    }
}
