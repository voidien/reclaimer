package com.voidreclaimer.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.voidreclaimer.gametest.LeftAtGate;
import net.minecraft.gametest.framework.GameTestInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/** Test infrastructure only: says whose code runs while a GameTest's own does, so a ship it makes is known as its ({@link LeftAtGate}). */
@Mixin(GameTestInfo.class)
abstract class GameTestRunningMixin {
    @Shadow
    public abstract String getTestName();

    @WrapMethod(method = "tickInternal")
    private void void_reclaimer$sayWhoRuns(Operation<Void> original) {
        LeftAtGate.run(getTestName(), original::call);
    }
}
