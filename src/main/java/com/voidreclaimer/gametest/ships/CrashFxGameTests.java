package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.event.ShipCrashEvent;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.ship.CrashFx;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/** How a crash sounds and looks (crash damage PR 1): a crunch for each part of a hit, debris for a crack only, within a budget a tick. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CrashFxGameTests {
    private CrashFxGameTests() {}

    /**
     * On a deck: a break makes a crunch and no debris; two cracks beside it share that crunch and throw debris; then a hit on the whole
     * deck, block after block in one tick, never sends more debris than the budget.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aCrashCrunchesOnceAPlaceAndThrowsDebrisOnlyOffCracksWithinItsBudget(GameTestHelper helper) {
        BlockPos pos = new BlockPos(7_800, 200, 7_700);
        ServerLevel space = ShipSpeedLimitGameTests.space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 6, new Quaterniond(), (level, top) -> {});
            BlockPos middle = BlockPos.containing(deck.local(0, -0.5, 0));
            helper.runAfterDelay(5, () -> {
                int crunchesBefore = CrashFx.crunchesThisTick();
                int particlesBefore = CrashFx.particlesThisTick();
                NeoForge.EVENT_BUS.post(new ShipCrashEvent(space, middle, 100, 0, true));
                helper.assertTrue(CrashFx.crunchesThisTick() == crunchesBefore + 1, "a break made no crunch");
                helper.assertTrue(CrashFx.particlesThisTick() == particlesBefore, "a break threw debris as well as vanilla's own");
                BlockPos beside = (middle.getX() & 7) == 7 ? middle.west() : middle.east();
                NeoForge.EVENT_BUS.post(new ShipCrashEvent(space, beside, 100, 1, false));
                NeoForge.EVENT_BUS.post(new ShipCrashEvent(space, beside, 100, 1, false));
                helper.assertTrue(CrashFx.crunchesThisTick() == crunchesBefore + 1, "blocks side by side crunched apart");
                helper.assertTrue(CrashFx.particlesThisTick() > particlesBefore, "a crack threw no debris");
                for (int dx = -6; dx <= 6; dx++) {
                    for (int dz = -6; dz <= 6; dz++) {
                        NeoForge.EVENT_BUS.post(new ShipCrashEvent(space, BlockPos.containing(deck.local(dx, -0.5, dz)), 200, 1, false));
                    }
                }
                int sent = CrashFx.particlesThisTick();
                int crunches = CrashFx.crunchesThisTick();
                deck.remove(space);
                helper.assertTrue(sent > 0 && sent <= 240, "a hit on 169 blocks sent " + sent + " debris, past the budget of 240");
                helper.assertTrue(crunches <= 6, "a hit on 169 blocks played " + crunches + " crunches, past the budget of 6");
                helper.succeed();
            });
        });
    }
}
