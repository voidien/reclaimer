package com.voidreclaimer.client.sound;

import com.voidreclaimer.ClientConfig;
import java.util.function.BooleanSupplier;
import java.util.function.DoubleSupplier;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

/**
 * An ambience loop heard through contact ({@link AmbienceSounds}): it fades in while its contact holds and out, then stops, when it doesn't.
 * Under the game's Ambient/Environment volume, times our own {@code sound.ambienceVolume}.
 */
public final class AmbienceLoop extends AbstractTickableSoundInstance {
    private static final float FADE_PER_TICK = 0.05f;

    private final LocalPlayer player;
    private final DoubleSupplier level;
    private final float loudest;

    public AmbienceLoop(LocalPlayer player, SoundEvent sound, BooleanSupplier heard, float loudest) {
        this(player, sound, (DoubleSupplier) () -> heard.getAsBoolean() ? 1.0 : 0.0, loudest);
    }

    /** A loop as loud as {@code level} (0 to 1) of its {@code loudest}, for a contact that comes by degrees. */
    public AmbienceLoop(LocalPlayer player, SoundEvent sound, DoubleSupplier level, float loudest) {
        super(sound, SoundSource.AMBIENT, SoundInstance.createUnseededRandom());
        this.player = player;
        this.level = level;
        this.loudest = loudest;
        this.looping = true;
        this.delay = 0;
        this.volume = 0.01f;
        this.relative = true;
        this.attenuation = Attenuation.NONE;
    }

    @Override
    public void tick() {
        if (player.isRemoved()) {
            stop();
            return;
        }
        float target = (float) Math.clamp(level.getAsDouble(), 0.0, 1.0) * loudest * ClientConfig.AMBIENCE_VOLUME.get().floatValue();
        volume = volume < target ? Math.min(target, volume + FADE_PER_TICK) : Math.max(target, volume - FADE_PER_TICK);
        if (volume <= 0f) {
            stop();
        }
    }

    @Override
    public boolean canStartSilent() {
        return true;
    }
}
