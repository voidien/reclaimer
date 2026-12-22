package com.voidreclaimer.client.render.body;

import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.body.Trail;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyHeading;
import com.voidreclaimer.body.BodyTurning;
import com.voidreclaimer.body.Cosmetics;
import com.voidreclaimer.client.input.ClientBodyController;
import com.voidreclaimer.client.sound.RemoteThrusterSound;
import com.voidreclaimer.flight.FlightInput;
import com.voidreclaimer.flight.FlightAttitude;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModSounds;
import com.voidreclaimer.registry.OrderedRegistry;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Other players' thrusters, as the server shows them ({@link ModAttachments#SHOWN_THRUST}, {@link com.voidreclaimer.flight.ShownThrust}):
 * their exhaust trail, from the thrusters on their body ({@link BoneProbe#latestOf}; from its middle while it is not drawn), and their
 * thruster sound where they are. Called each client tick the game is not paused, from {@link ClientBodyController}.
 */
public final class RemoteExhaust {
    private static final Map<Integer, RemoteThrusterSound> SOUNDS = new HashMap<>();
    /** The level {@link #SOUNDS} belong to: the sound engine drops every sound when the world changes, without stopping ours. */
    private static net.minecraft.world.level.Level soundsLevel;

    private RemoteExhaust() {}

    public static void tick(Minecraft mc, LocalPlayer self) {
        if (self.level() != soundsLevel) {
            forget();
            soundsLevel = self.level();
        }
        // Only a sound that stopped itself is let go: one the engine has silenced (a volume at 0) is still ticked by it, and starting
        // another each tick would pile them up.
        SOUNDS.values().removeIf(RemoteThrusterSound::isStopped);
        boolean audible = audible(mc);
        Set<Integer> firing = new HashSet<>();
        for (Player other : self.level().players()) {
            if (other == self || other.isRemoved()) {
                continue;
            }
            FlightInput shown = other.getData(ModAttachments.SHOWN_THRUST);
            if (!shown.isThrusting()) {
                continue;
            }
            firing.add(other.getId());
            trail(other, shown);
            if (audible && !SOUNDS.containsKey(other.getId())) {
                RemoteThrusterSound sound = new RemoteThrusterSound(other, ModSounds.THRUSTER.get(),
                        () -> other.getData(ModAttachments.SHOWN_THRUST).isThrusting(), 0.35f, 1.0f);
                SOUNDS.put(other.getId(), sound);
                mc.getSoundManager().play(sound);
            }
        }
        BoneProbe.wantOthers(firing);
    }

    /** Lets go of every sound kept: a new world, or none (the client left it). */
    public static void forget() {
        SOUNDS.clear();
        BoneProbe.wantOthers(Set.of());
        soundsLevel = null;
    }

    /** Whether a thruster sound would be heard at all: the master, players and thruster volumes above 0. */
    private static boolean audible(Minecraft mc) {
        return mc.options.getSoundSourceVolume(SoundSource.MASTER) > 0f && mc.options.getSoundSourceVolume(SoundSource.PLAYERS) > 0f
                && com.voidreclaimer.ClientConfig.THRUSTER_VOLUME.get() > 0.0;
    }

    private static void trail(Player other, FlightInput shown) {
        Cosmetics cosmetics = Bodies.data(other).cosmetics();
        Trail trail = OrderedRegistry.get(other.registryAccess(), VoidReclaimerRegistries.TRAIL, cosmetics.trail());
        if (trail == null || !trail.particles() || !ThrusterExhaust.installed(Bodies.data(other).modules().keySet())) {
            return;
        }
        // Along the body's own heading, its roll included, as the server heard it (BODY_HEARD reaches every watcher, and the body is
        // drawn rolled by it): this client's own flight roll is not that player's.
        BodyHeading heading = BodyTurning.of(other);
        Vec3 thrust = new FlightAttitude(heading.yaw(), heading.pitch(), heading.roll()).basis()
                .along(shown.forwardAxis(), shown.strafeAxis(), shown.verticalAxis());
        if (thrust.lengthSqr() < 1.0E-6) {
            return;
        }
        Vec3 exhaust = thrust.normalize().scale(-1);
        // Another player's speed on this client is its move since the last tick: its delta movement is not kept here.
        Vec3 moved = other.position().subtract(other.xo, other.yo, other.zo);
        List<Vec3> origins = ThrusterExhaust.origins(BoneProbe.latestOf(other.getId()), other.position());
        if (origins.isEmpty()) {
            origins = List.of(other.getBoundingBox().getCenter().add(exhaust.scale(0.6 * other.getScale())));
        }
        ClientBodyController.puff(other, trail, cosmetics.accent(), origins, moved.add(exhaust.scale(0.15)));
    }
}
