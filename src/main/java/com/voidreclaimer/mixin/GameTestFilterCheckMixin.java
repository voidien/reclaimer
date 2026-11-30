package com.voidreclaimer.mixin;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.GameTestFilter;
import com.voidreclaimer.gametest.WarmRuns;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import net.minecraft.gametest.framework.GameTestBatch;
import net.minecraft.gametest.framework.GameTestBatchFactory;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Test infrastructure only: with {@code -PgametestFilter=<terms>}, logs {@code VR_FILTER_NO_MATCH <term>} for each term that picks none of
 * the tests this suite registered ({@link GameTestFilter#unmatched}), which {@code tools/gametest.sh} fails on. The tests reach the batch
 * factory after the suite's own namespace check, so a term naming the other suite's test is caught here and not at registration. A full
 * run, one lane of a run (a term may pick only the other lane's tests) and a warm server (whose requests pick their own) are not checked.
 */
@Mixin(GameTestBatchFactory.class)
abstract class GameTestFilterCheckMixin {
    @Inject(method = "fromTestFunction", at = @At("HEAD"))
    private static void void_reclaimer$checkFilter(Collection<TestFunction> tests, ServerLevel level,
                                                    CallbackInfoReturnable<Collection<GameTestBatch>> cir) {
        String lane = System.getProperty(GameTestFilter.LANE_PROPERTY);
        if (WarmRuns.on() || (lane != null && !lane.isBlank())) {
            return;
        }
        List<Map.Entry<String, String>> named = tests.stream()
                .map(test -> Map.entry(WarmRuns.classOf(test.testName()), test.testName()))
                .toList();
        for (String term : GameTestFilter.unmatched(System.getProperty(GameTestFilter.PROPERTY), named)) {
            VoidReclaimer.LOGGER.error("VR_FILTER_NO_MATCH {}: the filter term matches no test of this suite (another suite's, or misspelled)",
                    term);
        }
    }
}
