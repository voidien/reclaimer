package com.voidreclaimer.mixin;

import com.voidreclaimer.gametest.GameTestFilter;
import com.voidreclaimer.ship.Ships;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Test infrastructure only: Sable makes a ship's plot chunks itself, so they never pass the door in {@link GameTestChunkDelayMixin}. Here
 * {@code tools/gametest.sh --chunk-delay} holds what's in a plot chunk back from ticking until N ticks after it was first asked, which is
 * what a test relying on a new ship's block entities running at once needs to meet.
 */
@Mixin(LevelChunk.class)
abstract class GameTestPlotDelayMixin {
    @Unique
    private static final Map<LevelChunk, Integer> void_reclaimer$firstAsked = new WeakHashMap<>();

    @Shadow
    @Final
    Level level;

    @Inject(method = "isTicking", at = @At("HEAD"), cancellable = true)
    private void void_reclaimer$holdAPlotChunkBack(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        int delay = GameTestFilter.chunkDelay();
        if (delay > 1 && level instanceof ServerLevel server && Ships.inPlots(server, pos)) {
            int now = server.getServer().getTickCount();
            if (now - void_reclaimer$firstAsked.computeIfAbsent((LevelChunk) (Object) this, chunk -> now) < delay) {
                cir.setReturnValue(false);
            }
        }
    }
}
