package com.voidreclaimer.registry;

import com.voidreclaimer.VoidReclaimer;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Our own sound events. Until real audio exists, {@code sounds.json} (datagen) points them at quiet vanilla sounds,
 * so swapping in custom audio later needs no code changes.
 */
public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUND_EVENTS = DeferredRegister.create(Registries.SOUND_EVENT, VoidReclaimer.MOD_ID);

    public static final Supplier<SoundEvent> THRUSTER = register("thruster");
    public static final Supplier<SoundEvent> DAMPENER = register("dampener");
    public static final Supplier<SoundEvent> SENSOR_PULSE = register("sensor_pulse");
    public static final Supplier<SoundEvent> SENSOR_ECHO = register("sensor_echo");
    public static final Supplier<SoundEvent> SENSOR_HUM = register("sensor_hum");
    public static final Supplier<SoundEvent> PROSPECTOR_PING = register("prospector_ping");
    public static final Supplier<SoundEvent> NANITE_BUILD = register("nanite_build");
    public static final Supplier<SoundEvent> MASS_DRIVER_LAUNCH = register("mass_driver_launch");
    public static final Supplier<SoundEvent> ACID_DRIZZLE = register("acid_drizzle");
    /** Everyone on Earth hears it as the Climate Shield goes up. */
    public static final Supplier<SoundEvent> SHIELD_UP = register("shield_up");
    /** The AI alone hears it as it goes into low power. */
    public static final Supplier<SoundEvent> LOW_POWER = register("low_power");
    /** The AI alone hears it near a G-force limit, played by its client; higher at the limit. */
    public static final Supplier<SoundEvent> G_FORCE_WARNING = register("g_force_warning");
    /** Ambience heard through contact (ambience-sounds): a ship's hum and creaks through its deck. */
    public static final Supplier<SoundEvent> AMBIENCE_SHIP_HUM = register("ambience_ship_hum");
    /** A wreck's failing electrics, through its hull. */
    public static final Supplier<SoundEvent> AMBIENCE_WRECK_ELECTRICS = register("ambience_wreck_electrics");
    /** The drill's or the cutter's vibration, through the rock. */
    public static final Supplier<SoundEvent> AMBIENCE_CUTTING = register("ambience_cutting");
    /** Instrument interference near a black hole (blackhole-interference): a crackle that grows with the hole's pull. */
    public static final Supplier<SoundEvent> AMBIENCE_BLACK_HOLE_CRACKLE = register("ambience_black_hole_crackle");
    /** A launch's rumble, through the pad (launch-rumble). */
    public static final Supplier<SoundEvent> AMBIENCE_LAUNCH_RUMBLE = register("ambience_launch_rumble");
    /** The collision warning's alarm under three seconds to impact (crash damage PR 4, {@code client/hud/ClientClosing}). */
    public static final Supplier<SoundEvent> CLOSING_ALARM = register("closing_alarm");
    /** A crash's crunch (crash damage PR 1, {@code ship/CrashFx}): volume and pitch set by the hit's speed. */
    public static final Supplier<SoundEvent> CRASH_CRUNCH = register("crash_crunch");

    /** The Powered Press's ram hits its pads. */
    public static final Supplier<SoundEvent> POWERED_PRESS_HIT = register("powered_press_hit");

    /** The Recycler's end of an item, both at once: its rollers' last grind, and what falls into the tray. It is silent while it works. */
    public static final Supplier<SoundEvent> RECYCLER_GRIND = register("recycler_grind");
    public static final Supplier<SoundEvent> RECYCLER_DONE = register("recycler_done");

    private ModSounds() {}

    private static Supplier<SoundEvent> register(String name) {
        return SOUND_EVENTS.register(name, () -> SoundEvent.createVariableRangeEvent(VoidReclaimer.id(name)));
    }
}
