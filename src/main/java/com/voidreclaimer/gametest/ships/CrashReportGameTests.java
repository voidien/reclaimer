package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.event.ShipCrashEvent;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.ship.CrashReport;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/** The crash report (crash damage PR 3): one report a vessel, a second after its first crashed block, counting its own blocks only. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CrashReportGameTests {
    private CrashReportGameTests() {}

    /**
     * Two cracks and a break on a deck, a break of a world block, then another crack half a second on: nothing is told before the second is
     * up, and then one report counts the deck's three cracks and one break, and not the world's block.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aCrashIsReportedOnceAndCountsOnlyTheVesselsBlocks(GameTestHelper helper) {
        BlockPos pos = new BlockPos(7_700, 200, 7_700);
        ServerLevel space = ShipSpeedLimitGameTests.space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 3, new Quaterniond(), (level, top) -> {});
            UUID id = deck.ship().getUniqueId();
            BlockPos middle = BlockPos.containing(deck.local(0, -0.5, 0));
            BlockPos corner = BlockPos.containing(deck.local(2, -0.5, 2));
            helper.runAfterDelay(5, () -> {
                NeoForge.EVENT_BUS.post(new ShipCrashEvent(space, middle, 20, 1, false));
                NeoForge.EVENT_BUS.post(new ShipCrashEvent(space, corner, 20, 2, false));
                NeoForge.EVENT_BUS.post(new ShipCrashEvent(space, middle.east(), 20, 0, true));
                NeoForge.EVENT_BUS.post(new ShipCrashEvent(space, pos.above(20), 20, 0, true));
                helper.runAfterDelay(10, () -> {
                    NeoForge.EVENT_BUS.post(new ShipCrashEvent(space, corner.north(), 20, 1, false));
                    helper.runAfterDelay(4, () -> {
                        helper.assertTrue(CrashReport.last(id) == null, "a report came before its second was up");
                        helper.runAfterDelay(10, () -> {
                            CrashReport.Tally told = CrashReport.last(id);
                            deck.remove(space);
                            helper.assertTrue(told != null, "no report a second after the crash");
                            helper.assertTrue(told.cracked() == 3 && told.broken() == 1,
                                    "the report counts " + told.cracked() + " cracked and " + told.broken() + " broken, not 3 and 1");
                            helper.succeed();
                        });
                    });
                });
            });
        });
    }
}
