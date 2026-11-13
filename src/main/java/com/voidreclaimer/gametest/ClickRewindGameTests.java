package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.ShipSpeed;
import com.voidreclaimer.ship.motion.ClickRewind;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemOnPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/**
 * Click rewind ({@code ship/motion/ClickRewind}; {@code docs/design/plans.md}, "Click rewind on fast ships"): a click on a block aboard a
 * fast ship, aimed where the ship was a few ticks before the server read it, is taken; one aimed longer ago than {@code ships.clickRewindTicks}
 * is not. The clicks go through the real packet handlers, as a client's would.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ClickRewindGameTests {
    private ClickRewindGameTests() {}

    @AfterBatch(batch = "click_rewind")
    public static void afterRewind(ServerLevel level) {
        ShipSpeedLimitGameTests.sweepRestore();
    }

    /**
     * A deck flies off east at 30 blocks a second from a still player beside it. Six ticks on, the player places a block on it and breaks
     * one of it, aimed where it was (the plain reach check refuses both: today's refusal, measured); eighteen ticks on, past the ten ticks a
     * click may be aimed back, a third click is refused.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "click_rewind")
    public static void aClickAimedWhereAFastShipWasIsTaken(GameTestHelper helper) {
        ShipSpeedLimitGameTests.sweepSetup();
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos area = new BlockPos(2_900, 230, 2_900);
        NaniteGameTests.inEntityTickingArea(helper, space, area, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, new BlockPos(2_888, 230, 2_900), 1, new Quaterniond(), (level, top) -> {});
            BlockPos middle = BlockPos.containing(deck.top().x, deck.top().y - 0.5, deck.top().z);
            BlockPos placedOn = middle.west();
            BlockPos broken = middle.west().north();
            BlockPos tooLate = middle.west().south();
            helper.runAfterDelay(20, () -> {
                Vec3 edge = deck.world(Vec3.atCenterOf(placedOn));
                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, edge.x - 2.0, edge.y - 0.5, edge.z);
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STONE, 8));
                boolean reachedStill = player.canInteractWithBlock(placedOn, 1.0);
                ShipSpeed.set(deck.ship(), new Vec3(30.0, 0, 0));
                helper.runAfterDelay(6, () -> {
                    double away = player.getEyePosition().distanceTo(deck.world(Vec3.atCenterOf(placedOn)));
                    boolean plain = player.canInteractWithBlock(placedOn, 1.0);
                    boolean rewound = ClickRewind.reachedBefore(player, placedOn, 1.0);
                    useOn(player, placedOn, 1);
                    boolean placed = space.getBlockState(placedOn.above()).is(Blocks.STONE);
                    boolean plainBreak = player.canInteractWithBlock(broken, 1.0);
                    player.gameMode.changeGameModeForPlayer(GameType.CREATIVE);
                    player.connection.handlePlayerAction(new ServerboundPlayerActionPacket(ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK,
                            broken, Direction.UP, 2));
                    player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
                    boolean brokeIt = space.getBlockState(broken).isAir();
                    helper.runAfterDelay(12, () -> {
                        double lateAway = player.getEyePosition().distanceTo(deck.world(Vec3.atCenterOf(tooLate)));
                        boolean lateRewound = ClickRewind.reachedBefore(player, tooLate, 1.0);
                        useOn(player, tooLate, 3);
                        boolean latePlaced = space.getBlockState(tooLate.above()).is(Blocks.STONE);
                        String facts = String.format(Locale.ROOT, "still beside it the plain check %s; six ticks on, %.2f blocks off (reach %.2f), the plain check %s, "
                                + "the rewind %s, placed %s, the plain check on the broken block %s, broken %s; eighteen ticks on, %.2f blocks off, the "
                                + "rewind %s, placed %s; the deck goes %s", reachedStill ? "takes it" : "refuses it", away, player.blockInteractionRange(), plain ? "takes it" : "refuses it",
                                rewound ? "takes it" : "refuses it", placed, plainBreak ? "takes it" : "refuses it", brokeIt, lateAway,
                                lateRewound ? "takes it" : "refuses it", latePlaced, com.voidreclaimer.ship.motion.ShipHistory.latest(deck.ship()));
                        VoidReclaimer.LOGGER.info("CLICKREWIND: {}", facts);
                        TestPlayers.remove(player);
                        deck.remove(space);
                        helper.assertTrue(reachedStill, "the plain check refuses a click on a still deck beside the player: " + facts);
                        helper.assertTrue(!plain && !plainBreak, "the plain check takes a click on a deck six ticks gone, so this shows nothing: " + facts);
                        helper.assertTrue(rewound && placed, "a block placed where the deck was six ticks ago was refused: " + facts);
                        helper.assertTrue(brokeIt, "a block broken where the deck was six ticks ago was refused: " + facts);
                        helper.assertTrue(!lateRewound && !latePlaced, "a click aimed where the deck was eighteen ticks ago was taken: " + facts);
                        helper.succeed();
                    });
                });
            });
        });
    }

    /** {@code player} places what it holds on top of {@code pos}, through the packet handler, as its client would send it. */
    private static void useOn(ServerPlayer player, BlockPos pos, int sequence) {
        TestPlayers.acceptTeleports(player);
        player.connection.handleUseItemOn(new ServerboundUseItemOnPacket(InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos).add(0, 0.5, 0), Direction.UP, pos, false), sequence));
    }
}
