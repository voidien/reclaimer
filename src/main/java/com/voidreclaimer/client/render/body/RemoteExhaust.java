package com.voidreclaimer.client.render.body;

import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.body.Trail;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.Cosmetics;
import com.voidreclaimer.client.input.ClientBodyController;
import com.voidreclaimer.client.sound.RemoteThrusterSound;
import com.voidreclaimer.flight.FlightInput;
import com.voidreclaimer.flight.ThrusterFlight;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModSounds;
import com.voidreclaimer.registry.OrderedRegistry;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Other players' thrusters, as the server shows them ({@link ModAttachments#SHOWN_THRUST}, {@link com.voidreclaimer.flight.ShownThrust}):
 * their exhaust trail, from the middle of the body (the thruster mounts are only probed for the local player's own model), and their
 * thruster sound where they are. Called each client tick the game is not paused, from {@link ClientBodyController}.
 */
public final class RemoteExhaust {
    private static final Map<Integer, RemoteThrusterSound> SOUNDS = new HashMap<>();

    private RemoteExhaust() {}

    public static void tick(Minecraft mc, LocalPlayer self) {
        // The sound engine drops its sounds when the world changes without stopping them: what it no longer plays is let go.
        SOUNDS.values().removeIf(sound -> sound.isStopped() || !mc.getSoundManager().isActive(sound));
        for (Player other : self.level().players()) {
            if (other == self || other.isRemoved()) {
                continue;
            }
            FlightInput shown = other.getData(ModAttachments.SHOWN_THRUST);
            if (!shown.isThrusting()) {
                continue;
            }
            trail(other, shown);
            RemoteThrusterSound playing = SOUNDS.get(other.getId());
            if (playing == null) {
                RemoteThrusterSound sound = new RemoteThrusterSound(other, ModSounds.THRUSTER.get(),
                        () -> other.getData(ModAttachments.SHOWN_THRUST).isThrusting(), 0.35f, 1.0f);
                SOUNDS.put(other.getId(), sound);
                mc.getSoundManager().play(sound);
            }
        }
    }

    private static void trail(Player other, FlightInput shown) {
        Cosmetics cosmetics = Bodies.data(other).cosmetics();
        Trail trail = OrderedRegistry.get(other.registryAccess(), VoidReclaimerRegistries.TRAIL, cosmetics.trail());
        if (trail == null || !trail.particles() || !ThrusterExhaust.installed(Bodies.data(other).modules().keySet())) {
            return;
        }
        Vec3 thrust = ThrusterFlight.thrust(other, shown);
        if (thrust.lengthSqr() < 1.0E-6) {
            return;
        }
        Vec3 exhaust = thrust.normalize().scale(-1);
        // Another player's speed on this client is its move since the last tick: its delta movement is not kept here.
        Vec3 moved = other.position().subtract(other.xo, other.yo, other.zo);
        Vec3 origin = other.getBoundingBox().getCenter().add(exhaust.scale(0.6 * other.getScale()));
        ClientBodyController.puff(other, trail, cosmetics.accent(), List.of(origin), moved.add(exhaust.scale(0.15)));
    }
}
