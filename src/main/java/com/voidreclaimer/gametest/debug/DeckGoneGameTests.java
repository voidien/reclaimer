package com.voidreclaimer.gametest.debug;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.space.ModDimensions;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/** The shared speed helpers of {@link HeldDecks} say a removed deck was driven away, not Sable's bare "Body has been removed". */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DeckGoneGameTests {
    private static final BlockPos SPOT = new BlockPos(1_231_000, 100, 0);

    private DeckGoneGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aGoneDecksSpeedSaysItWasDrivenAway(GameTestHelper helper) {
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        TestAreas.inEntityTickingArea(helper, space, SPOT, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, SPOT, 1, new Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                deck.speed();
                deck.remove(space);
                for (Runnable read : new Runnable[] {deck::speed, deck::turning}) {
                    String said;
                    try {
                        read.run();
                        said = "nothing: the read passed";
                    } catch (GameTestAssertException e) {
                        said = e.getMessage();
                    } catch (RuntimeException e) {
                        said = e.getClass().getSimpleName() + ": " + e.getMessage();
                    }
                    if (said == null || !said.startsWith("the deck was driven away: \"Held deck 1231000\" is gone")) {
                        helper.fail("reading a removed deck said " + said);
                        return;
                    }
                }
                helper.succeed();
            });
        });
    }
}
