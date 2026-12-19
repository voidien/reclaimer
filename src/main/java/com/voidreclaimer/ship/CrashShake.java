package com.voidreclaimer.ship;

import com.voidreclaimer.earth.ShipPortalTravel;
import com.voidreclaimer.flight.GForce;
import com.voidreclaimer.network.CrashShakePayload;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Tells a crashing vessel's crew how hard it hit, for the camera shake (crash damage PR 2; the owner's answer of 2026-12-18: a short shake
 * aboard by the hit's g-force, with a client setting). {@code ShipCrash} calls it once a tick for a vessel whose blocks met something over
 * the safe speed, whether or not any broke.
 */
public final class CrashShake {
    private CrashShake() {}

    /** A crash at {@code speed} blocks a second, in g: the speed lost in one tick's hit. */
    public static double g(double speed) {
        return GForce.impact(speed / 20.0);
    }

    /** Tells everyone aboard {@code ship} it hit at {@code speed} blocks a second. */
    static void hit(ServerLevel level, ServerSubLevel ship, double speed) {
        CrashShakePayload payload = new CrashShakePayload((float) g(speed));
        for (ServerPlayer player : ShipPortalTravel.crewOf(level, ship)) {
            PacketDistributor.sendToPlayer(player, payload);
        }
    }
}
