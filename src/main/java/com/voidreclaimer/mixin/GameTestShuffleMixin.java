package com.voidreclaimer.mixin;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.GameTestShuffle;
import java.util.Collection;
import java.util.List;
import java.util.OptionalLong;
import net.minecraft.gametest.framework.GameTestBatch;
import net.minecraft.gametest.framework.GameTestBatchFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Test infrastructure only: with {@code -PgametestShuffle=SEED} the batches vanilla made from the registered tests run in the order the
 * seed gives ({@link GameTestShuffle}), and the log says the seed and the order. Without the property nothing changes.
 */
@Mixin(GameTestBatchFactory.class)
abstract class GameTestShuffleMixin {
    @Inject(method = "fromTestFunction", at = @At("RETURN"), cancellable = true)
    private static void void_reclaimer$shuffle(CallbackInfoReturnable<Collection<GameTestBatch>> cir) {
        OptionalLong seed = GameTestShuffle.seed(System.getProperty(GameTestShuffle.PROPERTY));
        if (seed.isEmpty()) {
            return;
        }
        List<GameTestBatch> ordered = GameTestShuffle.order(cir.getReturnValue(), GameTestBatch::name, seed.getAsLong());
        VoidReclaimer.LOGGER.info("VR_SHUFFLE seed {}: {} batches, first {}", seed.getAsLong(), ordered.size(),
                ordered.stream().limit(5).map(GameTestBatch::name).toList());
        cir.setReturnValue(ordered);
    }
}
