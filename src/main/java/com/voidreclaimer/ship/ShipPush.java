package com.voidreclaimer.ship;

import com.voidreclaimer.Config;
import com.voidreclaimer.api.event.ShipPushedEvent;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BoxCollision;
import com.voidreclaimer.flight.FlightStats;
import com.voidreclaimer.flight.ThrusterFlight;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * A big body pushing a ship it has run into. Flight runs on the client, which brought the body down to the hull's own speed and says what it
 * lost, which is the speed the two closed at; the server finds the ship by its own boxes, so a client can only push what its body really
 * touches, and passes the speed on as a hit that doesn't bounce: a ship ends up no faster than the body that hit it.
 */
public final class ShipPush {
    /** How far past the speed lost to look: the body has stopped against the hull, a hair short of it. */
    private static final double REACH = 0.1;
    /** A client's word is held to this much of the body's top speed. */
    private static final double MOST = 1.5;

    private ShipPush() {}

    /** The speed {@code player}'s body lost, in blocks a tick. */
    public static void heard(ServerPlayer player, Vec3 lost) {
        double perSecond = FlightStats.TICKS_PER_SECOND;
        double speed = lost.length();
        if (!Double.isFinite(speed) || speed <= 0.0 || !player.isAlive() || player.isSpectator() || !ThrusterFlight.isActive(player)
                || com.voidreclaimer.tether.Tether.isRecalling(player) || Config.BODY_PUSH_MASS.get() <= 0.0) {
            return;
        }
        double most = FlightStats.of(player).maxSpeed() * MOST;
        Vec3 push = speed > most ? lost.scale(most / speed) : lost;
        BoxCollision.ShipContact contact = BoxCollision.shipAhead(player, push.normalize().scale(push.length() + REACH));
        if (contact == null || !(contact.ship() instanceof ServerSubLevel ship) || ship.getMassTracker() == null) {
            return;
        }
        if (NeoForge.EVENT_BUS.post(new ShipPushedEvent(player, push)).isCanceled()) {
            return;
        }
        double impulse = shared(Bodies.stats(player).mass() * Config.BODY_PUSH_MASS.get(), ship.getMassTracker().getMass()) * perSecond;
        Vector3d inShip = new Quaterniond(Ships.orientation(ship)).conjugate().transform(new Vector3d(push.x, push.y, push.z)).mul(impulse);
        Vec3 at = ship.logicalPose().transformPositionInverse(contact.point());
        // Straight on the body: a force group is only read inside a physics tick, and Sable takes this in the ship's own coordinates.
        RigidBodyHandle body = RigidBodyHandle.of(ship);
        if (body != null && body.isValid()) {
            body.applyImpulseAtPoint(new Vector3d(at.x, at.y, at.z), inShip);
        }
    }

    /** The mass that counts in a hit that doesn't bounce: never more than either of the two. */
    static double shared(double one, double other) {
        return one <= 0.0 || other <= 0.0 ? 0.0 : one * other / (one + other);
    }
}
