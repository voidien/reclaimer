package com.voidreclaimer.datagen;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.registry.ModSounds;
import net.minecraft.data.PackOutput;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import net.neoforged.neoforge.common.data.SoundDefinition;
import net.neoforged.neoforge.common.data.SoundDefinitionsProvider;

/** Placeholder audio: each of our sound events plays a vanilla sound event until custom audio exists. */
public final class ModSoundDefinitionsProvider extends SoundDefinitionsProvider {
    public ModSoundDefinitionsProvider(PackOutput output, ExistingFileHelper helper) {
        super(output, VoidReclaimer.MOD_ID, helper);
    }

    @Override
    public void registerSounds() {
        add(ModSounds.THRUSTER, definition()
                .subtitle("subtitles.void_reclaimer.thruster")
                .with(vanilla("item.elytra.flying").pitch(1.6).volume(0.5)));
        add(ModSounds.DAMPENER, definition()
                .subtitle("subtitles.void_reclaimer.dampener")
                .with(vanilla("block.beacon.ambient").pitch(0.6)));
        add(ModSounds.SENSOR_PULSE, definition()
                .subtitle("subtitles.void_reclaimer.sensor_pulse")
                .with(vanilla("block.beacon.power_select").pitch(1.4).volume(0.6)));
        add(ModSounds.SENSOR_ECHO, definition()
                .subtitle("subtitles.void_reclaimer.sensor_echo")
                .with(vanilla("block.amethyst_block.chime").volume(1.5)));
        add(ModSounds.SENSOR_HUM, definition()
                .subtitle("subtitles.void_reclaimer.sensor_hum")
                .with(vanilla("block.note_block.bit")));
        add(ModSounds.PROSPECTOR_PING, definition()
                .subtitle("subtitles.void_reclaimer.prospector_ping")
                .with(vanilla("block.note_block.pling").pitch(1.2).volume(0.5)));
        add(ModSounds.NANITE_BUILD, definition()
                .subtitle("subtitles.void_reclaimer.nanite_build")
                .with(vanilla("block.amethyst_cluster.place").pitch(1.5).volume(0.7)));
        add(ModSounds.ACID_DRIZZLE, definition()
                .subtitle("subtitles.void_reclaimer.acid_drizzle")
                .with(vanilla("weather.rain").pitch(1.3).volume(0.5)));
        add(ModSounds.MASS_DRIVER_LAUNCH, definition()
                .subtitle("subtitles.void_reclaimer.mass_driver_launch")
                .with(vanilla("entity.generic.explode").pitch(0.7).volume(0.6)));
        // The collision warning's alarm (closing-warning): a vanilla stand-in until real audio exists.
        add(ModSounds.CLOSING_ALARM, definition()
                .subtitle("subtitles.void_reclaimer.closing_alarm")
                .with(vanilla("block.note_block.bit").pitch(1.6).volume(0.9)));
        // A crash's crunch (crash-fx): vanilla stand-ins until real audio exists; ship/CrashFx sets volume and pitch by the speed.
        add(ModSounds.CRASH_CRUNCH, definition()
                .subtitle("subtitles.void_reclaimer.crash_crunch")
                .with(vanilla("entity.zombie.attack_iron_door").pitch(0.6).volume(0.7))
                .with(vanilla("block.anvil.land").pitch(0.5).volume(0.5)));
        // The Powered Press (press-look; the owner, 2026-12-25: not Create's own press sound): a vanilla stand-in until real audio exists.
        add(ModSounds.POWERED_PRESS_HIT, definition()
                .subtitle("subtitles.void_reclaimer.powered_press_hit")
                .with(vanilla("block.heavy_core.place").pitch(0.7).volume(0.9)));
        // The Recycler (recycler-model): vanilla stand-ins until real audio exists, a low grindstone and a fall of gravel.
        // They play together as an item ends, so only the second has a subtitle.
        add(ModSounds.RECYCLER_GRIND, definition()
                .with(vanilla("block.grindstone.use").pitch(0.6).volume(0.6)));
        add(ModSounds.RECYCLER_DONE, definition()
                .subtitle("subtitles.void_reclaimer.recycler_done")
                .with(vanilla("block.gravel.break").pitch(0.8).volume(0.7)));
        add(ModSounds.SHIELD_UP, definition()
                .subtitle("subtitles.void_reclaimer.shield_up")
                .with(vanilla("block.beacon.activate").pitch(0.8)));
        add(ModSounds.LOW_POWER, definition()
                .subtitle("subtitles.void_reclaimer.low_power")
                .with(vanilla("block.beacon.deactivate").pitch(1.4)));
        add(ModSounds.G_FORCE_WARNING, definition()
                .subtitle("subtitles.void_reclaimer.g_force_warning")
                .with(vanilla("block.note_block.bass").pitch(0.8).volume(0.8)));
        // Ambience through contact (ambience-sounds): quiet vanilla stand-ins until real audio exists.
        add(ModSounds.AMBIENCE_SHIP_HUM, definition()
                .subtitle("subtitles.void_reclaimer.ambience_ship_hum")
                .with(vanilla("block.beacon.ambient").pitch(0.5).volume(0.6)));
        add(ModSounds.AMBIENCE_WRECK_ELECTRICS, definition()
                .subtitle("subtitles.void_reclaimer.ambience_wreck_electrics")
                .with(vanilla("block.respawn_anchor.ambient").pitch(1.4).volume(0.7)));
        add(ModSounds.AMBIENCE_CUTTING, definition()
                .subtitle("subtitles.void_reclaimer.ambience_cutting")
                .with(vanilla("block.grindstone.use").pitch(0.6).volume(0.5)));
        add(ModSounds.AMBIENCE_BLACK_HOLE_CRACKLE, definition()
                .subtitle("subtitles.void_reclaimer.ambience_black_hole_crackle")
                .with(vanilla("block.fire.ambient").pitch(1.8).volume(0.8)));
        add(ModSounds.AMBIENCE_LAUNCH_RUMBLE, definition()
                .subtitle("subtitles.void_reclaimer.ambience_launch_rumble")
                .with(vanilla("ambient.basalt_deltas.loop").pitch(0.6).volume(0.8)));
    }

    private static SoundDefinition.Sound vanilla(String event) {
        return sound("minecraft:" + event, SoundDefinition.SoundType.EVENT);
    }
}
