package com.voidreclaimer.mixin;

import com.voidreclaimer.gametest.GameTestHolders;
import java.lang.reflect.Method;
import net.neoforged.neoforge.gametest.GameTestHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Test infrastructure only: a GameTest class of ours that names CC: Tweaked's types registers no tests when CC is absent, where
 * asking it for its methods ended the dev run on start ({@link GameTestHolders}). Production registers no GameTests at all.
 */
@Mixin(value = GameTestHooks.class, remap = false)
abstract class GameTestHoldersMixin {
    @Redirect(method = "addGameTestMethods",
            at = @At(value = "INVOKE", target = "Ljava/lang/Class;forName(Ljava/lang/String;ZLjava/lang/ClassLoader;)Ljava/lang/Class;"))
    private static Class<?> void_reclaimer$loadWithoutComputerCraft(String holder, boolean initialize, ClassLoader loader) throws ClassNotFoundException {
        return GameTestHolders.load(holder, initialize, loader);
    }

    @Redirect(method = "addGameTestMethods", at = @At(value = "INVOKE", target = "Ljava/lang/Class;getDeclaredMethods()[Ljava/lang/reflect/Method;"))
    private static Method[] void_reclaimer$withoutComputerCraft(Class<?> holder) {
        return GameTestHolders.methods(holder);
    }
}
