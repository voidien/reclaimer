package com.voidreclaimer.mixin;

import com.voidreclaimer.gametest.LeftBehind;
import com.voidreclaimer.gametest.LeftPlayers;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.GameTestBatch;
import net.minecraft.gametest.framework.GameTestBatchFactory;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Test infrastructure only: every batch vanilla made from the registered tests runs {@link LeftPlayers#afterBatch} and
 * {@link LeftBehind#afterBatch} after its own after-batch step, so a run's log names any player a batch leaves online and the test that
 * joined it, and the chunk tickets, ships and lit portal panes it leaves. {@link LeftBehind#beforeBatch} runs before its own before-batch
 * step, so those count only what the batch added. The batches and their order are kept as they are ({@code GameTestShuffleMixin} orders
 * them).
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
                before.accept(level);
            }, batch.afterBatchFunction().andThen(level -> LeftPlayers.afterBatch(name, level))
                    .andThen(level -> LeftBehind.afterBatch(name, level))));
        }
        cir.setReturnValue(checked);
    }
}
