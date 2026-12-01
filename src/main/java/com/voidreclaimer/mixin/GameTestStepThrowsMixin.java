package com.voidreclaimer.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.voidreclaimer.gametest.StepThrows;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestSequence;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/**
 * Test infrastructure only: a step of a GameTest's sequence that throws anything but an assertion fails that test rather than crashing
 * the server ({@link StepThrows}). Both of vanilla's callers of {@code tick} (each tick, and the last one) go through it.
 */
@Mixin(GameTestSequence.class)
abstract class GameTestStepThrowsMixin {
    @Shadow
    @Final
    GameTestInfo parent;

    @WrapMethod(method = "tick")
    private void void_reclaimer$failNotCrash(long tick, Operation<Void> original) {
        StepThrows.run(() -> original.call(tick), parent::fail);
    }
}
