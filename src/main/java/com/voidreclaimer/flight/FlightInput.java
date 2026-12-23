package com.voidreclaimer.flight;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Which thruster keys are held, packed into a bit set, and whether the player wants the speed limit near vessels ({@link InteriorSpeedLimit}):
 * the server charges that limit's braking ({@code ServerFlightHandler}) only for a body whose client says it wants it. Not saved.
 */
public record FlightInput(byte bits, boolean speedLimit) {
    private static final int FORWARD = 1;
    private static final int BACK = 1 << 1;
    private static final int LEFT = 1 << 2;
    private static final int RIGHT = 1 << 3;
    private static final int UP = 1 << 4;
    private static final int DOWN = 1 << 5;
    /** A walking body (the Mech) has its thrusters engaged. Not a key: set by the client controller. */
    private static final int ENGAGED = 1 << 6;
    /** The sprint key is held, which fires an Afterburner if the body has one. */
    private static final int BOOST = 1 << 7;

    public static final FlightInput NONE = new FlightInput((byte) 0);
    public static final StreamCodec<ByteBuf, FlightInput> STREAM_CODEC =
            StreamCodec.composite(ByteBufCodecs.BYTE, FlightInput::bits, ByteBufCodecs.BOOL, FlightInput::speedLimit, FlightInput::new);

    /** Keys only, with the speed limit not wanted. */
    public FlightInput(byte bits) {
        this(bits, false);
    }

    public static FlightInput of(boolean forward, boolean back, boolean left, boolean right, boolean up, boolean down) {
        int bits = (forward ? FORWARD : 0) | (back ? BACK : 0) | (left ? LEFT : 0)
                | (right ? RIGHT : 0) | (up ? UP : 0) | (down ? DOWN : 0);
        return new FlightInput((byte) bits);
    }

    /**
     * Whether a walking body that is flying should drop back to walking: it is on the ground and no up-thrust is held
     * (it engaged by holding Space and let go, or it landed).
     */
    public static boolean shouldDisengage(boolean onGround, boolean upHeld) {
        return onGround && !upHeld;
    }

    /**
     * Whether a walking body's thrusters are engaged this tick. In zero-G a walker always flies, so it counts as engaged, and flying into
     * gravity (a Gravity Generator's field) it stays so until it lands, as one engaged on Earth does: it never drops out of the air.
     * Where it can walk, it is engaged from Space until it lands with no up-thrust held.
     *
     * @param canEngage whether it could fire its thrusters here but walks until they are engaged ({@code ThrusterFlight.canEngage})
     */
    public static boolean engagedNext(boolean walks, boolean zeroG, boolean canEngage, boolean onGround, boolean upHeld) {
        if (!walks) {
            return false;
        }
        return zeroG || canEngage && !shouldDisengage(onGround, upHeld);
    }

    public boolean engaged() {
        return (bits & ENGAGED) != 0;
    }

    public FlightInput withEngaged(boolean value) {
        return new FlightInput((byte) (value ? bits | ENGAGED : bits & ~ENGAGED), speedLimit);
    }

    public boolean boost() {
        return (bits & BOOST) != 0;
    }

    public FlightInput withBoost(boolean value) {
        return new FlightInput((byte) (value ? bits | BOOST : bits & ~BOOST), speedLimit);
    }

    /**
     * These keys with Shift held as the sneak of the item in hand and not as thrust: up and down both, which push nowhere, so {@link #down}
     * answers yes and {@link #verticalAxis} 0, as for a hand on both keys.
     */
    public FlightInput withSneakOnly() {
        return new FlightInput((byte) (bits | UP | DOWN), speedLimit);
    }

    /** These keys, with the speed limit near vessels wanted or not ({@link InteriorSpeedLimit}). */
    public FlightInput withSpeedLimit(boolean value) {
        return new FlightInput(bits, value);
    }

    /** -1, 0 or 1 along the view direction. */
    public int forwardAxis() {
        return axis(FORWARD, BACK);
    }

    /** -1, 0 or 1 to the right of the view. */
    public int strafeAxis() {
        return axis(RIGHT, LEFT);
    }

    /** Whether the thrust-down key (Shift, vanilla's sneak key) is held, thrusting or not ({@link #withSneakOnly}). */
    public boolean down() {
        return (bits & DOWN) != 0;
    }

    /** -1, 0 or 1 along the view's up direction. */
    public int verticalAxis() {
        return axis(UP, DOWN);
    }

    public boolean isThrusting() {
        return forwardAxis() != 0 || strafeAxis() != 0 || verticalAxis() != 0;
    }

    /** The six direction keys alone: no engaged, boost or speed limit (what others are shown, {@link ShownThrust}). */
    public FlightInput keysOnly() {
        return new FlightInput((byte) (bits & (FORWARD | BACK | LEFT | RIGHT | UP | DOWN)));
    }

    private int axis(int positive, int negative) {
        return ((bits & positive) != 0 ? 1 : 0) - ((bits & negative) != 0 ? 1 : 0);
    }
}
