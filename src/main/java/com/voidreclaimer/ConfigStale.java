package com.voidreclaimer;

import java.util.List;
import java.util.Locale;
import javax.annotation.Nullable;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * A warning in the log for each config value a file kept from an old default (the owner's idea n1118c-config-stale): NeoForge leaves a
 * value already in {@code void_reclaimer-common.toml} when its default changes, which happened three times (the spin numbers, the
 * Station Core's chest, {@code veinRicherMost}), on the owner's machine too. Read when the file loads and each time it is reloaded. A
 * default that changes from now on adds its old value to {@link #changed}. The client config's lists are in
 * {@code client/ClientConfigStale}, which only a client loads (backlog n1127d-client-config-snapshot).
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class ConfigStale {
    private ConfigStale() {}

    /** One option whose default changed: the default it had before, and the day it changed. */
    public record Changed(ModConfigSpec.ConfigValue<? extends Number> option, double was, String since) {}

    /** One yes-or-no option whose default changed: the default it had before, and the day it changed. */
    public record ChangedFlag(ModConfigSpec.BooleanValue option, boolean was, String since) {}

    /** One option that is one of a fixed set of names, whose default changed: the name it had before, and the day it changed. */
    public record ChangedEnum(ModConfigSpec.EnumValue<?> option, String was, String since) {}

    /** Every named-choice option whose default has changed, with its old default: none yet ({@code link.shellPrices} is still PARTS). */
    static List<ChangedEnum> changedEnums() {
        return List.of();
    }

    /** Every yes-or-no option whose default has changed, with its old default. */
    static List<ChangedFlag> changedFlags() {
        // crash.wearsFirst was on until 5002525f4 (2026-11-13), then off until the owner's answer of 2026-12-13 (row n1213a-q-crash-wears-first):
        // an old file keeps it off, and a crash then takes health at once.
        // ships.catchUpOrbits was off until the whole orbit catch-up was built (2026-11-30): an old file keeps it off, and a vessel back
        // after time away in a black hole's reach wakes where it was.
        return List.of(new ChangedFlag(Config.CRASH_WEARS_FIRST, false, "2026-12-13"), new ChangedFlag(Config.SHIP_CATCH_UP_ORBITS, false, "2026-11-30"));
    }

    /** Every numeric option whose default has changed, with its old default. */
    static List<Changed> changed() {
        return List.of(new Changed(Config.SPIN_GRAVITY_THRESHOLD, 0.1, "2026-11-10"), new Changed(Config.SPIN_HOLD_SHARE, 0.1, "2026-11-10"),
                new Changed(Config.CORE_CHEST_SLOTS, 27, "2026-11-11"), new Changed(Config.CORE_CHEST_MAX_SLOTS, 256, "2026-11-11"),
                new Changed(Config.VEIN_RICHER_MOST, 2.0, "2026-11-16"),
                // Softer hits (the owner's answers of 2026-12-13, rows n1213a-q-crash-harm-start and n1213a-q-crash-top-share): harm from 5
                // blocks a second, not 2.4, and half the health under the plating at top speed, not all of it.
                new Changed(Config.GFORCE_INSTANT_LIMIT, 30.0, "2026-12-13"), new Changed(Config.CRASH_AT_TOP_SPEED, 1.0, "2026-12-13"),
                // Nearer and slower (the owner, 2026-11-21, row n1120b-dock-numbers).
                new Changed(Config.LINK_DOCK_REACH, 3.0, "2026-11-21"), new Changed(Config.LINK_DOCK_MOST_SPEED, 2.0, "2026-11-21"),
                // The numbers whose defaults changed from 2026-11-11 to 2026-11-18 before this list covered them (config-stale-fill);
                // an old file kept each of these with no warning. wearsFirst (a yes-or-no option) is in changedFlags.
                new Changed(Config.MASS_FE_BASE, 5, "2026-11-11"), new Changed(Config.MASS_FE_PER_MASS, 40, "2026-11-11"),
                new Changed(Config.HELPER_PAD_FE_BUFFER, 4000, "2026-11-12"), new Changed(Config.PYLON_STRESS, 128, "2026-11-12"),
                new Changed(Config.BLACK_HOLE_HEIGHT_RANGE, 200, "2026-11-13"), new Changed(Config.RELIC_HEIGHT_RANGE, 160, "2026-11-13"),
                new Changed(Config.TUG_MOST_BLOCKS, 500, "2026-11-13"), new Changed(Config.HELPER_SHIP_SPEED, 4.0, "2026-11-14"),
                new Changed(Config.DUST_COLLECTOR_TURTLE_SCOOP, 0.2, "2026-11-16"), new Changed(Config.FABRICATOR_CABLE_BLOCKS, 32, "2026-11-17"),
                new Changed(Config.BLOCK_WEAR_CRASH_STEP, 0.1, "2026-11-18"), new Changed(Config.HEATER_FUEL_TICKS, 800, "2026-11-25"),
                new Changed(Config.SPAWN_SPREAD, 4.0, "2026-12-11"), new Changed(Config.INTAKE_SCOOP, 0.02, "2026-12-25"));
    }

    @SubscribeEvent
    static void onLoad(ModConfigEvent.Loading event) {
        tell(event.getConfig());
    }

    @SubscribeEvent
    static void onReload(ModConfigEvent.Reloading event) {
        tell(event.getConfig());
    }

    private static void tell(ModConfig config) {
        // A server's config taken into memory (ConfigSync) is the server's business, not this game's file.
        if (config.getSpec() != Config.SPEC || ConfigSync.fromServer()) {
            return;
        }
        warnAll(changed(), changedFlags(), changedEnums(), COMMON_FILE);
    }

    /** The common config's file, named in its warnings. */
    static final String COMMON_FILE = "void_reclaimer-common.toml";

    /** Logs a warning for each option on the three lists still at its old default, naming {@code file} as the place of its line. */
    public static void warnAll(List<Changed> numbers, List<ChangedFlag> flags, List<ChangedEnum> names, String file) {
        for (Changed changed : numbers) {
            String warning = warning(String.join(".", changed.option().getPath()), changed.option().get().doubleValue(), changed.was(),
                    changed.option().getDefault().doubleValue(), changed.since(), file);
            if (warning != null) {
                VoidReclaimer.LOGGER.warn(warning);
            }
        }
        for (ChangedFlag changed : flags) {
            String warning = warning(String.join(".", changed.option().getPath()), changed.option().get(), changed.was(),
                    changed.option().getDefault(), changed.since(), file);
            if (warning != null) {
                VoidReclaimer.LOGGER.warn(warning);
            }
        }
        for (ChangedEnum changed : names) {
            String warning = warning(String.join(".", changed.option().getPath()), changed.option().get().name(), changed.was(),
                    changed.option().getDefault().name(), changed.since(), file);
            if (warning != null) {
                VoidReclaimer.LOGGER.warn(warning);
            }
        }
    }

    /** The warning for an option whose value is {@code value}: null unless that is its old default {@code was}, and not today's {@code now}. */
    @Nullable
    static String warning(String path, double value, double was, double now, String since) {
        return warning(path, value, was, now, since, COMMON_FILE);
    }

    /** The same, naming the config file {@code file}. */
    @Nullable
    public static String warning(String path, double value, double was, double now, String since, String file) {
        if (value != was || was == now) {
            return null;
        }
        return told(path, number(value), since, number(now), file);
    }

    /** The same for a yes-or-no option. */
    @Nullable
    static String warning(String path, boolean value, boolean was, boolean now, String since) {
        return warning(path, value, was, now, since, COMMON_FILE);
    }

    /** The same for a yes-or-no option, naming the config file {@code file}. */
    @Nullable
    public static String warning(String path, boolean value, boolean was, boolean now, String since, String file) {
        if (value != was || was == now) {
            return null;
        }
        return told(path, Boolean.toString(value), since, Boolean.toString(now), file);
    }

    /** The same for a named choice. */
    @Nullable
    static String warning(String path, String value, String was, String now, String since) {
        return warning(path, value, was, now, since, COMMON_FILE);
    }

    /** The same for a named choice, naming the config file {@code file}. */
    @Nullable
    public static String warning(String path, String value, String was, String now, String since, String file) {
        if (!value.equals(was) || was.equals(now)) {
            return null;
        }
        return told(path, value, since, now, file);
    }

    private static String told(String path, String value, String since, String now, String file) {
        return "Config " + path + " is " + value + ", its default before " + since + "; the default now is " + now
                + ". Delete its line in " + file + " to take the new one.";
    }

    private static String number(double value) {
        return value == Math.rint(value) ? Long.toString((long) value) : String.format(Locale.ROOT, "%s", value);
    }
}
