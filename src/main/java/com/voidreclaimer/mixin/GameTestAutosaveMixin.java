package com.voidreclaimer.mixin;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.GameTestShuffle;
import java.util.OptionalInt;
import java.util.OptionalLong;
import net.minecraft.gametest.framework.GameTestServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Test infrastructure only: with {@code -PgametestShuffle=SEED} the GameTest server's first autosave comes at the tick the seed gives
 * ({@link GameTestShuffle#firstAutosave}), not at vanilla's 6,000, so a different test is mid-tick when the saves come each run, and the log
 * says the tick ({@code VR_AUTOSAVE}). Without a seed nothing changes. Only the GameTest server runs it.
 */
@Mixin(GameTestServer.class)
abstract class GameTestAutosaveMixin {
    @Inject(method = "initServer", at = @At("RETURN"))
    private void void_reclaimer$moveFirstAutosave(CallbackInfoReturnable<Boolean> cir) {
        OptionalLong seed = GameTestShuffle.seed(System.getProperty(GameTestShuffle.PROPERTY));
        OptionalInt first = GameTestShuffle.firstAutosave(seed);
        if (first.isPresent()) {
            ((MinecraftServerAutosaveAccessor) this).void_reclaimer$setTicksUntilAutosave(first.getAsInt());
            VoidReclaimer.LOGGER.info("VR_AUTOSAVE seed {}: first autosave at server tick {}, then every {} ticks", seed.getAsLong(),
                    first.getAsInt(), GameTestShuffle.AUTOSAVE_INTERVAL);
        }
    }
}
