package com.voidreclaimer.client.input;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.client.ClientResets;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.flight.GForce;
import com.voidreclaimer.flight.GForceMeter;
import com.voidreclaimer.flight.GForceTrack;
import com.voidreclaimer.network.GForcePayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Measures the G-force of the body this client flies or walks (G-force, step 2b), which the server can't read from the uneven bunches it
 * hears its moves in: the same accelerometer as the server's meter ({@link GForceTrack}), on where the body is each client tick, sent to
 * the server rounded ({@link GForce#reported}) when it changes and once a second while it is not 0 ({@link GForce#reportDue}). A body in a
 * seat or held in a ship's frame is measured by the server, so this sends 0 once and stops. Nothing is measured while the game is paused:
 * the first tick after would read the stop as a change of speed.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class ClientGForce {
    /** Which body, in what: a new player object (a respawn, a new dimension) starts the track again, as a changed frame does. */
    private record Seen(LocalPlayer player, GForceMeter.Frame frame) {}

    private static GForceTrack track = new GForceTrack();
    private static boolean measuring;
    private static double sent;
    private static int sinceSent;

    static {
        ClientResets.register("g-force sent", () -> measuring ? 1 : 0, ClientGForce::reset);
    }

    private ClientGForce() {}

    /**
     * The server moved the local player by no flight (a teleport, a vessel's carry, a refused move put back; {@code ClientTeleportGForceMixin}
     * on the position packet): the next step starts the track again from where they are, as the server's own does for a teleport, so a move
     * shorter than {@link GForceTrack#JUMP} does not read as one tick's acceleration.
     */
    public static void teleported() {
        track.jumped();
    }

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        long started = FrameCost.start();
        clientTick(event);
        FrameCost.end(FrameCost.G_FORCE_TICK, started);
    }

    private static void clientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.isPaused()) {
            return;
        }
        if (GForceMeter.movedHere(player) || !GForceMeter.feels(player)) {
            if (measuring) {
                if (sent != 0.0) {
                    PacketDistributor.sendToServer(new GForcePayload(0f));
                }
                reset();
            }
            return;
        }
        measuring = true;
        track.within(new Seen(player, GForceMeter.frame(player)));
        // The load is the server's: this track's shares only need to be numbers.
        track.step(player.position(), GForceMeter.pull(player), 1.0, 1.0);
        sinceSent++;
        double reported = GForce.reported(track.reading());
        if (GForce.reportDue(reported, sent, sinceSent)) {
            PacketDistributor.sendToServer(new GForcePayload((float) reported));
            sent = reported;
            sinceSent = 0;
        }
    }

    /** Forgets the track and what was sent: a new world's server has heard nothing. */
    private static void reset() {
        track = new GForceTrack();
        measuring = false;
        sent = 0.0;
        sinceSent = 0;
    }
}
