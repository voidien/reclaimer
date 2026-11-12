package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.cc.CCCompat;
import java.lang.reflect.Method;
import net.neoforged.fml.ModList;

/**
 * Test infrastructure only: lets a dev run start without CC: Tweaked. Outside production NeoForge registers every mod's GameTests,
 * whatever namespaces are enabled, by asking each {@code @GameTestHolder} class for its methods; a class with a CC type in a method's
 * signature (a lambda that captures a test computer counts) then fails to load with CC absent, and the server died on start
 * ({@code NoClassDefFoundError}, seen 2026-11-07 in an addon's dev run). Such a class of ours registers no tests instead, and the log
 * says so. With CC there, or for any other missing class, nothing changes: the error is thrown as before.
 */
public final class GameTestHolders {
    /** CC: Tweaked's classes, as a {@code NoClassDefFoundError} names one. */
    private static final String CC_CLASSES = "dan200/computercraft/";

    private GameTestHolders() {}

    /** Stands in for a holder that could not be loaded: it has no methods, so no tests. */
    private static final class None {}

    /**
     * The holder class of that name, loaded as NeoForge loads it; the empty stand-in for a class of ours that needs CC when CC is
     * absent (linking it already fails when a CC type is in a catch clause or a field).
     */
    public static Class<?> load(String holder, boolean initialize, ClassLoader loader) throws ClassNotFoundException {
        try {
            return Class.forName(holder, initialize, loader);
        } catch (NoClassDefFoundError missing) {
            if (!skips(holder, missing.getMessage(), ModList.get().isLoaded(CCCompat.MOD_ID))) {
                throw missing;
            }
            warn(holder, missing);
            return None.class;
        }
    }

    private static void warn(String holder, NoClassDefFoundError missing) {
        VoidReclaimer.LOGGER.warn("GameTests of {} are not registered: they need CC: Tweaked, which is not loaded ({})",
                holder.substring(holder.lastIndexOf('.') + 1), missing.getMessage());
    }

    /** {@code holder}'s methods, for NeoForge to look for GameTests in; none for a class of ours that needs CC when CC is absent. */
    public static Method[] methods(Class<?> holder) {
        try {
            return holder.getDeclaredMethods();
        } catch (NoClassDefFoundError missing) {
            if (!skips(holder.getName(), missing.getMessage(), ModList.get().isLoaded(CCCompat.MOD_ID))) {
                throw missing;
            }
            warn(holder.getName(), missing);
            return new Method[0];
        }
    }

    /**
     * Whether a holder that could not give its methods is left out, not fatal: it is one of ours, the class that could not be found
     * is CC's, and CC is not loaded. {@code missing} is the error's message: the class's name, with slashes or dots.
     */
    static boolean skips(String holder, String missing, boolean ccLoaded) {
        return !ccLoaded && holder.startsWith(GameTestHolders.class.getPackageName() + ".") && missing != null
                && missing.replace('.', '/').contains(CC_CLASSES);
    }
}
