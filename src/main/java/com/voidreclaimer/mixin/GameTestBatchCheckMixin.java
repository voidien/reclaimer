package com.voidreclaimer.mixin;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.GameTestShuffle;
import com.voidreclaimer.gametest.LeftAtGate;
import com.voidreclaimer.gametest.LeftBehind;
import com.voidreclaimer.gametest.LeftPlayers;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.OptionalLong;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.GameTestBatch;
import net.minecraft.gametest.framework.GameTestBatchFactory;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Test infrastructure only: every batch vanilla made from the registered tests runs {@link LeftPlayers#afterBatch} and
 * {@link LeftBehind#afterBatch} after its own after-batch step, so a run's log names any player a batch leaves online and the test that
 * joined it, and the chunk tickets, ships and lit portal panes it leaves. {@link LeftBehind#beforeBatch} runs before its own before-batch
 * step, so those count only what the batch added. {@link LeftAtGate} then takes away
 * the ships the batch left at the gate on Earth, after the lines that count them. With {@code -PgametestShuffle=SEED} the batches then run in the order the seed gives
 * ({@link GameTestShuffle}), and the log says the seed and the order; without it their order is kept.
 * <p>
 * One injector does both: a second one at the same return (the shuffle had its own mixin until 2026-12-05) never ran, because setting a
 * return value cancels the injectors after it, so every shuffled run (each full CI since 2026-11-27) ran with no batch checks, and test
 * players left online stayed to the end of the run (the full CI of 2026-12-05 on 5c92250e5 went red so).
 */
@Mixin(GameTestBatchFactory.class)
abstract class GameTestBatchCheckMixin {
    @Inject(method = "fromTestFunction", at = @At("RETURN"), cancellable = true)
    private static void void_reclaimer$checkAfterBatch(CallbackInfoReturnable<Collection<GameTestBatch>> cir) {
        List<GameTestBatch> checked = new ArrayList<>();
        for (GameTestBatch batch : cir.getReturnValue()) {
            String name = batch.name();
            Consumer<ServerLevel> before = batch.beforeBatchFunction();
            checked.add(new GameTestBatch(name, batch.gameTestInfos(), level -> {
                LeftBehind.beforeBatch(level);
                LeftAtGate.beforeBatch(level.getServer());
                before.accept(level);
            }, batch.afterBatchFunction().andThen(level -> LeftPlayers.afterBatch(name, level))
                    .andThen(level -> LeftBehind.afterBatch(name, level))
                    .andThen(level -> LeftAtGate.afterBatch(name, batch.gameTestInfos().stream().map(GameTestInfo::getTestName).toList(), level.getServer()))));
        }
        OptionalLong seed = GameTestShuffle.seed(System.getProperty(GameTestShuffle.PROPERTY));
        if (seed.isPresent()) {
            checked = GameTestShuffle.order(checked, GameTestBatch::name, seed.getAsLong());
            VoidReclaimer.LOGGER.info("VR_SHUFFLE seed {}: {} batches, first {}", seed.getAsLong(), checked.size(),
                    checked.stream().limit(5).map(GameTestBatch::name).toList());
        }
        cir.setReturnValue(checked);
    }
}
