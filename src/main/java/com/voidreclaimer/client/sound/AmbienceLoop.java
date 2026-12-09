package com.voidreclaimer.client.sound;

import com.voidreclaimer.ClientConfig;
import java.util.function.BooleanSupplier;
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
    private final BooleanSupplier heard;
    private final float loudest;

    public AmbienceLoop(LocalPlayer player, SoundEvent sound, BooleanSupplier heard, float loudest) {
        super(sound, SoundSource.AMBIENT, SoundInstance.createUnseededRandom());
        this.player = player;
        this.heard = heard;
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
        float target = heard.getAsBoolean() ? loudest * ClientConfig.AMBIENCE_VOLUME.get().floatValue() : 0f;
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
