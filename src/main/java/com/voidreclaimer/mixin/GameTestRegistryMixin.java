package com.voidreclaimer.mixin;

import com.voidreclaimer.gametest.GameTestFilter;
import com.voidreclaimer.gametest.WarmRuns;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestRegistry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.reflect.Method;
import java.util.Set;

/**
 * Test infrastructure only: with {@code -PgametestFilter=<terms>} (system property {@code void_reclaimer.gametestFilter})
 * the GameTest server registers only the tests whose class or method name matches, so one class or test runs in
 * seconds instead of all of them. Without the property everything runs but the tests that span a restart. It filters at registration because a test's
 * name does not contain its class name (our classes are not template-prefixed). {@code -PgametestLane=N/M} keeps one lane's share
 * of whatever the filter leaves (a batch whole, see {@link GameTestFilter#inLane}).
 */
@Mixin(GameTestRegistry.class)
abstract class GameTestRegistryMixin {
    @Inject(method = "register(Ljava/lang/reflect/Method;Ljava/util/Set;)V", at = @At("HEAD"), cancellable = true)
    private static void void_reclaimer$filter(Method testMethod, Set<String> allowedNamespaces, CallbackInfo ci) {
        // A batch's setup and tidy-up register whatever the filter says: vanilla calls them only for a batch that runs, and a filtered
        // run that left out a sweep batch's restore ran every later batch with crashes breaking nothing (CrashGameTests.aRamShattersRock,
        // 2026-11-16). By name they were filtered as tests, and one named like a bench (afterYawBench) never registered at all.
        if (testMethod.isAnnotationPresent(BeforeBatch.class) || testMethod.isAnnotationPresent(AfterBatch.class)) {
            return;
        }
        String filter = System.getProperty(GameTestFilter.PROPERTY);
        String className = testMethod.getDeclaringClass().getSimpleName();
        GameTest test = testMethod.getAnnotation(GameTest.class);
        String batch = test == null ? null : test.batch();
        // -PgametestLane=N/M: only this lane's share of the suite, so M checkouts can run it side by side (tools/gametest.sh --lane).
        if (!GameTestFilter.registers(filter, className, testMethod.getName())
                || !GameTestFilter.inLane(System.getProperty(GameTestFilter.LANE_PROPERTY), batch, className)) {
            ci.cancel();
        } else {
            WarmRuns.note(testMethod.getDeclaringClass().getSimpleName(), testMethod.getName());
        }
    }
}
