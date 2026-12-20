package com.voidreclaimer.client.sound;

import com.voidreclaimer.ClientConfig;
import java.util.function.BooleanSupplier;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;

/**
 * Another player's looping thruster sound, heard where that player is and fading with distance, as {@link ThrusterSoundInstance} is for
 * the local player: it fades in while its condition holds and out (then stops) when it doesn't, or when the player is gone.
 */
public final class RemoteThrusterSound extends AbstractTickableSoundInstance {
    private static final float FADE_PER_TICK = 0.08f;

    private final Player player;
    private final BooleanSupplier active;
    private final float maxVolume;

    public RemoteThrusterSound(Player player, SoundEvent sound, BooleanSupplier active, float maxVolume, float pitch) {
        super(sound, SoundSource.PLAYERS, SoundInstance.createUnseededRandom());
        this.player = player;
        this.active = active;
        this.maxVolume = maxVolume;
        this.looping = true;
        this.delay = 0;
        this.volume = 0.01f;
        this.pitch = pitch;
        this.relative = false;
        this.attenuation = Attenuation.LINEAR;
        follow();
    }

    private void follow() {
        // The body's middle, where its trail is drawn from: a big body's feet are far below its thrusters.
        net.minecraft.world.phys.Vec3 middle = player.getBoundingBox().getCenter();
        x = middle.x;
        y = middle.y;
        z = middle.z;
    }

    @Override
    public void tick() {
        if (player.isRemoved()) {
            stop();
            return;
        }
        follow();
        float target = active.getAsBoolean() ? maxVolume * ClientConfig.THRUSTER_VOLUME.get().floatValue() : 0f;
        if (volume < target) {
            volume = Math.min(target, volume + FADE_PER_TICK);
        } else {
            volume = Math.max(target, volume - FADE_PER_TICK);
        }
        if (volume <= 0f) {
            stop();
        }
    }

    @Override
    public boolean canStartSilent() {
        return true;
    }
}
