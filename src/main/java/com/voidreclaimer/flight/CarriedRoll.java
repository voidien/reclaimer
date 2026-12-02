package com.voidreclaimer.flight;

import javax.annotation.Nullable;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniondc;
import org.joml.Vector3d;

/**
 * A flyer's roll carried through a turn the server gives its look (an Atmospheric Portal crossing turning a ship's crew with its hull,
 * {@code earth/ShipPortalTravel}; idea n1201f-flyer-roll-crossing). The server turns only vanilla's yaw and pitch, by a teleport
 * ({@link FlightAttitude#levelTurnedBy}), and the roll is the flying client's own ({@code FLIGHT_ROLL}), so the client is told the turn
 * just before the teleport ({@code network/CrewTurnPayload}): it turns the top of its screen in the world then ({@link #upAfter}), and once
 * the teleport has given it its new look, rolls about that look to bring the top of its screen there ({@link #view}). Through both of a
 * crossing's turns (the set-down by the grid-aligned hull, then the hull's exact turn) a flyer so keeps its whole view in the ship's
 * frame, its roll too; and since the crossing as a whole turns it by the gate's quarter turns about the vertical, a flyer with no roll
 * comes out with none. Pure, so it can be unit tested.
 */
public final class CarriedRoll {
    /** A roll closer to level than this, in degrees, is level: a turn that ends level leaves the roll at exactly 0. */
    static final float LEVEL = 0.01f;

    private CarriedRoll() {}

    /**
     * Where the top of a flyer's screen will be in the world once its view is turned by {@code turn}: {@code pending}, the top an earlier
     * turn not yet applied will give, turned again, or else the top of its view {@code now}, turned.
     */
    public static Vec3 upAfter(@Nullable Vec3 pending, FlightAttitude now, Quaterniondc turn) {
        Vec3 up = pending != null ? pending : now.basis().up();
        Vector3d t = turn.transform(new Vector3d(up.x, up.y, up.z));
        return new Vec3(t.x, t.y, t.z);
    }

    /**
     * The whole view at the look the server's turn gave ({@code yaw} and {@code pitch}) whose top of the screen is {@code up}, the top
     * {@link #upAfter} gave: that look, rolled about it to bring the top of the screen nearest {@code up} ({@link FlightAttitude#rollToward};
     * {@code keepRoll} where {@code up} lies along the look), a roll within {@link #LEVEL} of 0 being 0. A look straight down or up has no
     * yaw of its own, so there the yaw and the roll are one turn: the view keeps {@code keepRoll} (the roll it had before the turns, so a
     * flyer with none still has none, and a view kept level by the mouse's level turn stays so as it pitches away) and its yaw, the one
     * nearest {@code yaw}, takes the rest.
     */
    public static FlightAttitude view(float yaw, float pitch, Vec3 up, float keepRoll) {
        Vec3 forward = FlightAttitude.level(yaw, pitch).basis().forward();
        if (Math.hypot(forward.x, forward.z) >= FlightAttitude.ALONG_VERTICAL) {
            float roll = FlightAttitude.rollToward(yaw, pitch, up, keepRoll);
            return new FlightAttitude(yaw, pitch, Math.abs(roll) < LEVEL ? 0f : roll);
        }
        // The top of the screen unrolled by keepRoll is the level view's top, which faces the way the yaw does looking down, the other way up.
        Vec3 top = up.subtract(forward.scale(up.dot(forward)));
        if (top.lengthSqr() < FlightAttitude.ALONG_VERTICAL * FlightAttitude.ALONG_VERTICAL) {
            return new FlightAttitude(yaw, pitch, keepRoll);
        }
        top = top.normalize();
        double r = Math.toRadians(keepRoll);
        Vec3 unrolled = top.scale(Math.cos(r)).subtract(forward.cross(top).scale(Math.sin(r)));
        Vec3 facing = forward.y < 0 ? unrolled : unrolled.scale(-1.0);
        float turned = (float) Math.toDegrees(Math.atan2(-facing.x, facing.z));
        return new FlightAttitude(yaw + FlightAttitude.wrap(turned - yaw), pitch, keepRoll);
    }
}
