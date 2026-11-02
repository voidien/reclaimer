package com.voidreclaimer.mixin;

import com.voidreclaimer.gametest.GameTestFilter;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Test infrastructure only: {@code tools/gametest.sh --chunk-delay} makes chunks slow to finish, so a test that needs one within so many ticks
 * fails every time, and not one run in fifty on a slow machine. A chunk's last steps are tasks for the main thread, and here they wait for every
 * Nth tick. All that are queued run then, so it delays a chunk without limiting how many finish. Only this outer door waits: a block of code
 * that asks for a chunk and waits for it goes round through the executor itself, so nothing can hang on a tick that never comes.
 */
@Mixin(ServerChunkCache.class)
abstract class GameTestChunkDelayMixin {
    @Shadow
    @Final
    ServerLevel level;

    @Inject(method = "pollTask", at = @At("HEAD"), cancellable = true)
    private void void_reclaimer$waitForTheNthTick(CallbackInfoReturnable<Boolean> cir) {
        if (GameTestFilter.chunkTasksWait(level.getServer().getTickCount())) {
            cir.setReturnValue(false);
        }
    }
}
