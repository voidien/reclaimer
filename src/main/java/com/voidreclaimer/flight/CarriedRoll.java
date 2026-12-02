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
 * the teleport has given it its new look, rolls about that look to bring the top of its screen there ({@link #rollAt}). Through both of a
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
     * The roll about the look at {@code yaw} and {@code pitch} (the one the server's turn gave) that brings the top of the screen nearest
     * {@code up}, the top {@link #upAfter} gave; {@code fallback} where {@code up} lies along the look. Within {@link #LEVEL} of 0 it is 0.
     */
    public static float rollAt(float yaw, float pitch, Vec3 up, float fallback) {
        float roll = FlightAttitude.rollToward(yaw, pitch, up, fallback);
        return Math.abs(roll) < LEVEL ? 0f : roll;
    }
}
